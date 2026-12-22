package dev.terraflux.core.ecology;

import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;

/** Separate cooling and warming windows keep cold mountains green in summer. */
public final class LeafCycleModel {
	public static final double SHED_BELOW = 0.32;
	public static final double REGROW_ABOVE = 0.50;

	private LeafCycleModel() {
	}

	public static boolean cooling(double yearProgress) {
		return Season.normalizeProgress(yearProgress) >= 0.5;
	}

	public static double decayChance(double temperature, double yearProgress, boolean raining) {
		if (cooling(yearProgress) || TemperatureModel.isFreezing(temperature)) return 0;
		boolean summer = Season.normalizeProgress(yearProgress) >= Season.SUMMER.startProgress();
		return (summer ? 0.75 : 0.25) + (raining ? 0.25 : 0);
	}

	public static boolean shouldShed(double temperature, double yearProgress) {
		return Season.normalizeProgress(yearProgress) >= 0.60 && temperature < SHED_BELOW;
	}

	public static boolean shouldRegrow(double temperature, double yearProgress) {
		// Temperature orders spring regrowth. Even cold peaks recover in the final days of spring.
		return !cooling(yearProgress) && (temperature > REGROW_ABOVE
				|| Season.normalizeProgress(yearProgress) >= 0.22);
	}
}
