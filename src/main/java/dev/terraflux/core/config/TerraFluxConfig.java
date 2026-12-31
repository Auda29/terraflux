package dev.terraflux.core.config;

/**
 * Loader-independent runtime configuration for all 6 TerraFlux simulation systems.
 */
public final class TerraFluxConfig {
	public static final long TICKS_PER_DAY = 24_000L;

	// System 1: Season & Temperature
	public int seasonLengthDays = 12;
	public boolean seasonAnnouncementEnabled = true;
	public boolean survivalHintsEnabled = true;
	public double seasonalAmplitude = 0.75;
	public double altitudeLapseRate = 0.010;

	// System 2: Wind & Weather
	public double blizzardTempThreshold = 0.05;
	public double blizzardWindThreshold = 0.65;
	public double blizzardHungerMultiplier = 2.0;

	// System 3: Layers, Roofs & Avalanches (wood-only roofs per design)
	public boolean roofCollapseEnabled = true;
	public int flatRoofBreakLayers = 8;
	public int roofSupportRadius = 3;
	public int avalancheDiffThreshold = 2;
	public int avalancheBudgetPerTick = 16;

	// System 4 & 5: Thermal & Hydrology
	public int snowToMeltwaterRatio = 4;
	public int waterMoistureRadius = 4;

	// System 6: Ecology & Fire
	public double charredGrowthMultiplier = 3.5;

	// Networking
	public int syncIntervalTicks = 100;

	public void sanitize() {
		TerraFluxConfig defaults = new TerraFluxConfig();
		seasonLengthDays = Math.clamp(seasonLengthDays, 1, 365);
		seasonalAmplitude = clampFinite(seasonalAmplitude, defaults.seasonalAmplitude, 0.1, 2.0);
		altitudeLapseRate = clampFinite(altitudeLapseRate, defaults.altitudeLapseRate, 0.0, 0.1);
		blizzardTempThreshold = clampFinite(blizzardTempThreshold, defaults.blizzardTempThreshold, -2.0, 1.0);
		blizzardWindThreshold = clampFinite(blizzardWindThreshold, defaults.blizzardWindThreshold, 0.1, 1.0);
		blizzardHungerMultiplier = clampFinite(blizzardHungerMultiplier, defaults.blizzardHungerMultiplier, 1.0, 5.0);
		flatRoofBreakLayers = Math.clamp(flatRoofBreakLayers, 2, 24);
		roofSupportRadius = Math.clamp(roofSupportRadius, 1, 8);
		avalancheDiffThreshold = Math.clamp(avalancheDiffThreshold, 1, 16);
		avalancheBudgetPerTick = Math.clamp(avalancheBudgetPerTick, 1, 128);
		snowToMeltwaterRatio = Math.clamp(snowToMeltwaterRatio, 1, 16);
		waterMoistureRadius = Math.clamp(waterMoistureRadius, 0, 8);
		// Sapling growth chance is multiplier / 7. Climate sync runs at most once per second.
		charredGrowthMultiplier = clampFinite(charredGrowthMultiplier, defaults.charredGrowthMultiplier, 0.0, 7.0);
		syncIntervalTicks = Math.clamp(syncIntervalTicks, 20, 24000);
	}

	private static double clampFinite(double value, double fallback, double min, double max) {
		return Math.clamp(Double.isFinite(value) ? value : fallback, min, max);
	}

	public long ticksPerSeason() {
		return Math.max(1, seasonLengthDays) * TICKS_PER_DAY;
	}

	public long ticksPerYear() {
		return ticksPerSeason() * 4L;
	}
}
