package dev.terraflux.core;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.BlizzardModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlizzardModelTest {
	@Test
	void requiresPrecipitationAndStrictThresholds() {
		assertEquals(0, BlizzardModel.intensity(false, -1, 1, -0.15, 0.65));
		assertEquals(0, BlizzardModel.intensity(true, -0.15, 1, -0.15, 0.65));
		assertEquals(0, BlizzardModel.intensity(true, -1, 0.65, -0.15, 0.65));
		assertEquals(0, BlizzardModel.intensity(true, -0.5, 0.75, -0.6, 0.7));
		assertTrue(BlizzardModel.intensity(true, -0.16, 0.66, -0.15, 0.65) > 0);
	}

	@Test
	void coldAndWindIncreaseIntensityUpToOne() {
		double mild = BlizzardModel.intensity(true, -0.2, 0.7, -0.15, 0.65);
		double cold = BlizzardModel.intensity(true, -0.4, 0.7, -0.15, 0.65);
		double strong = BlizzardModel.intensity(true, -0.4, 0.9, -0.15, 0.65);
		assertTrue(0 < mild && mild < cold && cold < strong && strong < 1);
		assertEquals(1, BlizzardModel.intensity(true, -5, 1, -0.15, 0.65));
	}

	@Test
	void lowlandWinterStormsReachBothForestsAndPlains() {
		var config = new TerraFluxConfig();
		for (double base : new double[]{0.7, 0.8}) {
			double temp = TemperatureModel.evaluate(base, 0.75, 63, 63, true, 0, config).total();
			assertTrue(BlizzardModel.intensity(true, temp, 0.9, config.blizzardTempThreshold, config.blizzardWindThreshold) > 0);
			assertEquals(0, BlizzardModel.intensity(false, temp, 0.9, config.blizzardTempThreshold, config.blizzardWindThreshold));
		}
	}
}
