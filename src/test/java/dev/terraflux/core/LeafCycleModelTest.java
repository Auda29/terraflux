package dev.terraflux.core;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.LeafCycleModel;
import dev.terraflux.core.season.TemperatureModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LeafCycleModelTest {
	@Test
	void dormantAndLiveLeavesKeepTheirStateBetweenThresholds() {
		assertTrue(LeafCycleModel.SHED_BELOW < LeafCycleModel.REGROW_ABOVE);
		for (double temp : new double[]{LeafCycleModel.SHED_BELOW, 0.4, LeafCycleModel.REGROW_ABOVE}) {
			assertFalse(LeafCycleModel.shouldShed(temp, 0.7));
			assertFalse(LeafCycleModel.shouldRegrow(temp, 0.1));
		}
		assertTrue(LeafCycleModel.shouldShed(0.3, 0.7));
		assertTrue(LeafCycleModel.shouldRegrow(0.51, 0.1));
	}

	@Test
	void windsweptForestRegrowsInTheValleyBeforeThePeak() {
		TerraFluxConfig config = new TerraFluxConfig();
		double spring = 0.20;
		double valley = TemperatureModel.evaluate(0.2, spring, 63, 63, false, 0, config).total();
		double peak = TemperatureModel.evaluate(0.2, spring, 110, 63, false, 0, config).total();
		assertTrue(LeafCycleModel.shouldRegrow(valley, spring));
		assertFalse(LeafCycleModel.shouldRegrow(peak, spring));

		double summer = TemperatureModel.evaluate(0.2, 0.25, 110, 63, false, 0, config).total();
		assertTrue(summer < LeafCycleModel.REGROW_ABOVE);
		assertTrue(LeafCycleModel.shouldRegrow(summer, 0.25));
		assertFalse(LeafCycleModel.shouldRegrow(summer, 0.5));
	}

	@Test
	void summerColdSnapAndWinterThawDoNotReverseTheCycle() {
		assertFalse(LeafCycleModel.shouldShed(-0.2, 0.3));
		assertFalse(LeafCycleModel.shouldRegrow(0.9, 0.8));
		assertTrue(LeafCycleModel.shouldRegrow(0.9, 1.1));
	}

	@Test
	void leafPilesDecayInWarmSpringAndFasterInRainAndSummer() {
		assertEquals(0, LeafCycleModel.decayChance(0.8, 0.6, true));
		assertEquals(0, LeafCycleModel.decayChance(0.1, 0.3, true));
		double spring = LeafCycleModel.decayChance(0.8, 0.1, false);
		assertTrue(spring > 0);
		assertTrue(LeafCycleModel.decayChance(0.8, 0.1, true) > spring);
		assertTrue(LeafCycleModel.decayChance(0.8, 0.3, false) > spring);
		assertEquals(1, LeafCycleModel.decayChance(0.8, 0.3, true));
	}

	@Test
	void highCrownsRegrowBeforeSummerAndKeepTheirEarlyAutumnColors() {
		double peak = TemperatureModel.evaluate(0.2, 0.23, 110, 63, false, 0, new TerraFluxConfig()).total();
		assertTrue(LeafCycleModel.shouldRegrow(peak, 0.23));
		assertFalse(LeafCycleModel.shouldShed(-0.2, 0.52));
		assertTrue(LeafCycleModel.shouldShed(-0.2, 0.54));
		assertFalse(LeafCycleModel.shouldShed(0.32, 0.54));
	}
}
