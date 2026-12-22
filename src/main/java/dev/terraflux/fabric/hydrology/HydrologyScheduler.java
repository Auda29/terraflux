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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.function.Predicate;

/** Melt is pooled by column until the snow clears, then by outlet until a source can form. */
public final class HydrologyScheduler {
	// Enough for every column in the largest (96-block) sampling disc.
	private static final int LIMIT = 32768;
	private static final int MAX_STEPS = 16;
	private record Pool(int layers, long time) {}
	private final LinkedHashMap<BlockPos, Pool> pending = new LinkedHashMap<>();
	private final LinkedHashSet<BlockPos> overflow = new LinkedHashSet<>();

	public void reset() {
		overflow.clear();
		pending.clear();
	}

	public int size() {
		return pending.size();
	}

	int accumulate(BlockPos pos, int layers, long time) {
		Pool previous = pending.remove(pos);
		if (previous != null && time - previous.time() < TerraFluxConfig.TICKS_PER_DAY) {
			layers += previous.layers();
		}
		if (pending.size() >= LIMIT) pending.pollFirstEntry();
		pending.put(pos.immutable(), new Pool(layers, time));
		return layers;
	}

	public void tick(ServerLevel level, TerraFluxConfig config) {
		long now = level.getGameTime();
		for (int i = 0; i < 32 && !pending.isEmpty(); i++) {
			if (now - pending.firstEntry().getValue().time() < TerraFluxConfig.TICKS_PER_DAY) break;
			pending.pollFirstEntry();
		}

		int batches = Math.min(8, overflow.size());
		for (int i = 0; i < batches; i++) {
			BlockPos pos = overflow.removeFirst();
			Pool pool = pending.get(pos);
			if (pool == null || now - pool.time() >= TerraFluxConfig.TICKS_PER_DAY) continue;
			if (!LocalClimate.loaded(level, pos)) {
				overflow.add(pos);
				continue;
			}
			if (source(level.getBlockState(pos.below())) && enclosed(level, pos)) {
				fill(level, pos, pool.layers(), Math.max(1, config.snowToMeltwaterRatio));
			}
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
			if (state.is(ClimateBlocks.THIN_ICE) || state.is(ClimateBlocks.THICK_ICE)) continue;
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
		long now = level.getGameTime();
		int layers = accumulate(base, 1, now);
		if (!cleared) return;
		pending.remove(base);
		BlockPos outlet = outlet(level, base, layers);
		if (outlet == null) return;
		int total = accumulate(outlet, layers, now);
		int cost = Math.max(1, ratio);
		if (total < cost || SnowColumns.isSnow(level.getBlockState(outlet))) return;
		fill(level, outlet, total, cost);
	}

	private void fill(ServerLevel level, BlockPos outlet, int total, int cost) {
		int remaining = HydrologyRule.deposit(total, cost, height -> {
			BlockPos target = outlet.above(height);
			return (height == 0 || enclosed(level, target)) && place(level, target);
		});
		if (remaining == total) return;
		pending.remove(outlet);
		if (remaining == 0) return;
		BlockPos next = outlet.above((total - remaining) / cost);
		if (accumulate(next, remaining, level.getGameTime()) >= cost) {
			if (overflow.size() >= LIMIT) overflow.removeFirst();
			overflow.add(next);
		}
	}

	private static boolean enclosed(ServerLevel level, BlockPos pos) {
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos side = pos.relative(direction);
			BlockState state = level.getBlockState(side);
			if (!source(state) && !state.isFaceSturdy(level, side, direction.getOpposite())) return false;
		}
		return true;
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
	private static BlockPos outlet(ServerLevel level, BlockPos pos, int layers) {
		MeltwaterData data = MeltwaterData.get(level);
		for (int step = 0; step < MAX_STEPS; step++) {
			if (level.isOutsideBuildHeight(pos) || !LocalClimate.loaded(level, pos)) return null;
			if (permeable(level, pos.below(), level.getBlockState(pos.below()))) {
				pos = pos.below();
				continue;
			}
			int walls = 0;
			BlockPos river = null;
			BlockPos downhill = null;
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos side = pos.relative(direction);
				BlockState state = level.getBlockState(side);
				if (source(state)) {
					if (data.contains(side.asLong())) walls++;
					else if (river(level, side, data)) river = side;
					continue;
				}
				if (!permeable(level, side, state)) {
					if (state.isFaceSturdy(level, side, direction.getOpposite())) walls++;
					continue;
				}
				BlockState below = level.getBlockState(side.below());
				if (source(below) && river(level, side.below(), data)) river = side.below();
				if (permeable(level, side.below(), below)) downhill = side.below();
			}
			if (river != null || downhill == null) {
				if (!HydrologyRule.collects(walls, river != null, layers)) return null;
				if (river != null) return bank(level, river, pos);
				return soil(level.getBlockState(pos.below())) ? pos : null;
			}
			pos = downhill;
		}
		return null;
	}

	private static boolean river(ServerLevel level, BlockPos start, MeltwaterData data) {
		return connectedWater(start, pos -> !data.contains(pos.asLong()) && source(level.getBlockState(pos)));
	}

	// At most three horizontal steps from a loaded outlet. Ignore depth in irrigation shafts.
	static boolean connectedWater(BlockPos start, Predicate<BlockPos> naturalSource) {
		if (!naturalSource.test(start)) return false;
		var connected = new ArrayList<BlockPos>(4);
		connected.add(start);
		for (int i = 0; i < connected.size(); i++) {
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos next = connected.get(i).relative(direction);
				if (connected.contains(next) || !naturalSource.test(next)) continue;
				connected.add(next);
				if (connected.size() == 4) return true;
			}
		}
		return false;
	}

	private static BlockPos bank(ServerLevel level, BlockPos water, BlockPos origin) {
		if (!LocalClimate.loaded(level, water)) return null;
		BlockPos bank = null;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos side = water.relative(direction);
			if (!LocalClimate.loaded(level, side)) continue;
			BlockPos pos = soil(level.getBlockState(side)) ? side.above() : side;
			BlockState state = level.getBlockState(pos);
			if (!soil(level.getBlockState(pos.below())) || !permeable(level, pos, state)) continue;
			if (state.getBlock() instanceof CropBlock) return pos;
			if (bank == null || pos.equals(origin)) bank = pos;
		}
		return bank;
	}

	private static boolean soil(BlockState state) {
		return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
				|| state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.FARMLAND);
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
