package dev.terraflux.core.hydrology;

import dev.terraflux.core.season.TemperatureModel;

public final class HydrologyRule {
	public static final int CAPACITY = 8;

	private HydrologyRule() {}

	public static int transfer(int source, int target, boolean downhill) {
		if (downhill) return Math.min(source, CAPACITY - target);
		return Math.max(0, (source - target) / 2);
	}

	public static double evaporationChance(int depth, double temperature) {
		if (depth <= 0 || !TemperatureModel.isSummerDroughtZone(temperature)) return 0;
		return 0.24 / (depth * depth);
	}
}
