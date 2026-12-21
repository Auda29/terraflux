package dev.terraflux.core.thermal;

/** Block light only. Sky light must never count as a nearby heat source. */
public final class HeatModel {
	private HeatModel() {}

	public static boolean heated(int light) {
		return light >= 10;
	}

	public static double thermalBonus(int light, double ambient) {
		if (!heated(light)) return 0;
		return Math.max(0.20 - ambient, 0.25 + 0.08 * (Math.min(light, 15) - 10));
	}
}
