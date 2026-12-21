package dev.terraflux.core;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FoliageColorModel;
import dev.terraflux.core.season.TemperatureModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FoliageColorModelTest {
	private static final int GREEN = 0x609638;

	@Test
	void summerStaysGreenThenCoolsThroughGoldOrangeAndRed() {
		assertEquals(GREEN, FoliageColorModel.foliage(GREEN, -0.5, 0.375, 1));
		assertEquals(0xF8DC4E, FoliageColorModel.foliage(GREEN, 1.2, 0.5 + 1.0 / 8.4));
		assertEquals(0xF28C28, FoliageColorModel.foliage(GREEN, 1.2, 0.5 + 2.0 / 8.4));
		assertEquals(0xCC4B26, FoliageColorModel.foliage(GREEN, 0.1, 0.75));
		assertEquals(GREEN, FoliageColorModel.foliage(GREEN, 0.1, 1.0));
	}

	@Test
	void neighboringCrownsCanVaryFromGoldToRedAtTheSameTemperature() {
		int gold = FoliageColorModel.foliage(GREEN, 0.4, 0.625, 0);
		int orange = FoliageColorModel.foliage(GREEN, 0.4, 0.625, 0.5);
		int red = FoliageColorModel.foliage(GREEN, 0.4, 0.625, 1);
		assertEquals(orange, FoliageColorModel.foliage(GREEN, 0.4, 0.625));
		assertTrue((gold >> 8 & 255) > 200);
		assertTrue((orange >> 8 & 255) > 135 && (orange >> 8 & 255) < 170);
		assertTrue((red >> 16) >= 204 && (red >> 8 & 255) < 115);
	}

	@Test
	void mountainChangesBeforeValley() {
		double year = 0.52;
		TerraFluxConfig config = new TerraFluxConfig();
		double valley = TemperatureModel.evaluate(0.8, year, 64, 63, false, 0, config).total();
		double peak = TemperatureModel.evaluate(0.8, year, 130, 63, false, 0, config).total();
		assertTrue(FoliageColorModel.autumnProgress(peak, year) > FoliageColorModel.autumnProgress(valley, year));
		assertTrue(FoliageColorModel.foliage(GREEN, peak, year) >> 16 > FoliageColorModel.foliage(GREEN, valley, year) >> 16);
	}

	@Test
	void onlyHotDrySummerGrassYellows() {
		assertNotEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 1.7, 0.375, 0));
		assertEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 1.7, 0.375, 1));
		assertEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 0.95, 0.375, 0));
		assertFalse(TemperatureModel.isSummerDroughtZone(0.95));
		assertTrue(TemperatureModel.isSummerDroughtZone(0.96));
		for (double base : new double[]{0.6, 0.7}) {
			double temp = TemperatureModel.evaluate(base, 0.375, 63, 63, false, 0, new TerraFluxConfig()).total();
			assertEquals(0xD9BA62, FoliageColorModel.dryGrass(GREEN, temp, 0.375, 0));
			assertEquals(GREEN, FoliageColorModel.dryGrass(GREEN, temp, 0.375, 1));
		}
		assertEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 1.7, 0.625, 0));
	}
}
