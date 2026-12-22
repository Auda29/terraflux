package dev.terraflux.fabric.hydrology;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static dev.terraflux.fabric.hydrology.HydrologyScheduler.Cell.*;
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
	void enclosedBasinsFillFromTheOriginWithABoundedSearch() {
		var origin = BlockPos.ZERO;
		for (int[] size : new int[][]{{1, 1}, {2, 2}, {3, 4}, {8, 4}}) {
			var cells = HydrologyScheduler.basin(origin, (pos, face) ->
					pos.getX() >= 0 && pos.getZ() >= 0 && pos.getX() < size[0] && pos.getZ() < size[1] ? FLOOR : WALL);
			assertEquals(size[0] * size[1], cells.size());
			assertEquals(origin, cells.getFirst());
		}
	}

	@Test
	void smallMeltsShareAnOpenOutletWithoutSpendingSnowFromUnclearedColumns() {
		var queue = new HydrologyScheduler();
		var origin = BlockPos.ZERO;
		var cells = HydrologyScheduler.basin(origin, (pos, face) ->
				pos.getZ() == 0 && pos.getX() >= 0 && pos.getX() < 3 ? FLOOR : WALL);
		queue.accumulate(origin.east(), 3, 0);
		queue.accumulate(origin.east(2), 2, 1);
		var outlet = queue.poolOutlet(cells, pos -> !pos.equals(origin.east()));
		assertEquals(origin.east(2), outlet);
		assertEquals(outlet, cells.getFirst());
		assertEquals(4, queue.accumulate(outlet, 2, 2));
	}

	@Test
	void plainsOversizedBasinsAndRemoteDrainsRejectTheWholeDeposit() {
		var origin = BlockPos.ZERO;
		assertTrue(HydrologyScheduler.basin(origin, (pos, face) -> FLOOR).isEmpty());
		assertTrue(HydrologyScheduler.basin(origin, (pos, face) ->
				pos.getZ() == 0 && pos.getX() >= 0 && pos.getX() < 33 ? FLOOR : WALL).isEmpty());
		assertTrue(HydrologyScheduler.basin(origin, (pos, face) -> {
			if (pos.equals(origin.east(3))) return LEAK;
			return pos.getZ() == 0 && pos.getX() >= 0 ? FLOOR : WALL;
		}).isEmpty());
	}

	@Test
	void irrigationPoolsAndDeepShaftsDoNotFloodButLakesDo() {
		var start = BlockPos.ZERO;
		var pool = new HashSet<>(List.of(start, start.east(), start.south(), start.east().south(), start.below()));
		assertFalse(HydrologyScheduler.connectedWater(start, pool::contains));
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 3; z++) pool.add(start.offset(x, 0, z));
		}
		pool.remove(start.offset(1, 0, 1));
		assertTrue(HydrologyScheduler.connectedWater(start, pool::contains));
	}

	@Test
	void aRiverCanSpanFourConnectedSurfaceSources() {
		BlockPos start = BlockPos.ZERO;
		var sources = new HashSet<>(List.of(start, start.east(), start.below(), start.east(3)));
		assertFalse(HydrologyScheduler.connectedWater(start, sources::contains));
		sources.add(start.east(2));
		assertTrue(HydrologyScheduler.connectedWater(start, sources::contains));
	}
}
