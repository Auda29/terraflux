package dev.terraflux.core.hydrology;

import dev.terraflux.core.season.TemperatureModel;

import java.util.function.IntPredicate;

public final class HydrologyRule {
	private HydrologyRule() {}

	public static boolean river(int sources, int width, int length) {
		return sources >= 8 || width >= 4 || length >= 4;
	}

	/** Charge only successful placements. Carry any balance into the next batch. */
	public static int deposit(int layers, int cost, IntPredicate place) {
		int remaining = layers;
		for (int height = 0; height < 2 && remaining >= cost && place.test(height); height++) {
			remaining -= cost;
		}
		return remaining;
	}

	/** Per sample. A surface with four source neighbors lasts 25 times as long as a puddle. */
	public static double evaporationChance(int sourceNeighbors, boolean deep, double temperature) {
		if (temperature <= 0.45) return 0;
		double warmth = Math.clamp((temperature - 0.45) / (TemperatureModel.DROUGHT_THRESHOLD - 0.45), 0.0, 1.0);
		double drought = Math.clamp((temperature - TemperatureModel.DROUGHT_THRESHOLD) / 0.25, 0.0, 1.0);
		int width = 1 + sourceNeighbors;
		return (0.008 * warmth + 0.012 * drought) / (width * width * (deep ? 4 : 1));
	}
}
