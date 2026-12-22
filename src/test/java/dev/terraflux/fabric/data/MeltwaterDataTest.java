package dev.terraflux.fabric.data;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MeltwaterDataTest {
	@Test
	void sourcesRotateAndSurviveSaveUntilRemoved() {
		var data = new MeltwaterData();
		assertTrue(data.track(-1));
		assertTrue(data.track(0));
		assertFalse(data.track(-1));
		assertEquals(-1, data.next());
		assertEquals(0, data.next());
		assertEquals(-1, data.next());
		var restored = MeltwaterData.load(data.save(new CompoundTag(), null), null);
		assertTrue(restored.contains(-1));
		assertEquals(0, restored.next());
		restored.remove(-1);
		assertFalse(restored.contains(-1));
		assertTrue(restored.isDirty());
		assertEquals(1, restored.size());
	}

	@Test
	void capacityPreservesSourcesAndSamplingOrder() {
		var data = new MeltwaterData();
		for (int i = 0; i < 16384; i++) assertTrue(data.track(i));
		data.next();
		assertFalse(data.track(16384));
		assertTrue(data.contains(0));
		assertFalse(data.contains(16384));
		assertEquals(1, data.next());
		data.remove(1);
		assertTrue(data.track(16384));
		assertEquals(16384, data.size());
	}
}
