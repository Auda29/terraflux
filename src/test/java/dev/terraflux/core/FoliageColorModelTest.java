package dev.terraflux.core;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FoliageColorModel;
import dev.terraflux.core.season.TemperatureModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FoliageColorModelTest {
	private static final int GREEN = 0x609638;

	@Test
	void summerStaysGreenThenCoolsThroughGoldOrangeAndRusset() {
		assertEquals(GREEN, FoliageColorModel.foliage(GREEN, -0.5, 0.375));
		int gold = FoliageColorModel.foliage(GREEN, 1.12, 0.6);
		int orange = FoliageColorModel.foliage(GREEN, 0.58, 0.6);
		int russet = FoliageColorModel.foliage(GREEN, 0.1, 0.75);
		assertTrue((gold >> 16) > 225 && (gold >> 8 & 255) > 185);
		assertTrue((orange >> 16) > 215 && (orange >> 8 & 255) < 140);
		assertTrue((russet >> 16) < 170 && (russet >> 8 & 255) < 80);
		assertEquals(GREEN, FoliageColorModel.foliage(GREEN, 0.1, 1.0));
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
		assertEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 1.0, 0.375, 0));
		assertEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 1.7, 0.625, 0));
	}
}
