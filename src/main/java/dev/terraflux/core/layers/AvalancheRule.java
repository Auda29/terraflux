package dev.terraflux.core.layers;

/**
 * Pure avalanche instability and single-step layer transfer rule from the reference concept:
 * "A pile two layers taller than its neighbor slides" (transferring 1 layer downward),
 * unless blocked by an avalanche stopper (tree trunk).
 */
public final class AvalancheRule {
	private AvalancheRule() {
	}

	public static boolean isUnstable(int upperLayers, int lowerLayers, int diffThreshold, boolean blockedByStopper) {
		if (blockedByStopper || upperLayers <= 0) {
			return false;
		}
		return (upperLayers - lowerLayers) >= diffThreshold;
	}

	/** Compare the ground beneath each column, independent of the height of its snow cap. */
	public static boolean canTransfer(int upperLayers, int lowerLayers, int groundY, int neighborGroundY,
									  int diffThreshold, boolean blockedByStopper) {
		if (neighborGroundY > groundY) return false;
		int threshold = neighborGroundY == groundY ? Math.max(4, diffThreshold) : Math.max(1, diffThreshold);
		return isUnstable(upperLayers, lowerLayers, threshold, blockedByStopper);
	}

	/**
	 * Performs one deterministic cascade pass down a 1D slope (index 0 = top, length-1 = bottom)
	 * respecting a per-tick transfer budget. Returns the number of layer transfers performed.
	 */
	public static int stepSlope(int[] layers, boolean[] stoppers, int diffThreshold, int budget) {
		int transfers = 0;
		for (int i = 0; i < layers.length - 1 && transfers < budget; i++) {
			boolean blocked = stoppers[i] || stoppers[i + 1];
			if (isUnstable(layers[i], layers[i + 1], diffThreshold, blocked)) {
				layers[i] -= 1;
				layers[i + 1] += 1;
				transfers++;
			}
		}
		return transfers;
	}
}
