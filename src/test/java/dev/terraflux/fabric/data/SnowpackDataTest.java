package dev.terraflux.fabric.data;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SnowpackDataTest {
	@Test
	void playerBlocksAndReplacementsAreNeverOwned() {
		var data = new SnowpackData();
		data.track(12);
		var loaded = SnowpackData.load(data.save(new CompoundTag(), null), null);
		assertFalse(loaded.contains(11));
		assertTrue(loaded.contains(12));
		loaded.remove(12);
		assertFalse(loaded.contains(12));
		assertTrue(loaded.isDirty());
	}

	@Test
	void capacityPreservesOldestSnowAndAllowsReuseAfterMelt() {
		var data = new SnowpackData();
		for (int i = 0; i < SnowpackData.CAP; i++) assertTrue(data.track(i));
		assertTrue(data.full());
		assertFalse(data.track(SnowpackData.CAP));
		assertTrue(data.contains(0));
		assertFalse(data.contains(SnowpackData.CAP));
		data.remove(1);
		assertEquals(1, data.remaining());
		assertTrue(data.track(SnowpackData.CAP));
	}
}
