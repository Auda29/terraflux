package dev.terraflux.core.weather;

public final class BlizzardModel {
	private BlizzardModel() {
	}

	/** Both thresholds are exclusive. Stronger wind or deeper cold intensifies an active storm. */
	public static double intensity(boolean raining, double localTemp, double windSpeed,
								   double blizzardTempThreshold, double blizzardWindThreshold) {
		if (!raining || !(localTemp < blizzardTempThreshold && windSpeed > blizzardWindThreshold)) return 0;
		double cold = Math.min(1, (blizzardTempThreshold - localTemp) / 0.5);
		double wind = Math.min(1, (windSpeed - blizzardWindThreshold) / Math.max(0.01, 1 - blizzardWindThreshold));
		return 0.2 + 0.4 * cold + 0.4 * wind;
	}
}
