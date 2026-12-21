package dev.terraflux.fabric.client;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FoliageColorModel;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.thermal.HeatModel;
import dev.terraflux.core.weather.BlizzardModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.ecology.Moisture;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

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
	private record Tint(double year, double seasonalDelta, double lapse, int radius, int seaLevel, boolean overworld) {
		Tint(double year, TerraFluxConfig config, ClientLevel level) {
			this(year, TemperatureModel.seasonalWave(year, config.seasonalAmplitude), config.altitudeLapseRate,
					config.waterMoistureRadius, level.getSeaLevel(), level.dimension() == Level.OVERWORLD);
		}

		double temperature(BlockAndTintGetter view, BlockPos pos) {
			double base = (view.getBlockTint(pos, BIOME_TEMPERATURE) & 255) / 80.0 - 1;
			return base + seasonalDelta - Math.max(0, pos.getY() - seaLevel) * lapse;
		}
	}

	private static TerraFluxConfig syncedConfig;
	private static volatile Tint tint;
	private static volatile float blizzard;

	private ClientClimateState() {
	}

	public static void apply(TerraFluxSyncPayload payload) {
		boolean refresh = tint == null || season != payload.season()
				|| Math.abs(tint.year() - payload.yearProgress()) >= 1.0 / 96.0;
		season = payload.season();
		yearProgress = payload.yearProgress();
		dayInSeason = payload.dayInSeason();
		daysPerSeason = payload.daysPerSeason();
		wind = new WindState(payload.windX(), payload.windZ(), payload.windSpeed(), payload.windAngleDegrees(), false);
		TerraFluxConfig config = new TerraFluxConfig();
		config.seasonalAmplitude = payload.seasonalAmplitude();
		config.altitudeLapseRate = payload.altitudeLapseRate();
		config.blizzardTempThreshold = payload.blizzardTempThreshold();
		config.blizzardWindThreshold = payload.blizzardWindThreshold();
		config.waterMoistureRadius = payload.waterMoistureRadius();
		syncedConfig = config;
		Minecraft client = Minecraft.getInstance();
		if (refresh && client.level != null) {
			Tint previous = tint;
			tint = new Tint(yearProgress, config, client.level);
			boolean tinted = yearProgress >= Season.SUMMER.startProgress();
			boolean wasTinted = previous != null && previous.year() >= Season.SUMMER.startProgress();
			if (tinted || wasTinted) {
				client.levelRenderer.allChanged();
			}
		}
	}

	static void changeLevel(ClientLevel level) {
		blizzard = 0;
		if (syncedConfig != null) tint = new Tint(yearProgress, syncedConfig, level);
	}

	static void reset() {
		syncedConfig = null;
		tint = null;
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
		double temp = TemperatureModel.evaluate(biome.getBaseTemperature(), yearProgress,
				pos.getY(), level.getSeaLevel(), true, 0, config).total();
		return TemperatureModel.isFreezing(temp) ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}

	// Only the client tick reads world data. Rendering consumes one published intensity.
	static void tickBlizzard(Minecraft client) {
		ClientLevel level = client.level;
		Tint snapshot = tint;
		if (level == null || client.player == null || snapshot == null || !snapshot.overworld() || !level.isRaining()) {
			blizzard = 0;
			return;
		}
		BlockPos pos = client.player.blockPosition();
		TerraFluxConfig config = syncedConfig;
		double temp = TemperatureModel.evaluate(level.getBiome(pos).value().getBaseTemperature(), yearProgress,
				pos.getY(), level.getSeaLevel(), true, 0, config).total();
		temp += HeatModel.thermalBonus(level.getBrightness(LightLayer.BLOCK, pos), temp);
		WindState current = wind;
		float intensity = (float) BlizzardModel.intensity(true, temp, current.speed(),
				config.blizzardTempThreshold, config.blizzardWindThreshold);
		Vec3 camera = client.gameRenderer.getMainCamera().getPosition();
		BlockPos eye = BlockPos.containing(camera);
		float sky = level.getBrightness(LightLayer.SKY, eye) / 15.0F;
		blizzard = intensity * sky;
		if (intensity <= 0 || client.isPaused()) return;
		double speed = 0.35 * current.speed();
		for (int i = 0; i < 20 * intensity; i++) {
			double x = camera.x + level.random.nextDouble() * 18 - 9;
			double y = camera.y + level.random.nextDouble() * 7 - 1;
			double z = camera.z + level.random.nextDouble() * 18 - 9;
			BlockPos spawn = BlockPos.containing(x, y, z);
			if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ()) <= y) {
				level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, current.dirX() * speed, -0.14, current.dirZ() * speed);
			}
		}
	}

	static int foliageColor(int base, BlockAndTintGetter view, BlockPos pos) {
		Tint snapshot = tint;
		if (snapshot == null || !snapshot.overworld() || snapshot.year() <= FoliageColorModel.AUTUMN_ONSET) return base;
		long crown = BlockPos.asLong(pos.getX() >> 2, 0, pos.getZ() >> 2);
		double variation = (HashCommon.murmurHash3(crown) & 0xFFFF) / 65535.0;
		return FoliageColorModel.foliage(base, snapshot.temperature(view, pos), snapshot.year(), variation);
	}

	static int grassColor(int base, BlockAndTintGetter view, BlockPos ground) {
		Tint snapshot = tint;
		if (snapshot == null || !snapshot.overworld() || snapshot.year() < 0.25 || snapshot.year() >= 0.5) return base;
		double temperature = snapshot.temperature(view, ground);
		if (!TemperatureModel.isSummerDroughtZone(temperature)) return base;
		boolean wet = Moisture.nearby(view, ground, snapshot.radius());
		return FoliageColorModel.dryGrass(base, temperature, snapshot.year(), wet ? 1 : 0);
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
