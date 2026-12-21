package dev.terraflux.core.season;

import dev.terraflux.core.config.TerraFluxConfig;

/**
 * O(1) deterministic temperature model combining biome baseline, seasonal wave,
 * altitude lapse rate ("higher blocks are colder"), weather cooling, and nearby heat sources.
 */
public final class TemperatureModel {
	public static final double DROUGHT_THRESHOLD = 0.95;

	private TemperatureModel() {
	}

	public record Breakdown(
			double biomeBase,
			double seasonalDelta,
			double altitudeDelta,
			double weatherDelta,
			double thermalBonus,
			double total
	) {
	}

	/**
	 * Seasonal wave centered so that:
	 * - Spring start (0.00): 0.0 (warming)
	 * - Mid-Summer   (0.375): peak warm (+amplitude)
	 * - Mid-Autumn   (0.625): cooling through 0.0
	 * - Mid-Winter   (0.875): peak cold (-amplitude)
	 */
	public static double seasonalWave(double yearProgress, double amplitude) {
		double normalized = Season.normalizeProgress(yearProgress);
		double radians = (normalized - 0.125) * 2.0 * Math.PI;
		return Math.sin(radians) * amplitude;
	}

	public static Breakdown evaluate(
			double biomeBaseTemp,
			double yearProgress,
			int y,
			int seaLevel,
			boolean isRaining,
			double thermalBonus,
			TerraFluxConfig config
	) {
		double seasonalDelta = seasonalWave(yearProgress, config.seasonalAmplitude);
		int elevationAboveSea = Math.max(0, y - seaLevel);
		double altitudeDelta = -elevationAboveSea * config.altitudeLapseRate;
		double weatherDelta = isRaining ? -0.15 : 0.0;
		double total = biomeBaseTemp + seasonalDelta + altitudeDelta + weatherDelta + thermalBonus;

		return new Breakdown(biomeBaseTemp, seasonalDelta, altitudeDelta, weatherDelta, thermalBonus, total);
	}

	public static boolean isFreezing(double temperature) {
		return temperature < 0.15;
	}

	public static boolean isAutumnFoliageZone(double temperature) {
		return temperature < 0.55;
	}

	public static boolean isSummerDroughtZone(double temperature) {
		return temperature > DROUGHT_THRESHOLD;
	}
}
