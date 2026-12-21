package dev.terraflux.core.ecology;

import dev.terraflux.core.season.Season;

/** RGB multipliers for vanilla tinted models. */
public final class FoliageColorModel {
	public static final double AUTUMN_ONSET = 0.46;
	private static final int GOLD = 0xF5CE43;
	private static final int ORANGE = 0xE77824;
	private static final int RUSSET = 0x983B24;

	private FoliageColorModel() {
	}

	public static double autumnProgress(double temperature, double yearProgress) {
		double year = Season.normalizeProgress(yearProgress);
		// Limit the effect of cold peaks until late summer. A warm valley follows later.
		double onset = smooth((year - AUTUMN_ONSET) / 0.12);
		double cooling = clamp((1.4 - temperature) / 1.3);
		return onset * clamp(0.8 * cooling + (year - 0.5) * 1.6);
	}

	public static int foliage(int green, double temperature, double yearProgress) {
		double stage = 3 * autumnProgress(temperature, yearProgress);
		if (stage < 1) return blend(green, GOLD, stage);
		if (stage < 2) return blend(GOLD, ORANGE, stage - 1);
		return blend(ORANGE, RUSSET, stage - 2);
	}

	public static int leafPile(double variation) {
		return blend(ORANGE, RUSSET, 0.2 + 0.7 * clamp(variation));
	}

	public static int dryGrass(int green, double temperature, double yearProgress, double moisture) {
		double year = Season.normalizeProgress(yearProgress);
		double summer = smooth((year - 0.25) / 0.08) * smooth((0.5 - year) / 0.08);
		double drought = smooth((temperature - 1.15) / 0.55) * (1 - clamp(moisture));
		return blend(green, 0xD9BA62, summer * drought);
	}

	private static double clamp(double value) {
		return Math.clamp(value, 0.0, 1.0);
	}

	private static double smooth(double value) {
		double t = clamp(value);
		return t * t * (3 - 2 * t);
	}

	private static int blend(int from, int to, double weight) {
		int rgb = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			int a = (from >> shift) & 255;
			int b = (to >> shift) & 255;
			rgb |= (int) Math.round(a + (b - a) * weight) << shift;
		}
		return rgb;
	}
}
