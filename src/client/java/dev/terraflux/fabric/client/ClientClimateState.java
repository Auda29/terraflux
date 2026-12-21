package dev.terraflux.fabric.client;

import dev.terraflux.core.season.Season;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;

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

	private ClientClimateState() {
	}

	public static void apply(TerraFluxSyncPayload payload) {
		season = payload.season();
		yearProgress = payload.yearProgress();
		dayInSeason = payload.dayInSeason();
		daysPerSeason = payload.daysPerSeason();
		wind = new WindState(payload.windX(), payload.windZ(), payload.windSpeed(), payload.windAngleDegrees(), false);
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
