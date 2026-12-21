package dev.terraflux.fabric.data;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChunkClimateDataTest {
	@Test
	void catchUpAndFractionalWaterSurviveSaveAndRunOnce() {
		var data = new ChunkClimateData();
		assertFalse(data.visit(7, 0, 24000));
		assertFalse(data.convertLayer(2));
		var restored = ChunkClimateData.load(data.save(new CompoundTag(), null), null);
		assertTrue(restored.convertLayer(2));
		assertTrue(restored.visit(7, 24000, 24000));
		assertFalse(restored.visit(7, 24001, 24000));
		for (int key = 0; key < 17000; key++) restored.visit(key, 24000, 24000);
		assertEquals(32768, restored.save(new CompoundTag(), null).getLongArray("lastSimulatedDayTime").length);
	}
}
