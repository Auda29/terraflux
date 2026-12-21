package dev.terraflux.core.ecology;

import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;

/** RGB multipliers for vanilla tinted models. */
public final class FoliageColorModel {
	public static final double AUTUMN_ONSET = 0.46;
	private static final int GOLD = 0xF8DC4E;
	private static final int ORANGE = 0xF28C28;
	private static final int RED = 0xCC4B26;

	private FoliageColorModel() {
	}

	public static double autumnProgress(double temperature, double yearProgress) {
		double year = Season.normalizeProgress(yearProgress);
		// Calendar sets the pace. Cold crowns can lead warm valleys by about one color stage.
		double onset = smooth((year - AUTUMN_ONSET) / 0.10);
		double cooling = clamp((1.2 - temperature) / 1.4);
		return onset * clamp((year - 0.5) * 2.8 + 0.4 * cooling);
	}

	public static int foliage(int green, double temperature, double yearProgress) {
		return foliage(green, temperature, yearProgress, 0.5);
	}

	public static int foliage(int green, double temperature, double yearProgress, double variation) {
		double progress = autumnProgress(temperature, yearProgress);
		// Spread out the middle stages without shifting summer green or winter red.
		double spread = 4 * progress * (1 - progress);
		double stage = 3 * clamp(progress + (clamp(variation) - 0.5) * 0.54 * spread);
		if (stage < 1) return blend(green, GOLD, stage);
		if (stage < 2) return blend(GOLD, ORANGE, stage - 1);
		return blend(ORANGE, RED, stage - 2);
	}

	public static int dryGrass(int green, double temperature, double yearProgress, double moisture) {
		double year = Season.normalizeProgress(yearProgress);
		double summer = smooth((year - 0.25) / 0.08) * smooth((0.5 - year) / 0.08);
		double drought = smooth((temperature - TemperatureModel.DROUGHT_THRESHOLD) / 0.4) * (1 - clamp(moisture));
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
