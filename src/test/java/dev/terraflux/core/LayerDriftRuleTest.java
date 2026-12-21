package dev.terraflux.core;

import dev.terraflux.core.layers.LayerDriftRule;
import dev.terraflux.core.weather.WindState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LayerDriftRuleTest {
	@Test
	void windMovesAnExposedLayerButWallsAndCalmRetainIt() {
		WindState east = WindState.fromAngleAndSpeed(0, 0.7, true);
		assertEquals(new LayerDriftRule.Step(1, 0), LayerDriftRule.downwind(east));
		assertEquals(new LayerDriftRule.Step(-1, -1), LayerDriftRule.downwind(WindState.fromAngleAndSpeed(224, 1, true)));
		assertTrue(LayerDriftRule.shouldDrift(east, 0.5, false));
		assertFalse(LayerDriftRule.shouldDrift(east, 0.5, true));
		assertFalse(LayerDriftRule.shouldDrift(east, 0.8, false));
		assertFalse(LayerDriftRule.shouldDrift(WindState.fromAngleAndSpeed(0, 0, true), 0, false));
	}

	@Test
	void sixLayersCushionIncludingStackedPiles() {
		assertFalse(LayerDriftRule.cushionsFall(0));
		assertFalse(LayerDriftRule.cushionsFall(5));
		assertTrue(LayerDriftRule.cushionsFall(6));
		assertTrue(LayerDriftRule.cushionsFall(8 + 1));
	}
}
