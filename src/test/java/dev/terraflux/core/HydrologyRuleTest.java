package dev.terraflux.core;

import dev.terraflux.core.hydrology.HydrologyRule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HydrologyRuleTest {
	@Test
	void downhillFillsToCapacityAndLevelFlowNeverOvershoots() {
		for (int source = 1; source <= 8; source++) {
			for (int target = 0; target <= 8; target++) {
				assertEquals(Math.min(8, source + target), target + HydrologyRule.transfer(source, target, true));
				int transfer = HydrologyRule.transfer(source, target, false);
				if (source - target < 2) assertEquals(0, transfer);
				else assertTrue(source - 2 * transfer - target == 0 || source - 2 * transfer - target == 1);
			}
		}
	}

	@Test
	void shallowWaterEvaporatesMuchFasterOnlyInDrought() {
		assertEquals(0, HydrologyRule.evaporationChance(1, 1.15));
		assertTrue(HydrologyRule.evaporationChance(1, 1.2) > 20 * HydrologyRule.evaporationChance(8, 1.2));
		assertTrue(HydrologyRule.evaporationChance(8, 1.2) > 0);
	}
}
