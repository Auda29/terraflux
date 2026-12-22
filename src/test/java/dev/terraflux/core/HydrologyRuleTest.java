package dev.terraflux.core;

import dev.terraflux.core.hydrology.HydrologyRule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HydrologyRuleTest {
	@Test
	void riversNeedEitherWidthOrEnoughSources() {
		assertFalse(HydrologyRule.river(4, 2, 2));
		assertFalse(HydrologyRule.river(7, 3, 3));
		assertTrue(HydrologyRule.river(8, 3, 3));
		assertTrue(HydrologyRule.river(4, 1, 4));
	}

	@Test
	void coolPondsRecedeGentlyAndDroughtAcceleratesEvaporation() {
		assertEquals(0, HydrologyRule.evaporationChance(0, false, 0.45));
		double cool = HydrologyRule.evaporationChance(0, false, 0.48);
		double warm = HydrologyRule.evaporationChance(0, false, 0.95);
		assertTrue(cool > 0 && cool < warm);
		assertTrue(warm < HydrologyRule.evaporationChance(0, false, 0.96));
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
