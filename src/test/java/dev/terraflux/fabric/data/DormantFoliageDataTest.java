package dev.terraflux.fabric.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DormantFoliageDataTest {
	@Test
	void roundTripIndexesByLeafChunkAndKeepsCrossBorderAnchors() {
		var oak = ResourceLocation.withDefaultNamespace("oak_leaves");
		var birch = ResourceLocation.withDefaultNamespace("birch_leaves");
		var anchor = new BlockPos(0, 70, 5);
		var west = new BlockPos(-1, 70, 5);
		var a = new DormantFoliageData.Leaf(west.asLong(), oak, anchor.asLong());
		var b = new DormantFoliageData.Leaf(west.above().asLong(), oak, anchor.asLong());
		var c = new DormantFoliageData.Leaf(anchor.above().asLong(), birch, anchor.asLong());
		var data = new DormantFoliageData();
		data.store(a);
		data.store(b);
		data.store(c);
		data.store(a);
		assertTrue(data.isDirty());

		var restored = DormantFoliageData.load(data.save(new CompoundTag(), null), null);
		assertFalse(restored.isDirty());
		long key = ChunkPos.asLong(west);
		assertEquals(2, restored.count(key));
		assertEquals(c, restored.next(ChunkPos.asLong(anchor)));
		assertEquals(a, restored.next(key));
		assertEquals(b, restored.next(key));
		assertEquals(a, restored.next(key));
		restored.remove(key, a.pos());
		restored.remove(key, b.pos());
		assertTrue(restored.isDirty());
		assertEquals(0, restored.count(key));
		assertEquals(1, restored.count(ChunkPos.asLong(anchor)));
	}

	@Test
	void sheddingStopsAtCapacityUntilAStoredLeafRegrows() {
		var data = new DormantFoliageData();
		var oak = ResourceLocation.withDefaultNamespace("oak_leaves");
		for (int i = 0; i < 262144; i++) assertTrue(data.store(new DormantFoliageData.Leaf(i, oak, 0)));
		assertTrue(data.full());
		assertEquals(0, data.next(0).pos());
		var next = new DormantFoliageData.Leaf(262144, oak, 0);
		data.setDirty(false);
		assertFalse(data.store(next));
		assertFalse(data.isDirty());
		assertEquals(1, data.next(0).pos());
		data.remove(0, 0);
		assertFalse(data.full());
		assertTrue(data.store(next));
		assertTrue(data.full());
	}
}
