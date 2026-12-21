package dev.terraflux.core;

import dev.terraflux.core.hydrology.HydrologyRule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HydrologyRuleTest {
	@Test
	void runoffCollectsOnlyInBasinsOnBanksOrBeneathDeepSnow() {
		assertFalse(HydrologyRule.collects(0, false, 1));
		assertFalse(HydrologyRule.collects(1, false, 4));
		assertTrue(HydrologyRule.collects(2, false, 1));
		assertTrue(HydrologyRule.collects(0, true, 1));
		assertTrue(HydrologyRule.collects(0, false, 8));
	}

	@Test
	void shallowIsolatedWaterEvaporatesSoonestAndOnlyInDrought() {
		assertEquals(0, HydrologyRule.evaporationChance(0, false, 0.95));
		double shallow = HydrologyRule.evaporationChance(0, false, 1.2);
		double wide = HydrologyRule.evaporationChance(4, false, 1.2);
		double deep = HydrologyRule.evaporationChance(4, true, 1.2);
		assertTrue(shallow > 20 * wide && wide > deep && deep > 0);
	}
}
