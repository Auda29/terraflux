package dev.terraflux.core.ecology;

import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.WindState;

public final class FireWindRule {
	private FireWindRule() {}

	public static boolean canIgnite(double year, double temperature, boolean moist) {
		return Season.fromYearProgress(year) == Season.SUMMER
				&& TemperatureModel.isSummerDroughtZone(temperature) && !moist;
	}

	public static boolean dryStorm(boolean thundering, double year, double temperature, boolean moist) {
		return thundering && canIgnite(year, temperature, moist);
	}

	public static double spreadChance(int dx, int dz, WindState wind) {
		double distance = Math.hypot(dx, dz);
		if (distance == 0) return 0;
		double dot = (dx * wind.dirX() + dz * wind.dirZ()) / distance;
		return Math.clamp(0.31 + 0.65 * wind.speed() * dot, 0.025, 0.96);
	}
}
