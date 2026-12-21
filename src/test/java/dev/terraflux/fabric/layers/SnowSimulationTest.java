package dev.terraflux.fabric.layers;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnowSimulationTest {
	@Test
	void snowCapAdvancesOnlyAfterEachGroupOfEight() {
		BlockPos ground = new BlockPos(-16, 97, 31);
		assertEquals(ground, new SnowColumns.Column(ground, 0).top());
		for (int layers = 1; layers <= SnowColumns.MAX_SNOW_LAYERS; layers++) {
			int expected = layers <= 8 ? 1 : layers <= 16 ? 2 : 3;
			assertEquals(ground.above(expected), new SnowColumns.Column(ground, layers).top());
		}
	}

	@Test
	void queueDeduplicatesByColumnBoundsBacklogAndResets() {
		AvalancheScheduler queue = new AvalancheScheduler();
		queue.enqueueAround(BlockPos.ZERO);
		queue.enqueueAround(BlockPos.ZERO.above(3));
		assertEquals(5, queue.size());
		queue.enqueueAround(BlockPos.ZERO.east());
		assertEquals(8, queue.size());
		for (int i = 1; i <= 2000; i++) queue.enqueueAround(new BlockPos(i * 3, 64, 0));
		assertEquals(8192, queue.size());
		queue.reset();
		assertEquals(0, queue.size());
	}
}
