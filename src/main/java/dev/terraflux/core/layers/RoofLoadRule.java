package dev.terraflux.core.layers;

public final class RoofLoadRule {
	public enum State { SAFE, WARNING, COLLAPSE }

	private RoofLoadRule() {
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
