package dev.terraflux.core.config;

/**
 * Loader-independent runtime configuration for all 6 TerraFlux simulation systems.
 */
public final class TerraFluxConfig {
	public static final long TICKS_PER_DAY = 24_000L;

	// System 1: Season & Temperature
	public int seasonLengthDays = 12;
	public double seasonalAmplitude = 0.75;
	public double altitudeLapseRate = 0.015;

	// System 2: Wind & Weather
	public double blizzardTempThreshold = -0.15;
	public double blizzardWindThreshold = 0.65;
	public double blizzardHungerMultiplier = 2.0;

	// System 3: Layers, Roofs & Avalanches (wood-only roofs per design)
	public boolean roofCollapseEnabled = true;
	public int flatRoofBreakLayers = 8;
	public int roofSupportRadius = 1;
	public int avalancheDiffThreshold = 2;
	public int avalancheBudgetPerTick = 96;

	// System 4 & 5: Thermal & Hydrology
	public int snowToMeltwaterRatio = 2;
	public int waterMoistureRadius = 4;

	// System 6: Ecology & Fire
	public double charredGrowthMultiplier = 3.5;

	// Networking
	public int syncIntervalTicks = 100;

	public long ticksPerSeason() {
		return Math.max(1, seasonLengthDays) * TICKS_PER_DAY;
	}

	public long ticksPerYear() {
		return ticksPerSeason() * 4L;
	}
}
