package dev.terraflux.fabric.ecology;

import dev.terraflux.core.layers.LayerDriftRule;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.block.LeafPileBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import static dev.terraflux.fabric.block.LeafPileBlock.INSTANCE;
import static dev.terraflux.fabric.block.LeafPileBlock.LAYERS;

final class LeafPiles {
	private static final int GROUND_SEARCH = 32;
	private static final int DRIFT_HEIGHT = 4;

	private LeafPiles() {
	}

	static void drop(ServerLevel level, BlockPos leaf) {
		for (int depth = 1; depth <= GROUND_SEARCH; depth++) {
			BlockPos pos = leaf.below(depth);
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || state.is(BlockTags.LEAVES)) continue;
			if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)) return;
			addLayer(level, state.is(INSTANCE) ? pos : pos.above());
			return;
		}
	}

	static void drift(ServerLevel level, BlockPos pos, BlockState pile, WindState wind) {
		if (!level.getBlockState(pos.above()).isAir()) return;
		// Transfer only the exposed layer, using the foot of the column to detect a wall.
		BlockPos base = pos;
		for (int i = 0; i < DRIFT_HEIGHT && level.getBlockState(base.below()).is(INSTANCE); i++) {
			base = base.below();
		}
		LayerDriftRule.Step step = LayerDriftRule.downwind(wind);
		BlockPos target = base.offset(step.dx(), 0, step.dz());
		BlockState next = level.getBlockState(target);
		boolean blocked = blocksDrift(next) || (step.dx() != 0 && step.dz() != 0
				&& blocksDrift(level.getBlockState(base.offset(step.dx(), 0, 0)))
				&& blocksDrift(level.getBlockState(base.offset(0, 0, step.dz()))));
		if (!LayerDriftRule.shouldDrift(wind, level.random.nextDouble(), blocked)) return;
		if (next.isAir() && !INSTANCE.defaultBlockState().canSurvive(level, target)) {
			target = target.below();
		}
		if (!addLayer(level, target)) return;
		int layers = pile.getValue(LAYERS);
		level.setBlockAndUpdate(pos, layers == 1 ? Blocks.AIR.defaultBlockState() : pile.setValue(LAYERS, layers - 1));
	}

	private static boolean blocksDrift(BlockState state) {
		return !state.isAir() && !state.is(INSTANCE);
	}

	private static boolean addLayer(ServerLevel level, BlockPos target) {
		for (int i = 0; i < DRIFT_HEIGHT; i++, target = target.above()) {
			BlockState state = level.getBlockState(target);
			if (state.is(INSTANCE)) {
				int layers = state.getValue(LAYERS);
				if (layers == LeafPileBlock.MAX_HEIGHT) continue;
				return level.setBlockAndUpdate(target, state.setValue(LAYERS, layers + 1));
			}
			BlockState support = level.getBlockState(target.below());
			if (support.is(Blocks.SNOW) || support.is(Blocks.SNOW_BLOCK)) return false;
			BlockState fresh = INSTANCE.defaultBlockState();
			return state.isAir() && fresh.canSurvive(level, target) && level.setBlockAndUpdate(target, fresh);
		}
		return false;
	}
}
