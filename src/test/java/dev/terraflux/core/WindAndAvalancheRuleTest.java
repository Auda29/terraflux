package dev.terraflux.core;

import dev.terraflux.core.layers.AvalancheRule;
import dev.terraflux.core.weather.WindModel;
import dev.terraflux.core.weather.WindState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WindAndAvalancheRuleTest {
	@Test
	void windVectorIsNormalizedAndSpeedIncreasesInStorms() {
		WindState clear = WindModel.evaluate(10_000L, false, false);
		WindState storm = WindModel.evaluate(10_000L, true, true);

		double len = Math.hypot(clear.dirX(), clear.dirZ());
		assertEquals(1.0, len, 1e-6);
		assertTrue(storm.speed() > clear.speed());
	}

	@Test
	void snowballReleasesDeepUniformSnowOnlyDownhill() {
		assertEquals(0, AvalancheRule.release(8, 8, 1, 2, false, false));
		assertEquals(8, AvalancheRule.release(8, 8, 1, 2, true, false));
		assertEquals(0, AvalancheRule.release(3, 0, 3, 2, true, false));
		assertEquals(0, AvalancheRule.release(24, 0, 0, 2, false, false));
		assertEquals(0, AvalancheRule.release(24, 0, -1, 2, true, false));
		assertEquals(8, AvalancheRule.release(16, 16, 1, 2, false, false));
		assertEquals(0, AvalancheRule.release(16, 16, 1, 9, false, false));
		assertEquals(0, AvalancheRule.release(16, 16, 1, 2, true, true));
		assertEquals(4, AvalancheRule.release(16, 20, 1, 2, true, false));
		assertEquals(0, AvalancheRule.release(16, 23, 3, 2, true, false));
	}

	@Test
	void disturbedRunoutTapersAndStrictlyLowersPotentialOnFlatGround() {
		for (int upper = 0; upper <= 24; upper++) {
			for (int lower = 0; lower <= 24; lower++) {
				int amount = AvalancheRule.release(upper, lower, 0, 2, true, false);
				int diff = upper - lower;
				assertEquals(diff < 4 ? 0 : Math.min(4, diff / 2), amount);
				if (amount == 0) continue;
				assertTrue(Math.pow(upper - amount, 2) + Math.pow(lower + amount, 2) < upper * upper + lower * lower);
				assertEquals(0, AvalancheRule.release(upper, lower, 0, 2, true, true));
			}
		}
	}

	@Test
	void slideConservesMassAndTerminatesWithADeepDeposit() {
		int[] layers = {8, 8, 8, 8};
		int transfers = 0;
		boolean moving;
		do {
			moving = false;
			for (int i = 0; i < layers.length - 1; i++) {
				int amount = AvalancheRule.release(layers[i], layers[i + 1], 1, 2, true, false);
				if (amount == 0) continue;
				assertTrue(amount >= 4 && amount <= 8);
				layers[i] -= amount;
				layers[i + 1] += amount;
				moving = true;
				assertTrue(++transfers < 10);
			}
		} while (moving);
		assertArrayEquals(new int[]{0, 0, 8, 24}, layers);
	}
}
