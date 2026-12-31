package dev.terraflux.fabric.client;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FireWindRule;
import dev.terraflux.core.ecology.FoliageColorModel;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.BlizzardModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.ecology.Moisture;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;

/**
 * Client-side mirror of server climate state, consumed by foliage tinting,
 * blizzard fog/particles, and debug overlays in upcoming phases.
 */
public final class ClientClimateState {
	private static volatile Season season = Season.SPRING;
	private static volatile double yearProgress = 0.0;
	private static volatile int dayInSeason = 1;
	private static volatile int daysPerSeason = 12;
	private static volatile WindState wind = WindState.fromAngleAndSpeed(0.0, 0.25, false);

	// Encode only the biome baseline in one color channel so biome blending averages temperatures.
	static final ColorResolver BIOME_TEMPERATURE = (biome, x, z) ->
			Math.clamp(Math.round((biome.getBaseTemperature() + 1) * 80), 0, 255);

	// Render workers use one consistent snapshot until the next visible color change.
	private record Tint(double year, double rawSeasonalDelta, double lapse, int radius, int seaLevel, boolean overworld) {
		Tint(double year, TerraFluxConfig config, ClientLevel level) {
			// Hold winter colors at the first frost, then fade them out independent of the thaw.
			this(FoliageColorModel.tintYear(year),
					TemperatureModel.seasonalWave(Math.min(year, Season.WINTER.startProgress()), config.seasonalAmplitude),
					config.altitudeLapseRate, config.waterMoistureRadius, level.getSeaLevel(), level.dimension() == Level.OVERWORLD);
		}

		double temperature(BlockAndTintGetter view, BlockPos pos) {
			double base = (view.getBlockTint(pos, BIOME_TEMPERATURE) & 255) / 80.0 - 1;
			return base + TemperatureModel.seasonalDelta(base, rawSeasonalDelta)
					- Math.max(0, pos.getY() - seaLevel) * lapse;
		}
	}

	private static volatile TerraFluxConfig syncedConfig;
	private static volatile Tint tint;
	private static volatile float blizzard;
	private static Iterator<BlockPos.MutableBlockPos> refreshColumns;

	private ClientClimateState() {
	}

	public static void apply(TerraFluxSyncPayload payload) {
		if (!Double.isFinite(payload.yearProgress()) || !Double.isFinite(payload.windX())
				|| !Double.isFinite(payload.windZ()) || !Double.isFinite(payload.windSpeed())
				|| !Double.isFinite(payload.windAngleDegrees())) return;
		TerraFluxConfig config = new TerraFluxConfig();
		config.seasonLengthDays = payload.daysPerSeason();
		config.seasonalAmplitude = payload.seasonalAmplitude();
		config.altitudeLapseRate = payload.altitudeLapseRate();
		config.blizzardTempThreshold = payload.blizzardTempThreshold();
		config.blizzardWindThreshold = payload.blizzardWindThreshold();
		config.waterMoistureRadius = payload.waterMoistureRadius();
		config.sanitize();
		season = payload.season();
		yearProgress = Season.normalizeProgress(payload.yearProgress());
		daysPerSeason = config.seasonLengthDays;
		dayInSeason = Math.clamp(payload.dayInSeason(), 1, daysPerSeason);
		wind = WindState.fromAngleAndSpeed(payload.windAngleDegrees(), payload.windSpeed(), false);
		TerraFluxConfig previousConfig = syncedConfig;
		boolean amplitudeChanged = previousConfig != null && previousConfig.seasonalAmplitude != config.seasonalAmplitude;
		syncedConfig = config;
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.level.dimension() != Level.OVERWORLD) return;
		Tint previous = tint;
		Tint next = new Tint(yearProgress, config, client.level);
		boolean hasPrevious = previous != null && previous.overworld();
		double previousYear = hasPrevious ? previous.year() : FoliageColorModel.DRY_GRASS_ONSET;
		// The seasonal delta also drifts with time. Only config changes bypass the date threshold.
		boolean configChanged = hasPrevious && (previous.lapse() != next.lapse() || previous.radius() != next.radius()
				|| (amplitudeChanged && previous.rawSeasonalDelta() != next.rawSeasonalDelta()));
		if (hasPrevious && !configChanged && Math.abs(next.year() - previousYear) < 1.0 / 96.0) return;
		tint = next;
		if ((configChanged || next.year() != previousYear) && client.player != null) {
			ChunkPos center = client.player.chunkPosition();
			refreshColumns = BlockPos.spiralAround(new BlockPos(center.x, 0, center.z),
					client.options.getEffectiveRenderDistance(), Direction.EAST, Direction.SOUTH).iterator();
		}
	}

	// Walk outwards lazily. The public overload queues worker rebuilds and keeps old meshes visible.
	static void refreshSections(Minecraft client) {
		ClientLevel level = client.level;
		if (refreshColumns == null || level == null || client.player == null || level.dimension() != Level.OVERWORLD) return;
		ChunkPos center = client.player.chunkPosition();
		int distance = client.options.getEffectiveRenderDistance();
		for (int i = 0; i < 8; i++) {
			if (!refreshColumns.hasNext()) {
				refreshColumns = null;
				return;
			}
			BlockPos column = refreshColumns.next();
			int x = column.getX(), z = column.getZ();
			if (center.getChessboardDistance(x, z) > distance) continue;
			var chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
			if (chunk == null) continue;
			var sections = chunk.getSections();
			for (int index = 0; index < sections.length; index++) {
				if (sections[index].hasOnlyAir()) continue;
				client.levelRenderer.setSectionDirty(x, level.getSectionYFromSectionIndex(index), z);
			}
		}
	}

	static void changeLevel(ClientLevel level) {
		refreshColumns = null;
		blizzard = 0;
		TerraFluxConfig config = syncedConfig;
		if (config != null) tint = new Tint(yearProgress, config, level);
	}

	static void reset() {
		refreshColumns = null;
		syncedConfig = null;
		tint = null;
		yearProgress = 0.0;
		season = Season.SPRING;
		dayInSeason = 1;
		daysPerSeason = 12;
		wind = WindState.fromAngleAndSpeed(0.0, 0.25, false);
		blizzard = 0;
	}

	public static float blizzard() {
		return blizzard;
	}

	public static Biome.Precipitation precipitation(ClientLevel level, Biome biome, BlockPos pos, Biome.Precipitation vanilla) {
		TerraFluxConfig config = syncedConfig;
		if (level == null || config == null || vanilla == Biome.Precipitation.NONE
				|| level.dimension() != Level.OVERWORLD) {
			return vanilla;
		}
		double year = yearProgress;
		double temp = TemperatureModel.evaluate(biome.getBaseTemperature(), year,
				pos.getY(), level.getSeaLevel(), true, 0, config).total();
		if (FireWindRule.dryStorm(level.isThundering(), year, temp, false)) return Biome.Precipitation.NONE;
		return TemperatureModel.isFreezing(temp) ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}

	// Only the client tick reads world data. Rendering consumes one published intensity.
	static void tickBlizzard(Minecraft client) {
		ClientLevel level = client.level;
		Tint snapshot = tint;
		TerraFluxConfig config = syncedConfig;
		if (level == null || client.player == null || config == null || snapshot == null || !snapshot.overworld()) {
			blizzard = 0;
			return;
		}
		if (client.isPaused() || !level.tickRateManager().runsNormally()) return;
		BlockPos pos = client.player.blockPosition();
		Biome biome = level.getBiome(pos).value();
		if (!biome.hasPrecipitation() || !level.isRaining()) {
			updateBlizzard(0);
			return;
		}
		double temp = TemperatureModel.evaluate(biome.getBaseTemperature(), yearProgress,
				pos.getY(), level.getSeaLevel(), true, 0, config).total();
		WindState current = wind;
		float intensity = (float) BlizzardModel.intensity(true, temp, current.speed(),
				config.blizzardTempThreshold, config.blizzardWindThreshold);
		Vec3 camera = client.gameRenderer.getMainCamera().getPosition();
		BlockPos eye = BlockPos.containing(camera);
		boolean covered = level.getHeight(Heightmap.Types.MOTION_BLOCKING, eye.getX(), eye.getZ()) > eye.getY();
		float sky = covered ? 0 : level.getBrightness(LightLayer.SKY, eye) / 15.0F;
		updateBlizzard(intensity * sky);
		if (sky <= 0 || blizzard <= 0) return;
		// Near gusts remain visible when a shader pack replaces vanilla distance fog.
		for (int i = 0; i < 34 * blizzard; i++) {
			boolean near = i >= 20 * blizzard;
			double radius = near ? 5 : 9;
			double speed = (near ? 0.55 : 0.35) * current.speed();
			double x = camera.x + (level.random.nextDouble() * 2 - 1) * radius;
			double y = camera.y + level.random.nextDouble() * (near ? 4 : 7) - 1;
			double z = camera.z + (level.random.nextDouble() * 2 - 1) * radius;
			BlockPos spawn = BlockPos.containing(x, y, z);
			if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ()) <= y
					&& level.getBiome(spawn).value().hasPrecipitation()) {
				level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, current.dirX() * speed, -0.14, current.dirZ() * speed);
			}
		}
	}

	private static void updateBlizzard(float target) {
		float next = blizzard + (target - blizzard) * 0.08F;
		blizzard = next < 0.002F ? 0 : next;
	}

	static int fallbackFoliageColor(int base) {
		base |= 0xFF000000;
		Tint snapshot = tint;
		if (snapshot == null || !snapshot.overworld() || snapshot.year() <= FoliageColorModel.AUTUMN_ONSET) return base;
		return FoliageColorModel.foliage(base, 0.3, snapshot.year());
	}

	static int foliageColor(int base, BlockAndTintGetter view, BlockPos pos) {
		Tint snapshot = tint;
		if (snapshot == null || !snapshot.overworld() || snapshot.year() <= FoliageColorModel.AUTUMN_ONSET) return base;
		double variation = FoliageColorModel.crownVariation(pos.getX(), pos.getZ());
		return FoliageColorModel.foliage(base, snapshot.temperature(view, pos), snapshot.year(), variation);
	}

	static int grassColor(int base, BlockAndTintGetter view, BlockPos ground) {
		Tint snapshot = tint;
		if (snapshot == null || !snapshot.overworld() || snapshot.year() <= FoliageColorModel.DRY_GRASS_ONSET
				|| snapshot.year() >= Season.AUTUMN.startProgress()) return base;
		double temperature = snapshot.temperature(view, ground);
		if (!TemperatureModel.isSummerDroughtZone(temperature)) return base;
		double moisture = Moisture.strength(view, ground, snapshot.radius());
		return FoliageColorModel.dryGrass(base, temperature, snapshot.year(), moisture);
	}

	public static Season season() {
		return season;
	}

	public static double yearProgress() {
		return yearProgress;
	}

	public static int dayInSeason() {
		return dayInSeason;
	}

	public static int daysPerSeason() {
		return daysPerSeason;
	}

	public static WindState wind() {
		return wind;
	}
}
