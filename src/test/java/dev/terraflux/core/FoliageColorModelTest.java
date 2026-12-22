package dev.terraflux.core;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FoliageColorModel;
import dev.terraflux.core.season.TemperatureModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FoliageColorModelTest {
	private static final int GREEN = 0x609638;

	@Test
	void allFoliageStagesAndDroughtPreserveInputAlpha() {
		for (int alpha : new int[]{0x00000000, 0x7F000000, 0xFF000000}) {
			for (double year : new double[]{0.47, 0.55, 0.65, 0.75, 0.98}) {
				assertEquals(alpha | FoliageColorModel.foliage(GREEN, 0.1, year),
						FoliageColorModel.foliage(alpha | GREEN, 0.1, year));
			}
			assertEquals(alpha | 0xD9BA62, FoliageColorModel.dryGrass(alpha | GREEN, 1.7, 0.375, 0));
		}
	}

	@Test
	void winterHoldsColdColorsThenFadesDirectlyToSpringGreen() {
		int red = FoliageColorModel.foliage(GREEN, 0.1, 0.75);
		assertEquals(red, FoliageColorModel.foliage(GREEN, 0.1, 0.89));
		assertEquals(red, FoliageColorModel.foliage(GREEN, 0.1, 0.96));
		int fading = FoliageColorModel.foliage(GREEN, 0.1, 0.98);
		assertTrue(fading > GREEN && fading < red);
		for (double variation : new double[]{0, 0.5, 1}) {
			assertEquals(GREEN, FoliageColorModel.foliage(GREEN, 0.1, 0.9999, variation));
			assertEquals(0xCC4B26, FoliageColorModel.foliage(GREEN, 0.1, 0.75, variation));
			assertEquals(GREEN, FoliageColorModel.foliage(GREEN, 0.46, 0.75, variation));
			assertEquals(GREEN, FoliageColorModel.foliage(GREEN, 0.75, 0.75, variation));
			assertEquals(GREEN, FoliageColorModel.foliage(GREEN, 1.2, 0.875, variation));
		}
	}

	@Test
	void staticWinterAndGreenSpringShareSnapshotsWithinEachPeriod() {
		assertEquals(FoliageColorModel.tintYear(0.75), FoliageColorModel.tintYear(0.89));
		assertEquals(FoliageColorModel.tintYear(0), FoliageColorModel.tintYear(0.22));
		assertEquals(FoliageColorModel.tintYear(0.89), FoliageColorModel.tintYear(0.96));
		assertNotEquals(FoliageColorModel.tintYear(0.96), FoliageColorModel.tintYear(0.98));
		assertNotEquals(FoliageColorModel.tintYear(0.25), FoliageColorModel.tintYear(0.35));
	}

	@Test
	void crownVariationInterpolatesAcrossPositiveAndNegativeLatticeEdges() {
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 8; z++) {
				double v = FoliageColorModel.crownVariation(x, z);
				assertTrue(v >= 0 && v <= 1);
				assertTrue(Math.abs(v - FoliageColorModel.crownVariation(x + 1, z)) <= 0.25);
				assertTrue(Math.abs(v - FoliageColorModel.crownVariation(x, z + 1)) <= 0.25);
			}
		}
		double nw = FoliageColorModel.crownVariation(-4, 0);
		double ne = FoliageColorModel.crownVariation(0, 0);
		double sw = FoliageColorModel.crownVariation(-4, 4);
		double se = FoliageColorModel.crownVariation(0, 4);
		assertNotEquals(nw, se);
		assertEquals((nw + ne + sw + se) / 4, FoliageColorModel.crownVariation(-2, 2), 1e-12);
	}

	@Test
	void summerStaysGreenThenCoolsThroughGoldOrangeAndRed() {
		assertEquals(GREEN, FoliageColorModel.foliage(GREEN, -0.5, 0.375, 1));
		assertTrue(FoliageColorModel.autumnProgress(0.8, 0.50) > 0.27);
		assertNotEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 1.3, 0.25, 0));
		double earlyOffset = 0.2 + 0.26 * (1.2 - 0.7) / 1.4;
		double midOffset = 0.2 + 0.26 * (1.2 - 0.4) / 1.4;
		assertEquals(0xF8DC4E, FoliageColorModel.foliage(GREEN, 0.7, 0.5 + (1.0 / 3 - earlyOffset) / 2.4));
		assertEquals(0xF28C28, FoliageColorModel.foliage(GREEN, 0.4, 0.5 + (2.0 / 3 - midOffset) / 2.4));
		assertEquals(0xCC4B26, FoliageColorModel.foliage(GREEN, 0.1, 0.75));
		assertEquals(GREEN, FoliageColorModel.foliage(GREEN, 0.1, 1.0));
	}

	@Test
	void savannaStaysGreenThroughAutumnAndIntoWinter() {
		TerraFluxConfig config = new TerraFluxConfig();
		for (int step = 55; step <= 80; step++) {
			double year = step / 100.0;
			double savanna = TemperatureModel.evaluate(2.0, year, 63, 63, false, 0, config).total();
			assertEquals(0, FoliageColorModel.autumnProgress(1.1, year));
			for (double variation : new double[]{0, 0.5, 1}) {
				assertEquals(GREEN, FoliageColorModel.foliage(GREEN, savanna, year, variation));
			}
		}
	}

	@Test
	void hotPlateausNeverReverseColorAsWinterBegins() {
		TerraFluxConfig config = new TerraFluxConfig();
		for (int y : new int[]{95, 100}) {
			double previous = 0;
			for (int step = 500; step <= 750; step++) {
				double year = step / 1000.0;
				double temp = TemperatureModel.evaluate(2.0, year, y, 63, false, 0, config).total();
				double progress = FoliageColorModel.autumnProgress(temp, year);
				assertTrue(progress >= previous, "y=" + y + ", year=" + year);
				assertEquals(GREEN, FoliageColorModel.foliage(GREEN, temp, year, 1));
				previous = progress;
			}
		}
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
		// Red alone peaks at gold. Orange is distinguished by its stronger red-green contrast.
		int high = FoliageColorModel.foliage(GREEN, peak, year);
		int low = FoliageColorModel.foliage(GREEN, valley, year);
		assertTrue((high >> 16) - (high >> 8 & 255) > (low >> 16) - (low >> 8 & 255));
	}

	@Test
	void dryGrassGraduallyYellowsAcrossTheSummerBoundary() {
		assertEquals(GREEN, FoliageColorModel.dryGrass(GREEN, 1.7, 0.22, 0));
		int spring = FoliageColorModel.dryGrass(GREEN, 1.7, 0.24, 0);
		int summer = FoliageColorModel.dryGrass(GREEN, 1.7, 0.25, 0);
		assertTrue(GREEN < spring && spring < summer && summer < 0xD9BA62);
		assertEquals(summer, FoliageColorModel.dryGrass(GREEN, 1.7, 0.249999, 0));
		assertEquals(0xD9BA62, FoliageColorModel.dryGrass(GREEN, 1.7, 0.26, 0));
	}

	@Test
	void onlyHotDryGrassYellows() {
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
