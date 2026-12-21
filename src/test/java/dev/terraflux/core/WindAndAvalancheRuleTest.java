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
	void groundElevationDistinguishesSlopesFromLevelDrifts() {
		assertFalse(AvalancheRule.canTransfer(19, 18, 90, 89, 2, false));
		assertTrue(AvalancheRule.canTransfer(20, 18, 90, 89, 2, false));
		assertFalse(AvalancheRule.canTransfer(20, 18, 90, 89, 3, false));
		assertFalse(AvalancheRule.canTransfer(20, 18, 90, 89, 2, true));
		assertFalse(AvalancheRule.canTransfer(20, 17, 90, 90, 2, false));
		assertTrue(AvalancheRule.canTransfer(20, 16, 90, 90, 2, false));
		assertFalse(AvalancheRule.canTransfer(20, 16, 90, 90, 5, false));
		assertFalse(AvalancheRule.canTransfer(20, 0, 90, 91, 2, false));
	}


	@Test
	void windVectorIsNormalizedAndSpeedIncreasesInStorms() {
		WindState clear = WindModel.evaluate(10_000L, false, false);
		WindState storm = WindModel.evaluate(10_000L, true, true);

		double len = Math.hypot(clear.dirX(), clear.dirZ());
		assertEquals(1.0, len, 1e-6);
		assertTrue(storm.speed() > clear.speed());
	}

	@Test
	void reelAvalancheInstabilityMatchesExactLayerRule() {
		// 4 -> 4 stable, 5 -> 4 stable, 6 -> 4 unstable -> 5 -> 5
		assertFalse(AvalancheRule.isUnstable(4, 4, 2, false));
		assertFalse(AvalancheRule.isUnstable(5, 4, 2, false));
		assertTrue(AvalancheRule.isUnstable(6, 4, 2, false));
		assertFalse(AvalancheRule.isUnstable(6, 4, 2, true)); // blocked by tree trunk

		int[] pair = {6, 4};
		boolean[] noTrees = {false, false};
		int transfers = AvalancheRule.stepSlope(pair, noTrees, 2, 64);
		assertEquals(1, transfers);
		assertArrayEquals(new int[]{5, 5}, pair);
	}

	@Test
	void snowballAddsOneLayerAndTriggersFullSlopeCascadeUnlessStoppedByTrees() {
		// Reel slope profile: 19 -> 18 -> 17 -> 16 -> 15 -> 14 -> 13 -> 12 (every step is 1 layer away)
		int[] slope = {19, 18, 17, 16, 15, 14, 13, 12};
		boolean[] noTrees = new boolean[slope.length];

		assertEquals(0, AvalancheRule.stepSlope(slope, noTrees, 2, 64), "Slope should be stable before snowball");

		// Snowball hits top (+1 layer)
		slope[0] += 1;
		int transfers = AvalancheRule.stepSlope(slope, noTrees, 2, 64);
		assertEquals(slope.length - 1, transfers, "Whole slope should cascade in one pass");
		assertArrayEquals(new int[]{19, 18, 17, 16, 15, 14, 13, 13}, slope);

		// With a tree stopper in the middle (index 3), avalanche stops before reaching the bottom
		int[] protectedSlope = {20, 18, 17, 16, 15, 14, 13, 12};
		boolean[] withTree = {false, false, false, true, false, false, false, false};
		AvalancheRule.stepSlope(protectedSlope, withTree, 2, 64);
		assertEquals(12, protectedSlope[protectedSlope.length - 1], "Tree must protect bottom of slope");
	}
}
