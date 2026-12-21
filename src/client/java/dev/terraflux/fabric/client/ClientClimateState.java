package dev.terraflux.fabric.client;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FoliageColorModel;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.BlizzardModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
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
	private record Tint(double year, TerraFluxConfig config, int seaLevel, boolean overworld) {
		Tint(double year, TerraFluxConfig config, ClientLevel level) {
			this(year, config, level.getSeaLevel(), level.dimension() == Level.OVERWORLD);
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
		syncedConfig = config;
		Minecraft client = Minecraft.getInstance();
		if (refresh && client.level != null) {
			Tint previous = tint;
			tint = new Tint(yearProgress, config, client.level);
			boolean tinted = yearProgress > FoliageColorModel.AUTUMN_ONSET;
			boolean wasTinted = previous != null && previous.year() > FoliageColorModel.AUTUMN_ONSET;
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

	// Only the client tick reads world data. Rendering consumes one published intensity.
	static void tickBlizzard(Minecraft client) {
		ClientLevel level = client.level;
		Tint snapshot = tint;
		if (level == null || client.player == null || snapshot == null || !snapshot.overworld() || !level.isRaining()) {
			blizzard = 0;
			return;
		}
		BlockPos pos = client.player.blockPosition();
		TerraFluxConfig config = snapshot.config();
		double temp = TemperatureModel.evaluate(level.getBiome(pos).value().getBaseTemperature(), yearProgress,
				pos.getY(), level.getSeaLevel(), true, 0, config).total();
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
		double biomeBase = (view.getBlockTint(pos, BIOME_TEMPERATURE) & 255) / 80.0 - 1;
		// Exclude transient rain so neighboring sections built in different weather match.
		double temperature = TemperatureModel.evaluate(biomeBase, snapshot.year(), pos.getY(),
				snapshot.seaLevel(), false, 0, snapshot.config()).total();
		return FoliageColorModel.foliage(base, temperature, snapshot.year());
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
