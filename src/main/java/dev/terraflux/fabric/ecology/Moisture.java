package dev.terraflux.fabric.ecology;

import dev.terraflux.fabric.block.ClimateBlocks;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;

public final class Moisture {
	private static final int CACHE_LIMIT = 2048;
	private static final int SCANS_PER_TICK = 128;
	private static final Long2BooleanOpenHashMap protectedColumns = new Long2BooleanOpenHashMap();
	private static long cacheTick = Long.MIN_VALUE;
	private static int cacheRadius;
	private static int scans;

	private Moisture() {}

	public static void reset() {
		protectedColumns.clear();
		cacheTick = Long.MIN_VALUE;
		scans = 0;
	}

	/** Server thread only. Wildfires run exclusively in the Overworld. */
	static boolean protectedColumn(ServerLevel level, BlockPos pos, int radius) {
		if (radius <= 0) return false;
		long tick = level.getGameTime();
		if (cacheTick != tick || cacheRadius != radius) {
			protectedColumns.clear();
			if (cacheTick != tick) scans = 0;
			cacheTick = tick;
			cacheRadius = radius;
		}
		long key = pos.asLong();
		if (protectedColumns.containsKey(key)) return protectedColumns.get(key);
		if (scans >= SCANS_PER_TICK) return true;
		boolean result = scanColumn(level, pos, radius);
		if (protectedColumns.size() < CACHE_LIMIT) protectedColumns.put(key, result);
		return result;
	}

	/** Check the root zone even when a flame jumps between high branches. */
	private static boolean scanColumn(BlockGetter view, BlockPos pos, int radius) {
		scans++;
		if (nearby(view, pos, radius)) return true;
		BlockPos.MutableBlockPos cursor = pos.mutable();
		for (int depth = 1; depth <= 40; depth++) {
			cursor.setWithOffset(pos, 0, -depth, 0);
			var state = view.getBlockState(cursor);
			if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) continue;
			if (!state.getFluidState().isEmpty() || state.isFaceSturdy(view, cursor, Direction.UP)) {
				if (scans >= SCANS_PER_TICK) return true;
				scans++;
				return nearby(view, cursor, radius);
			}
		}
		return false;
	}

	/** Shared by server and mesh workers. Never retain the view or its mutable cursor. */
	public static boolean nearby(BlockGetter view, BlockPos ground, int radius) {
		return waterDistanceSquared(view, ground, Math.clamp(radius, 0, 8), true) != Integer.MAX_VALUE;
	}

	/** Full moisture at the bank, fading to zero at the outer edge of the root zone. */
	public static double strength(BlockGetter view, BlockPos ground, int radius) {
		int r = Math.clamp(radius, 0, 8);
		int nearest = waterDistanceSquared(view, ground, r, false);
		if (nearest <= 1) return 1;
		if (nearest >= r * r) return 0;
		double t = (r - Math.sqrt(nearest)) / (r - 1);
		return t * t * (3 - 2 * t);
	}

	private static int waterDistanceSquared(BlockGetter view, BlockPos ground, int r, boolean firstMatch) {
		if (r <= 0) return Integer.MAX_VALUE;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		int nearest = Integer.MAX_VALUE;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int horizontal = dx * dx + dz * dz;
				if (horizontal > r * r || horizontal >= nearest) continue;
				for (int dy = -1; dy <= 1; dy++) {
					int squared = horizontal + dy * dy;
					if (squared >= nearest) continue;
					var state = view.getBlockState(cursor.setWithOffset(ground, dx, dy, dz));
					if (state.getFluidState().is(FluidTags.WATER) || state.is(ClimateBlocks.MELTWATER)) {
						if (firstMatch || squared <= 1) return squared;
						nearest = squared;
					}
				}
			}
		}
		return nearest;
	}
}
