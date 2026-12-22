package dev.terraflux.core.layers;

public final class RoofLoadRule {
	public enum State { SAFE, WARNING, COLLAPSE }

	private RoofLoadRule() {
	}

	/** A hole can open beside a roof tile without turning it into a one-wide walkway. */
	public static boolean interior(boolean airBelow, boolean northSouth, boolean eastWest) {
		return airBelow && northSouth && eastWest;
	}

	public static State classify(boolean roofCollapseEnabled, boolean isCollapsibleWood,
								 boolean isUnsupportedInterior, int snowLayers, int flatRoofBreakLayers) {
		if (!roofCollapseEnabled || !isCollapsibleWood || !isUnsupportedInterior || snowLayers <= 0) {
			return State.SAFE;
		}
		if (snowLayers >= flatRoofBreakLayers) return State.COLLAPSE;
		return snowLayers >= flatRoofBreakLayers - 2 ? State.WARNING : State.SAFE;
	}
}
