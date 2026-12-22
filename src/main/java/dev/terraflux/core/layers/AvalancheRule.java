package dev.terraflux.core.layers;

/** A disturbance can release a thinner slab than a spontaneous overload. */
public final class AvalancheRule {
	public static final int CAPACITY = 24;
	public static final int OVERLOAD = 16;
	public static final int MIN_SLAB = 4;

	private AvalancheRule() {}

	public static int release(int upper, int lower, int drop, int threshold, boolean disturbed, boolean stopped) {
		if (stopped || drop < 0 || upper < (disturbed ? MIN_SLAB : OVERLOAD)) return 0;
		if (drop == 0) {
			int difference = upper - lower;
			return disturbed && difference >= MIN_SLAB ? Math.min(4, difference / 2) : 0;
		}
		// Compare actual surface heights on a descending slope.
		int head = 8 * drop + upper - lower;
		if (head < Math.max(1, threshold)) return 0;
		int amount = Math.min(Math.min(upper, 8), Math.min(CAPACITY - lower, head));
		return amount >= MIN_SLAB ? amount : 0;
	}
}
