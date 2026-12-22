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
	void acceptsGermanSeasonNamesAndAsciiSpring() {
		assertEquals(Season.SPRING, Season.byName("fruehling").orElseThrow());
		assertEquals(Season.SPRING, Season.byName("Frühling").orElseThrow());
		assertEquals(Season.SUMMER, Season.byName("sommer").orElseThrow());
		assertEquals(Season.AUTUMN, Season.byName("herbst").orElseThrow());
	}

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
	void tintAndServerApplyTheSameTropicalCoolingBeforeAltitude() {
		var config = new TerraFluxConfig();
		assertEquals(-1.0, TemperatureModel.seasonalDelta(0.85, -1.0));
		assertEquals(-0.7, TemperatureModel.seasonalDelta(0.95, -1.0), 1e-12);
		assertEquals(-0.65, TemperatureModel.seasonalDelta(2.0, -1.0), 1e-12);
		assertEquals(1.0, TemperatureModel.seasonalDelta(2.0, 1.0));
		for (double base : new double[]{0.8, 0.85, 0.95, 2.0}) {
			for (double year : new double[]{0.375, 0.5, 0.625, 0.75}) {
				double wave = TemperatureModel.seasonalWave(year, config.seasonalAmplitude);
				double tint = base + TemperatureModel.seasonalDelta(base, wave) - (120 - 63) * config.altitudeLapseRate;
				assertEquals(tint, TemperatureModel.evaluate(base, year, 120, 63, false, 0, config).total());
			}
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

	@Test
	void defaultYearThawsBirchAndMountainForestWhileTropicalWinterRainStaysWarm() {
		var config = new TerraFluxConfig();
		record Biome(double base, int y) {
			double temp(double year, boolean rain, TerraFluxConfig config) {
				return TemperatureModel.evaluate(base, year, y, 63, rain, 0, config).total();
			}
		}
		var plains = new Biome(0.8, 64);
		var forest = new Biome(0.7, 68);
		var birchForest = new Biome(0.6, 68);
		var windsweptForest = new Biome(0.2, 110);
		var jungle = new Biome(0.95, 64);
		var savanna = new Biome(2.0, 95);
		for (Biome lowland : new Biome[]{plains, forest, birchForest}) {
			assertTrue(lowland.temp(0, false, config) >= 0.20);
			assertTrue(lowland.temp(0.375, true, config) > TemperatureModel.DROUGHT_THRESHOLD);
			for (int day = 750; day <= 980; day++) {
				assertTrue(TemperatureModel.isFreezing(lowland.temp(day / 1000.0, false, config)));
			}
		}
		assertTrue(windsweptForest.temp(0.23, false, config) > 0.15);
		assertTrue(windsweptForest.temp(0.375, true, config) > 0.15);
		assertTrue(TemperatureModel.isFreezing(windsweptForest.temp(0.54, false, config)));
		assertTrue(forest.temp(0.54, false, config) > 0.32);
		for (int day = 0; day < 48; day++) {
			assertTrue(jungle.temp(day / 48.0, true, config) > 0.15);
			assertTrue(savanna.temp(day / 48.0, false, config) > 0.95);
		}
	}

	@Test
	void commandBoundariesMatchNaturalLowlandThawHeatAndFrost() {
		var config = new TerraFluxConfig();
		for (double base : new double[]{0.7, 0.8}) {
			double spring = TemperatureModel.evaluate(base, 0, 63, 63, true, 0, config).total();
			assertTrue(spring > 0.15);
			assertTrue(TemperatureModel.evaluate(base, 0, 110, 63, false, 0, config).total() < 0.15);
			assertTrue(TemperatureModel.evaluate(base, 0.25, 63, 63, false, 0, config).total() > 0.95);
			assertTrue(TemperatureModel.evaluate(base, 0.75, 63, 63, false, 0, config).total() < 0.15);
		}
		double previous = TemperatureModel.seasonalWave(0, 1);
		for (int i = 1; i <= 1000; i++) {
			double value = TemperatureModel.seasonalWave(i / 1000.0, 1);
			assertTrue(i <= 375 || i > 875 ? value > previous : value < previous);
			assertTrue(Math.abs(value - previous) < 0.04);
			previous = value;
		}
	}
}
