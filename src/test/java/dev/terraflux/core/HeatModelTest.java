package dev.terraflux.core;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.thermal.HeatModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HeatModelTest {
	@Test
	void torchThresholdWarmsEvenColdPeaks() {
		for (double ambient : new double[]{-4, -0.5, 0.14, 0.5}) {
			assertEquals(0, HeatModel.thermalBonus(9, ambient));
			assertFalse(TemperatureModel.isFreezing(ambient + HeatModel.thermalBonus(10, ambient)));
			assertTrue(HeatModel.thermalBonus(15, ambient) >= HeatModel.thermalBonus(10, ambient));
		}
	}
}
