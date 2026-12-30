package dev.terraflux.fabric.hydrology;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.hydrology.HydrologyRule;
import dev.terraflux.core.season.Season;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.data.MeltwaterData;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.layers.SnowColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/** Melt is pooled by column until the snow clears, then by outlet until a source can form. */
public final class HydrologyScheduler {
	// Enough for every column in the largest (96-block) sampling disc.
	private static final int LIMIT = 32768;
	private static final int MAX_STEPS = 16;
	// Only runoff can move to another outlet while this column still holds snow.
	private record Pool(int runoff, int held, long time) {
		int total() { return runoff + held; }
	}
	private record Retry(long due, int attempts) {}
	private final LinkedHashMap<BlockPos, Pool> pending = new LinkedHashMap<>();
	private final LinkedHashMap<BlockPos, Retry> overflow = new LinkedHashMap<>();

	public void reset() {
		overflow.clear();
		pending.clear();
	}

	public int size() {
		return pending.size();
	}

	int accumulate(BlockPos pos, int layers, long time) {
		return accumulate(pos, layers, 0, time, false);
	}

	private int accumulate(BlockPos pos, int runoff, int held, long time, boolean covered) {
		Pool previous = pending.remove(pos);
		if (previous != null && (covered || time - previous.time() < TerraFluxConfig.TICKS_PER_DAY)) {
			runoff += previous.runoff();
			held += previous.held();
		}
		if (pending.size() >= LIMIT) overflow.remove(pending.pollFirstEntry().getKey());
		Pool pool = new Pool(runoff, held, time);
		pending.put(pos.immutable(), pool);
		return pool.total();
	}

	private void retry(BlockPos pos, long now, int attempts) {
		if (attempts < 64) overflow.putLast(pos.immutable(), new Retry(now + 8, attempts + 1));
	}

	public void tick(ServerLevel level, TerraFluxConfig config) {
		long now = level.getGameTime();
		for (int i = 0; i < 32 && !pending.isEmpty(); i++) {
			if (now - pending.firstEntry().getValue().time() < TerraFluxConfig.TICKS_PER_DAY) break;
			var entry = pending.pollFirstEntry();
			BlockPos pos = entry.getKey();
			// A shaded column can take several days to clear. Never load a chunk to expire it.
			if (!LocalClimate.loaded(level, pos) || SnowColumns.seasonal(level, pos)) {
				Pool pool = entry.getValue();
				pending.put(pos, new Pool(pool.runoff(), pool.held(), now));
			} else {
				overflow.remove(pos);
			}
		}

		for (int i = 0; i < 8 && !overflow.isEmpty(); i++) {
			if (overflow.firstEntry().getValue().due() > now) break;
			var entry = overflow.pollFirstEntry();
			BlockPos pos = entry.getKey();
			Pool pool = pending.get(pos);
			if (pool == null) continue;
			List<BlockPos> basin = basin(level, pos);
			if (basin.isEmpty() || !open(level.getBlockState(basin.getFirst()))) {
				retry(pos, now, entry.getValue().attempts());
				continue;
			}
			boolean covered = SnowColumns.seasonal(level, pos);
			pending.remove(pos);
			if (covered && pool.held() > 0) pending.put(pos, new Pool(0, pool.held(), now));
			deposit(level, basin, covered ? pool.runoff() : pool.total(), config.snowToMeltwaterRatio);
		}

		MeltwaterData data = MeltwaterData.get(level);
		// One full rotation per 256 ticks, at most 64 positions per tick, including unloaded ones.
		int slot = (int) (now & 255);
		int count = data.size() / 256 + (slot < data.size() % 256 ? 1 : 0);
		if (count == 0) return;
		var season = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config);
		for (int i = 0; i < count && data.size() > 0; i++) {
			BlockPos pos = BlockPos.of(data.next());
			if (!LocalClimate.loaded(level, pos)) continue;
			BlockState state = level.getBlockState(pos);
			if (state.is(Blocks.FROSTED_ICE) || ClimateBlocks.isSeasonalIce(state)) continue;
			if (!source(state)) {
				data.remove(pos.asLong());
				continue;
			}
			if (season.season() != Season.SUMMER || level.isRaining() || !level.isEmptyBlock(pos.above())) continue;
			double temp = LocalClimate.ambient(level, pos, season.yearProgress(), config);
			int neighbors = 0;
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				if (source(level.getBlockState(pos.relative(direction)))) neighbors++;
			}
			boolean deep = level.getBlockState(pos.below()).is(Blocks.WATER);
			if (level.random.nextDouble() < HydrologyRule.evaporationChance(neighbors, deep, temp)) {
				// removeBlock would restore the existing fluid.
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
		}
	}

	public void meltLayer(ServerLevel level, BlockPos base, boolean cleared, int ratio) {
		int layers = accumulate(base, 0, 1, level.getGameTime(), true);
		if (!cleared) return;
		pending.remove(base);
		overflow.remove(base);
		deposit(level, outlets(level, base), layers, ratio);
	}

	private void deposit(ServerLevel level, List<BlockPos> outlets, int layers, int ratio) {
		if (outlets.isEmpty() || layers == 0) return;
		long now = level.getGameTime();
		BlockPos outlet = poolOutlet(outlets, pos -> open(level.getBlockState(pos)));
		boolean covered = SnowColumns.seasonal(level, outlet);
		int total = accumulate(outlet, layers, 0, now, covered);
		int cost = Math.max(1, ratio);
		if (total < cost) return;
		if (covered) retry(outlet, now, 0);
		else fill(level, outlets, total, cost);
	}

	/** Pool sub-source amounts from separate columns without spending snow that has yet to clear. */
	BlockPos poolOutlet(List<BlockPos> outlets, Predicate<BlockPos> open) {
		if (outlets.size() > 1) {
			int firstOpen = -1;
			for (int i = 0; i < outlets.size(); i++) {
				BlockPos pos = outlets.get(i);
				if (!open.test(pos)) continue;
				if (pending.containsKey(pos)) {
					firstOpen = i;
					break;
				}
				if (firstOpen < 0) firstOpen = i;
			}
			if (firstOpen > 0) Collections.swap(outlets, 0, firstOpen);
		}
		return outlets.getFirst();
	}

	private void fill(ServerLevel level, List<BlockPos> outlets, int total, int cost) {
		BlockPos outlet = outlets.getFirst();
		// Basin order puts open cells first. Revalidate the next tier on a later tick.
		int remaining = HydrologyRule.deposit(total, cost,
				index -> index < outlets.size() && place(level, outlets.get(index)));
		if (remaining == total) return;
		int placed = (total - remaining) / cost;
		for (int i = 0; i < placed; i++) {
			BlockPos filled = outlets.get(i);
			Pool pool = pending.remove(filled);
			overflow.remove(filled);
			if (i > 0 && pool != null) remaining += pool.total();
		}
		if (remaining == 0) return;
		BlockPos next = placed < outlets.size() ? outlets.get(placed) : outlet.above();
		long now = level.getGameTime();
		if (accumulate(next, remaining, 0, now, SnowColumns.seasonal(level, next)) >= cost) retry(next, now, 0);
	}

	enum Cell { FLOOR, WALL, LEAK }

	private static List<BlockPos> basin(ServerLevel level, BlockPos origin) {
		var cells = basinTier(level, origin);
		return cells == null ? List.of() : cells;
	}

	/** Returns null for an invalid tier and an empty list for a full, enclosed tier. */
	private static List<BlockPos> basinTier(ServerLevel level, BlockPos origin) {
		if (level.isOutsideBuildHeight(origin)) return null;
		MeltwaterData data = MeltwaterData.get(level);
		var cells = basin(origin, (pos, face) -> {
			if (!LocalClimate.loaded(level, pos)) return Cell.LEAK;
			BlockState state = level.getBlockState(pos);
			if (source(state)) return data.contains(pos.asLong()) ? Cell.FLOOR : Cell.WALL;
			if (!permeable(level, pos, state)) return state.isFaceSturdy(level, pos, face) ? Cell.WALL : Cell.LEAK;
			BlockPos below = pos.below();
			BlockState floor = level.getBlockState(below);
			if (permeable(level, below, floor) || !(soil(floor) || source(floor))) return Cell.LEAK;
			return Cell.FLOOR;
		});
		if (cells.isEmpty()) return null;
		// Traverse tracked sources, but never charge snow for filling them twice.
		cells.removeIf(pos -> source(level.getBlockState(pos)));
		if (cells.isEmpty()) return List.of();
		cells.sort(Comparator.comparing(pos -> SnowColumns.isSnow(level.getBlockState(pos))));
		return cells;
	}

	/** Check every open cell and every inward-facing boundary before committing any water. */
	static List<BlockPos> basin(BlockPos origin, BiFunction<BlockPos, Direction, Cell> inspect) {
		if (inspect.apply(origin, Direction.UP) != Cell.FLOOR) return List.of();
		var cells = new ArrayList<BlockPos>(32);
		cells.add(origin);
		for (int i = 0; i < cells.size(); i++) {
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos next = cells.get(i).relative(direction);
				if (cells.contains(next)) continue;
				Cell cell = inspect.apply(next, direction.getOpposite());
				if (cell == Cell.LEAK) return List.of();
				if (cell == Cell.WALL) continue;
				if (cells.size() == 32) return List.of();
				cells.add(next);
			}
		}
		return cells;
	}

	private static boolean place(ServerLevel level, BlockPos pos) {
		BlockState target = level.getBlockState(pos);
		if (!open(target) || level.isOutsideBuildHeight(pos)) return false;
		MeltwaterData data = MeltwaterData.get(level);
		if (!data.track(pos.asLong())) return false;
		if (target.getBlock() instanceof CropBlock) level.destroyBlock(pos, true);
		if (level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState())) return true;
		data.remove(pos.asLong());
		return false;
	}

	/** Strict descent bounds the work and prevents cycles. Snow is permeable to runoff. */
	private static List<BlockPos> outlets(ServerLevel level, BlockPos pos) {
		MeltwaterData data = MeltwaterData.get(level);
		for (int step = 0; step < MAX_STEPS; step++) {
			if (level.isOutsideBuildHeight(pos) || !LocalClimate.loaded(level, pos)) return List.of();
			BlockState floor = level.getBlockState(pos.below());
			if (downhill(level, pos.below(), floor, data)) {
				pos = pos.below();
				continue;
			}
			if (source(floor) && river(level, pos.below(), data)) return bank(level, pos.below(), pos);
			BlockPos river = null;
			BlockPos downhill = null;
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos side = pos.relative(direction);
				BlockState state = level.getBlockState(side);
				if (source(state)) {
					if (river(level, side, data)) river = side;
					continue;
				}
				if (!permeable(level, side, state)) continue;
				BlockState below = level.getBlockState(side.below());
				if (source(below) && river(level, side.below(), data)) river = side.below();
				if (downhill(level, side.below(), below, data)) downhill = side.below();
			}
			if (river != null) return bank(level, river, pos);
			if (downhill == null) {
				// Check higher tiers directly so we don't descend into the same full basin again.
				while (step < MAX_STEPS && !level.isOutsideBuildHeight(pos)) {
					var cells = basinTier(level, pos);
					if (cells == null) return List.of();
					if (!cells.isEmpty()) return cells;
					pos = pos.above();
					step++;
				}
				return List.of();
			}
			pos = downhill;
		}
		return List.of();
	}

	private static boolean downhill(ServerLevel level, BlockPos pos, BlockState state, MeltwaterData data) {
		return permeable(level, pos, state) || source(state) && data.contains(pos.asLong());
	}

	private static boolean river(ServerLevel level, BlockPos start, MeltwaterData data) {
		return connectedWater(start, pos -> LocalClimate.loaded(level, pos)
				&& !data.contains(pos.asLong()) && source(level.getBlockState(pos)));
	}

	// Count only connected surface sources. Width and length include both endpoints.
	static boolean connectedWater(BlockPos start, Predicate<BlockPos> naturalSource) {
		if (!naturalSource.test(start)) return false;
		int minX = start.getX(), maxX = minX;
		int minZ = start.getZ(), maxZ = minZ;
		var connected = new ArrayList<BlockPos>(8);
		connected.add(start);
		for (int i = 0; i < connected.size(); i++) {
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos next = connected.get(i).relative(direction);
				if (connected.contains(next) || !naturalSource.test(next)) continue;
				connected.add(next);
				minX = Math.min(minX, next.getX());
				maxX = Math.max(maxX, next.getX());
				minZ = Math.min(minZ, next.getZ());
				maxZ = Math.max(maxZ, next.getZ());
				if (HydrologyRule.river(connected.size(), maxX - minX + 1, maxZ - minZ + 1)) return true;
			}
		}
		return false;
	}

	private static List<BlockPos> bank(ServerLevel level, BlockPos water, BlockPos origin) {
		if (!LocalClimate.loaded(level, water)) return List.of();
		BlockPos bank = null;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos side = water.relative(direction);
			if (!LocalClimate.loaded(level, side)) continue;
			BlockPos pos = soil(level.getBlockState(side)) ? side.above() : side;
			BlockState state = level.getBlockState(pos);
			if (!soil(level.getBlockState(pos.below())) || !permeable(level, pos, state)) continue;
			if (state.getBlock() instanceof CropBlock) return List.of(pos);
			if (bank == null || pos.equals(origin)) bank = pos;
		}
		return bank == null ? List.of() : List.of(bank);
	}

	private static boolean soil(BlockState state) {
		return naturalSoil(state) || state.is(Blocks.FARMLAND);
	}

	static boolean naturalSoil(BlockState state) {
		return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
				|| state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY);
	}

	private static boolean source(BlockState state) {
		return state.is(Blocks.WATER) && state.getFluidState().isSource();
	}

	private static boolean permeable(ServerLevel level, BlockPos pos, BlockState state) {
		return open(state) || SnowColumns.isSnow(state) && SnowColumns.seasonal(level, pos);
	}

	private static boolean open(BlockState state) {
		return state.isAir() || state.is(BlockTags.FIRE) || state.getBlock() instanceof CropBlock
				|| state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
				|| state.is(Blocks.WATER) && !state.getFluidState().isSource();
	}
}
