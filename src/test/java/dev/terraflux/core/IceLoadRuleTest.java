package dev.terraflux.core;

import dev.terraflux.core.layers.IceLoadRule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IceLoadRuleTest {
	@Test
	void sneakingIsSafeWalkingAccumulatesAndRunningOrLandingBreaksFreshIce() {
		assertEquals(0, IceLoadRule.cracks(0, true, true, 2, false));
		assertEquals(1, IceLoadRule.cracks(0, false, false, 0, false));
		assertEquals(1, IceLoadRule.cracks(1, false, false, 0, true));
		assertEquals(2, IceLoadRule.cracks(1, false, false, 0, false));
		assertEquals(3, IceLoadRule.cracks(2, false, false, 0, false));
		assertEquals(3, IceLoadRule.cracks(0, false, true, 0, true));
		assertEquals(3, IceLoadRule.cracks(0, false, false, 1.2F, true));
	}
}
