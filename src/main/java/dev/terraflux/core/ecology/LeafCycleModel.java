package dev.terraflux.core.ecology;

import dev.terraflux.core.season.Season;

/** Separate cooling and warming windows keep cold mountains green in summer. */
public final class LeafCycleModel {
	public static final double SHED_BELOW = 0.32;
	public static final double REGROW_ABOVE = 0.50;

	private LeafCycleModel() {
	}

	public static boolean cooling(double yearProgress) {
		return Season.normalizeProgress(yearProgress) >= 0.5;
	}

	public static boolean shouldShed(double temperature, double yearProgress) {
		return cooling(yearProgress) && temperature < SHED_BELOW;
	}

	public static boolean shouldRegrow(double temperature, double yearProgress) {
		// Temperature orders spring regrowth. Even cold peaks recover by summer.
		return !cooling(yearProgress) && (temperature > REGROW_ABOVE
				|| Season.normalizeProgress(yearProgress) >= Season.SUMMER.startProgress());
	}
}
