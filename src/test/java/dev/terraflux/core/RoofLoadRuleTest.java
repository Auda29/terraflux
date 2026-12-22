package dev.terraflux.core;

import dev.terraflux.core.layers.RoofLoadRule;
import org.junit.jupiter.api.Test;

import static dev.terraflux.core.layers.RoofLoadRule.State.*;
import static org.junit.jupiter.api.Assertions.*;

class RoofLoadRuleTest {
	@Test
	void onlyUnsupportedFlatWoodCanWarnOrCollapse() {
		for (int layers : new int[]{1, 3, 6, 7, 8, 24}) {
			assertEquals(SAFE, RoofLoadRule.classify(true, false, true, layers, 8));
			assertEquals(SAFE, RoofLoadRule.classify(true, true, false, layers, 8));
			assertEquals(SAFE, RoofLoadRule.classify(false, true, true, layers, 8));
		}
	}

	@Test
	void warningTracksTheTwoLayersBeforeCollapse() {
		for (int threshold : new int[]{8, 13}) {
			assertEquals(SAFE, RoofLoadRule.classify(true, true, true, threshold - 3, threshold));
			assertEquals(WARNING, RoofLoadRule.classify(true, true, true, threshold - 2, threshold));
			assertEquals(WARNING, RoofLoadRule.classify(true, true, true, threshold - 1, threshold));
			assertEquals(COLLAPSE, RoofLoadRule.classify(true, true, true, threshold, threshold));
			assertEquals(COLLAPSE, RoofLoadRule.classify(true, true, true, 24, threshold));
		}
	}

	@Test
	void roofBesideAHoleStillQualifiesButOneWideBridgesDoNot() {
		assertTrue(RoofLoadRule.interior(true, true, true));
		assertFalse(RoofLoadRule.interior(false, true, true));
		assertFalse(RoofLoadRule.interior(true, true, false));
		assertFalse(RoofLoadRule.interior(true, false, true));
		assertFalse(RoofLoadRule.interior(true, false, false));
	}
}
