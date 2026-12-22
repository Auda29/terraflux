package dev.terraflux.core.ecology;

import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;

/** ARGB color multipliers for vanilla tinted models. */
public final class FoliageColorModel {
	public static final double DRY_GRASS_ONSET = 0.22;
	public static final double AUTUMN_ONSET = 0.46;
	private static final double WINTER_FADE = 0.96;
	private static final int GOLD = 0xF8DC4E;
	private static final int ORANGE = 0xF28C28;
	private static final int RED = 0xCC4B26;

	private FoliageColorModel() {
	}

	/** Dates with identical color curves share one render snapshot. */
	public static double tintYear(double yearProgress) {
		double year = Season.normalizeProgress(yearProgress);
		if (year <= DRY_GRASS_ONSET) return DRY_GRASS_ONSET;
		if (year >= Season.WINTER.startProgress() && year <= WINTER_FADE) return WINTER_FADE;
		return year;
	}

	/** Bilinear value noise shared by the leaf mesh and its shedding particles. */
	public static double crownVariation(int x, int z) {
		int u = x >> 2;
		int v = z >> 2;
		double dx = (x & 3) * 0.25;
		double dz = (z & 3) * 0.25;
		double north = corner(u, v) * (1 - dx) + corner(u + 1, v) * dx;
		double south = corner(u, v + 1) * (1 - dx) + corner(u + 1, v + 1) * dx;
		return north * (1 - dz) + south * dz;
	}

	private static double corner(int x, int z) {
		// SplitMix64 finalizer on a packed coordinate pair.
		long key = (((long) x << 32) | (z & 0xFFFFFFFFL)) + 0x9E3779B97F4A7C15L;
		key = (key ^ (key >>> 30)) * 0xBF58476D1CE4E5B9L;
		key = (key ^ (key >>> 27)) * 0x94D049BB133111EBL;
		return ((key ^ (key >>> 31)) & 0xFFFF) / 65535.0;
	}

	public static double autumnProgress(double temperature, double yearProgress) {
		double year = Season.normalizeProgress(yearProgress);
		// Calendar sets the pace. Cold crowns can lead warm valleys by about one color stage.
		double onset = smooth((year - AUTUMN_ONSET) / 0.04);
		double cooling = clamp((1.2 - temperature) / 1.4);
		double warmCeiling = 1.10 - 0.35 * smooth((year - 0.50) / 0.20);
		double warmCap = smooth((warmCeiling - temperature) / 0.30);
		double autumn = warmCap * onset * clamp(0.20 + (year - 0.5) * 2.4 + 0.26 * cooling);
		// Warm crowns retain green while cold ones reach red at the start of winter.
		double winter = smooth((0.42 - temperature) / 0.25);
		return autumn + (winter - autumn) * smooth((year - 0.70) / 0.05);
	}

	public static int foliage(int green, double temperature, double yearProgress) {
		return foliage(green, temperature, yearProgress, 0.5);
	}

	public static int foliage(int green, double temperature, double yearProgress, double variation) {
		double year = Season.normalizeProgress(yearProgress);
		double progress = autumnProgress(temperature, year);
		if (progress == 0) return green;
		// Spread out the middle stages without shifting summer green or winter red.
		double spread = 4 * progress * (1 - progress);
		double stage = 3 * clamp(progress + (clamp(variation) - 0.5) * 0.54 * spread);
		int alpha = green & 0xFF000000;
		int color = stage < 1 ? blend(green, GOLD, stage)
				: stage < 2 ? blend(alpha | GOLD, ORANGE, stage - 1) : blend(alpha | ORANGE, RED, stage - 2);
		// Fade the remaining crowns directly back to green without replaying autumn in reverse.
		return year <= WINTER_FADE ? color : blend(color, green, smooth((year - WINTER_FADE) / (1 - WINTER_FADE)));
	}

	public static int dryGrass(int green, double temperature, double yearProgress, double moisture) {
		double year = Season.normalizeProgress(yearProgress);
		if (year < DRY_GRASS_ONSET || year >= Season.AUTUMN.startProgress()) return green;
		double summer = smooth((year - DRY_GRASS_ONSET) / 0.04) * smooth((0.5 - year) / 0.08);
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
		int rgb = from & 0xFF000000;
		for (int shift = 0; shift <= 16; shift += 8) {
			int a = (from >> shift) & 255;
			int b = (to >> shift) & 255;
			rgb |= (int) Math.round(a + (b - a) * weight) << shift;
		}
		return rgb;
	}
}
