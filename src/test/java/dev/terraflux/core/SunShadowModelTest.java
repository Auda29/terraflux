package dev.terraflux.core;

import dev.terraflux.core.thermal.SunShadowModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SunShadowModelTest {
	@Test
	void unitVectorTracksDayWithSouthwardTilt() {
		var noon = SunShadowModel.direction(6000);
		assertEquals(noon, SunShadowModel.direction(-18000));
		assertEquals(0.38, noon.sz());
		assertTrue(noon.daytime());
		assertFalse(SunShadowModel.direction(18000).daytime());
		assertTrue(SunShadowModel.direction(3000).sx() > 0);
		assertTrue(SunShadowModel.direction(9000).sx() < 0);
		for (long t = 0; t < 24000; t += 250) {
			var sun = SunShadowModel.direction(t);
			assertEquals(1, sun.sx() * sun.sx() + sun.sy() * sun.sy() + sun.sz() * sun.sz(), 1e-10);
		}
	}

	@Test
	void angledPillarCastsShadowOnlyWithinRange() {
		var noon = SunShadowModel.direction(6000);
		assertFalse(SunShadowModel.visible(noon, (x, y, z) -> z == 2 && y <= 6));
		assertTrue(SunShadowModel.visible(noon, (x, y, z) -> z == -2 || y > 18));
		assertFalse(SunShadowModel.visible(SunShadowModel.direction(18000), (x, y, z) -> false));
		assertTrue(SunShadowModel.meltChance(0.2, true, true) > 20 * SunShadowModel.meltChance(0.2, true, false));
		assertEquals(0, SunShadowModel.meltChance(0.1, false, true));
		assertTrue(SunShadowModel.meltChance(0.1, true, true) > 0);
	}

	@Test
	void summerClearsWarmSnowEvenInShade() {
		assertEquals(1, SunShadowModel.meltChance(0.15, false, true));
		assertEquals(0.65, SunShadowModel.meltChance(0.15, false, false));
		assertEquals(0, SunShadowModel.meltChance(0.14, false, false));
	}
}
