package dev.terraflux.core;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.season.TemperatureModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonAndTemperatureTest {

	@Test
	void calendarCyclesCleanlyThroughAllFourSeasons() {
		TerraFluxConfig config = new TerraFluxConfig();
		config.seasonLengthDays = 10;
		long ticksPerSeason = config.ticksPerSeason();

		assertEquals(Season.SPRING, SeasonClock.evaluate(0L, 0L, config).season());
		assertEquals(Season.SUMMER, SeasonClock.evaluate(ticksPerSeason, 0L, config).season());
		assertEquals(Season.AUTUMN, SeasonClock.evaluate(ticksPerSeason * 2, 0L, config).season());
		assertEquals(Season.WINTER, SeasonClock.evaluate(ticksPerSeason * 3, 0L, config).season());

		SeasonClock.Snapshot yearTwoSpring = SeasonClock.evaluate(ticksPerSeason * 4, 0L, config);
		assertEquals(Season.SPRING, yearTwoSpring.season());
		assertEquals(2L, yearTwoSpring.yearNumber());
		assertEquals(1, yearTwoSpring.dayInSeason());
	}

	@Test
	void seasonOffsetJumpsDirectlyToRequestedSeason() {
		TerraFluxConfig config = new TerraFluxConfig();
		long worldTime = 135_000L;

		for (Season target : Season.values()) {
			long offset = SeasonClock.computeOffsetForSeason(worldTime, target, config);
			SeasonClock.Snapshot snap = SeasonClock.evaluate(worldTime, offset, config);
			assertEquals(target, snap.season());
			assertEquals(1, snap.dayInSeason());
		}
	}

	@Test
	void higherElevationIsColderSoAutumnStartsOnMountainTop() {
		TerraFluxConfig config = new TerraFluxConfig();
		double earlyAutumn = 0.52;

		TemperatureModel.Breakdown valley = TemperatureModel.evaluate(0.8, earlyAutumn, 64, 63, false, 0.0, config);
		TemperatureModel.Breakdown mountain = TemperatureModel.evaluate(0.8, earlyAutumn, 130, 63, false, 0.0, config);

		assertTrue(mountain.total() < valley.total(), "Mountain must be colder than valley");
		assertTrue(TemperatureModel.isAutumnFoliageZone(mountain.total()), "Mountain peak should enter autumn first");
	}
}
