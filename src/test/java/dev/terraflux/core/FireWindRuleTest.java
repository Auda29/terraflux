package dev.terraflux.core;

import dev.terraflux.core.ecology.FireWindRule;
import dev.terraflux.core.weather.WindState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FireWindRuleTest {
	@Test
	void ignitionRequiresUnprotectedSummerDrought() {
		assertTrue(FireWindRule.canIgnite(0.35, 1.3, false));
		assertFalse(FireWindRule.canIgnite(0.35, 1.3, true));
		assertFalse(FireWindRule.canIgnite(0.35, 0.95, false));
		assertFalse(FireWindRule.canIgnite(0.5, 1.3, false));
	}

	@Test
	void onlyHotUnprotectedSummerThunderstormsBypassRain() {
		assertTrue(FireWindRule.dryStorm(true, 0.35, 1.1, false));
		assertFalse(FireWindRule.dryStorm(false, 0.35, 1.1, false));
		assertFalse(FireWindRule.dryStorm(true, 0.35, 1.1, true));
		assertFalse(FireWindRule.dryStorm(true, 0.35, 0.95, false));
		assertFalse(FireWindRule.dryStorm(true, 0.50, 1.1, false));
	}

	@Test
	void downwindBiasVanishesInCalmWeather() {
		var east = WindState.fromAngleAndSpeed(0, 1, true);
		var calm = WindState.fromAngleAndSpeed(0, 0, true);
		assertTrue(FireWindRule.spreadChance(1, 0, east) > FireWindRule.spreadChance(0, 1, east));
		assertTrue(FireWindRule.spreadChance(0, 1, east) > FireWindRule.spreadChance(-1, 0, east));
		assertEquals(FireWindRule.spreadChance(1, 0, calm), FireWindRule.spreadChance(-1, 0, calm));
	}
}
