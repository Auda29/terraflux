package dev.terraflux.fabric.hydrology;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HydrologySchedulerTest {
	@Test
	void fractionsAreLocalAndExpireAfterOneDay() {
		var queue = new HydrologyScheduler();
		assertEquals(3, queue.accumulate(BlockPos.ZERO, 3, 0));
		assertEquals(1, queue.accumulate(BlockPos.ZERO.east(), 1, 1));
		assertEquals(4, queue.accumulate(BlockPos.ZERO, 1, 2));
		assertEquals(1, queue.accumulate(BlockPos.ZERO, 1, 24002));
		assertEquals(2, queue.size());
	}

	@Test
	void boundsBacklogAndResetsBetweenServers() {
		var queue = new HydrologyScheduler();
		var cursor = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 34000; x++) queue.accumulate(cursor.set(x, 0, 0), 1, 0);
		assertEquals(32768, queue.size());
		queue.reset();
		assertEquals(0, queue.size());
	}

	@Test
	void aRiverRequiresFourConnectedSurfaceSources() {
		BlockPos start = BlockPos.ZERO;
		var sources = new HashSet<>(List.of(start, start.east(), start.below(), start.east(3)));
		assertFalse(HydrologyScheduler.connectedWater(start, sources::contains));
		sources.add(start.east(2));
		assertTrue(HydrologyScheduler.connectedWater(start, sources::contains));
	}
}
