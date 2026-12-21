package dev.terraflux.core.hydrology;

import dev.terraflux.core.season.TemperatureModel;

public final class HydrologyRule {
	private HydrologyRule() {}

	public static boolean collects(int solidSides, boolean riverBank, int meltedLayers) {
		return solidSides >= 2 || riverBank || meltedLayers >= 8;
	}

	/** Per sample. A surface with four source neighbors lasts 25 times as long as a puddle. */
	public static double evaporationChance(int sourceNeighbors, boolean deep, double temperature) {
		if (!TemperatureModel.isSummerDroughtZone(temperature)) return 0;
		int width = 1 + sourceNeighbors;
		return 0.02 / (width * width * (deep ? 4 : 1));
	}
}
