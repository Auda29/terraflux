package dev.terraflux.core;

import dev.terraflux.core.hydrology.HydrologyRule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HydrologyRuleTest {
	@Test
	void runoffCollectsOnlyInBasinsOrOnBanks() {
		assertFalse(HydrologyRule.collects(0, false, 1));
		assertFalse(HydrologyRule.collects(1, false, 4));
		assertTrue(HydrologyRule.collects(4, false, 1));
		assertTrue(HydrologyRule.collects(0, true, 1));
		assertFalse(HydrologyRule.collects(0, false, 8));
	}

	@Test
	void shallowIsolatedWaterEvaporatesSoonestAndOnlyInDrought() {
		assertEquals(0, HydrologyRule.evaporationChance(0, false, 0.95));
		double shallow = HydrologyRule.evaporationChance(0, false, 1.2);
		double wide = HydrologyRule.evaporationChance(4, false, 1.2);
		double deep = HydrologyRule.evaporationChance(4, true, 1.2);
		assertTrue(shallow > 20 * wide && wide > deep && deep > 0);
	}

	@Test
	void onlyChargeForPlacedSourcesAndCarryTheRest() {
		assertEquals(13, HydrologyRule.deposit(21, 4, height -> true));
		assertEquals(17, HydrologyRule.deposit(21, 4, height -> height == 0));
		assertEquals(21, HydrologyRule.deposit(21, 4, height -> false));
		assertEquals(1, HydrologyRule.deposit(5, 4, height -> true));
	}
}
