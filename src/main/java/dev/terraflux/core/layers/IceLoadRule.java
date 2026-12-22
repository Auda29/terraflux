package dev.terraflux.core.layers;

public final class IceLoadRule {
	private IceLoadRule() {}

	/** Three cracks break the sheet. A running stride or jump landing applies the whole load. */
	public static int cracks(int current, boolean careful, boolean sprint, float fall, boolean recent) {
		if (careful) return current;
		if (sprint || fall >= 1.0F) return 3;
		return recent ? current : current + 1;
	}
}
