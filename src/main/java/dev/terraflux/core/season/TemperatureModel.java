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

	/** Continuous calendar anchors. Winter holds near peak cold until the final thaw. */
	public static double seasonalWave(double yearProgress, double amplitude) {
		double year = Season.normalizeProgress(yearProgress);
		if (year < 0.25) return amplitude * ramp(year / 0.25, -0.44, 0.8);
		if (year < 0.375) return amplitude * ramp((year - 0.25) / 0.125, 0.8, 1);
		if (year < 0.5) return amplitude * ramp((year - 0.375) / 0.125, 1, 0);
		if (year < 0.75) return amplitude * ramp((year - 0.5) / 0.25, 0, -0.92);
		if (year < 0.875) return amplitude * ramp((year - 0.75) / 0.125, -0.92, -1);
		if (year < 0.98) return amplitude * ramp((year - 0.875) / 0.105, -1, -0.92);
		return amplitude * ramp((year - 0.98) / 0.02, -0.92, -0.44);
	}

	private static double ramp(double t, double start, double end) {
		return start + (end - start) * t * t * (3 - 2 * t);
	}

	/** Ease into milder tropical winters without changing summer drought or altitude cooling. */
	public static double seasonalDelta(double biomeBaseTemp, double rawSeasonalDelta) {
		if (rawSeasonalDelta < 0 && biomeBaseTemp > 0.85) {
			return rawSeasonalDelta * (1 - Math.min(0.35, (biomeBaseTemp - 0.85) * 3));
		}
		return rawSeasonalDelta;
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
		double seasonalDelta = seasonalDelta(biomeBaseTemp, seasonalWave(yearProgress, config.seasonalAmplitude));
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
