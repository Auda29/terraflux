package dev.terraflux.fabric.hydrology;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HydrologySchedulerTest {
	@Test
	void coalescesAgeAndFlowByVoxelAndBoundsBacklog() {
		var queue = new HydrologyScheduler();
		queue.enqueue(BlockPos.ZERO);
		queue.age(BlockPos.ZERO);
		queue.enqueue(BlockPos.ZERO.above());
		assertEquals(2, queue.size());
		var cursor = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 9000; x++) queue.enqueue(cursor.set(x, 0, 0));
		assertEquals(8192, queue.size());
		queue.reset();
		assertEquals(0, queue.size());
	}
}
