package dev.terraflux.core.season;

import dev.terraflux.core.config.TerraFluxConfig;

/**
 * Pure seasonal calendar built from world day-time ticks plus an optional admin offset.
 */
public final class SeasonClock {
	private SeasonClock() {
	}

	public record Snapshot(
			Season season,
			double yearProgress,
			double seasonProgress,
			int dayInSeason,
			int daysPerSeason,
			long yearNumber
	) {
	}

	public static Snapshot evaluate(long worldDayTime, long tickOffset, TerraFluxConfig config) {
		long effectiveTicks = Math.max(0L, worldDayTime + tickOffset);
		long ticksPerYear = config.ticksPerYear();
		long ticksPerSeason = config.ticksPerSeason();

		long yearNumber = (effectiveTicks / ticksPerYear) + 1L;
		long tickInYear = Math.floorMod(effectiveTicks, ticksPerYear);
		double yearProgress = (double) tickInYear / (double) ticksPerYear;

		Season season = Season.fromYearProgress(yearProgress);
		long tickInSeason = tickInYear % ticksPerSeason;
		double seasonProgress = (double) tickInSeason / (double) ticksPerSeason;
		int dayInSeason = (int) (tickInSeason / TerraFluxConfig.TICKS_PER_DAY) + 1;

		return new Snapshot(season, yearProgress, seasonProgress, dayInSeason, Math.max(1, config.seasonLengthDays), yearNumber);
	}

	/**
	 * Computes a new tick offset so that {@code evaluate(worldDayTime, offset, config)} starts
	 * cleanly at the beginning of {@code targetSeason}.
	 */
	public static long computeOffsetForSeason(long worldDayTime, Season targetSeason, TerraFluxConfig config) {
		long ticksPerYear = config.ticksPerYear();
		long targetTickInYear = Math.round(targetSeason.startProgress() * ticksPerYear);
		long currentTickInYear = Math.floorMod(worldDayTime, ticksPerYear);
		long delta = targetTickInYear - currentTickInYear;
		if (delta < 0L) {
			delta += ticksPerYear;
		}
		return delta;
	}
}
