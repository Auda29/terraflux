package dev.terraflux.fabric.client;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FoliageColorModel;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;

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

	private static volatile Tint tint;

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
		Minecraft client = Minecraft.getInstance();
		if (refresh && client.level != null) {
			TerraFluxConfig config = new TerraFluxConfig();
			config.seasonalAmplitude = payload.seasonalAmplitude();
			config.altitudeLapseRate = payload.altitudeLapseRate();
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
		Tint previous = tint;
		if (previous != null) tint = new Tint(previous.year(), previous.config(), level);
	}

	static void reset() {
		tint = null;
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
