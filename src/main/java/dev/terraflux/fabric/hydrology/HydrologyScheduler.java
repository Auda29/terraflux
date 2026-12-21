package dev.terraflux.fabric.hydrology;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.hydrology.HydrologyRule;
import dev.terraflux.core.season.Season;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.block.MeltwaterBlock;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;

/** One level transfer per queue entry. The flag coalesces random-tick evaporation requests. */
public final class HydrologyScheduler {
	private static final int LIMIT = 8192;
	private static final int BUDGET = 64;
	private final LinkedHashMap<BlockPos, Boolean> pending = new LinkedHashMap<>();

	public void reset() {
		pending.clear();
	}

	public int size() {
		return pending.size();
	}

	public void enqueue(BlockPos pos) {
		if (pending.size() < LIMIT) pending.putIfAbsent(pos.immutable(), false);
	}

	public void age(BlockPos pos) {
		if (pending.size() < LIMIT) pending.put(pos.immutable(), true);
	}

	public void tick(ServerLevel level, TerraFluxConfig config) {
		if (pending.isEmpty()) return;
		var season = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config);
		int count = Math.min(BUDGET, pending.size());
		for (int i = 0; i < count; i++) {
			var entry = pending.pollFirstEntry();
			BlockPos pos = entry.getKey();
			if (!LocalClimate.loaded(level, pos)) continue;
			int amount = amount(level.getBlockState(pos));
			if (amount == 0) continue;
			if (entry.getValue() && season.season() == Season.SUMMER) {
				double temp = LocalClimate.ambient(level, pos, season.yearProgress(), config);
				if (level.random.nextDouble() < HydrologyRule.evaporationChance(amount, temp)) {
					write(level, pos, amount - 1);
					continue;
				}
			}
			flow(level, pos, amount);
		}
	}

	/** Release a unit immediately. Water can rest on a shrinking snow cap until its support disappears. */
	public void deposit(ServerLevel level, BlockPos pos) {
		for (int i = 0; i < 4 && !level.isOutsideBuildHeight(pos); i++, pos = pos.above()) {
			BlockState state = level.getBlockState(pos);
			if (state.is(Blocks.WATER)) {
				spill(level, pos, 1);
				return;
			}
			if (!open(state)) return;
			if (amount(state) < 8) {
				write(level, pos, amount(state) + 1);
				return;
			}
		}
	}

	private void flow(ServerLevel level, BlockPos pos, int source) {
		BlockPos below = pos.below();
		if (level.isOutsideBuildHeight(below)) return;
		BlockState belowState = level.getBlockState(below);
		if (belowState.is(Blocks.WATER)) {
			if (belowState.getFluidState().isSource()) spill(level, below, source);
			write(level, pos, 0);
			return;
		}
		if (move(level, pos, below, source, true)) return;

		BlockPos lowest = null;
		int minimum = source;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos side = pos.relative(direction);
			BlockState state = level.getBlockState(side);
			if (state.is(Blocks.WATER)) {
				write(level, pos, 0);
				return;
			}
			if (!open(state)) continue;
			BlockPos floor = side.below();
			BlockState lower = level.getBlockState(floor);
			// Surface runoff reaching the lip can cross a channel to a lower bank.
			// Equalize rather than resend a whole flood back across the same channel.
			if (lower.is(Blocks.WATER)) {
				BlockPos bank = findBank(level, floor, pos);
				if (bank != null && move(level, pos, bank, source, false)) return;
				continue;
			}
			if (open(lower) && move(level, pos, floor, source, true)) return;
			if (amount(state) < minimum) {
				lowest = side;
				minimum = amount(state);
			}
		}
		if (lowest != null) move(level, pos, lowest, source, false);
	}

	private boolean move(ServerLevel level, BlockPos from, BlockPos to, int source, boolean downhill) {
		BlockState target = level.getBlockState(to);
		if (!open(target) || !LocalClimate.loaded(level, to)) return false;
		int moved = HydrologyRule.transfer(source, amount(target), downhill);
		if (moved == 0) return false;
		write(level, to, amount(target) + moved);
		write(level, from, source - moved);
		return true;
	}

	/** River is a sink. Only incoming volume can overtop one bank, never a new vanilla source. */
	private void spill(ServerLevel level, BlockPos river, int volume) {
		BlockPos bank = findBank(level, river, null);
		if (bank != null) write(level, bank, Math.min(8, volume + amount(level.getBlockState(bank))));
	}

	private static BlockPos findBank(ServerLevel level, BlockPos river, BlockPos origin) {
		BlockPos bank = null;
		int lowest = 8;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos next = river.relative(direction).above();
			if (next.equals(origin) || level.isOutsideBuildHeight(next) || !LocalClimate.loaded(level, next)) continue;
			BlockState state = level.getBlockState(next);
			if (!open(state) || !level.getBlockState(next.below()).isSolid()) continue;
			if (state.getBlock() instanceof CropBlock) return next;
			if (amount(state) < lowest) {
				bank = next;
				lowest = amount(state);
			}
		}
		return bank;
	}

	private static boolean open(BlockState state) {
		return state.isAir() || state.is(ClimateBlocks.MELTWATER) || state.is(BlockTags.FIRE)
				|| state.getBlock() instanceof CropBlock || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
	}

	private static int amount(BlockState state) {
		return state.is(ClimateBlocks.MELTWATER) ? state.getValue(MeltwaterBlock.LEVEL) : 0;
	}

	private void write(ServerLevel level, BlockPos pos, int units) {
		if (level.getBlockState(pos).getBlock() instanceof CropBlock) level.destroyBlock(pos, true);
		level.setBlockAndUpdate(pos, units == 0 ? Blocks.AIR.defaultBlockState()
				: ClimateBlocks.MELTWATER.defaultBlockState().setValue(MeltwaterBlock.LEVEL, units));
		if (units > 0) enqueue(pos);
	}
}
