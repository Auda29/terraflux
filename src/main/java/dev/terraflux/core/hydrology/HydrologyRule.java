package dev.terraflux.core.hydrology;

import dev.terraflux.core.season.TemperatureModel;

import java.util.function.IntPredicate;

public final class HydrologyRule {
	private HydrologyRule() {}

	public static boolean collects(int solidSides, boolean riverBank, int meltedLayers) {
		return meltedLayers > 0 && (solidSides == 4 || riverBank);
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
		if (!TemperatureModel.isSummerDroughtZone(temperature)) return 0;
		int width = 1 + sourceNeighbors;
		return 0.02 / (width * width * (deep ? 4 : 1));
	}
}
