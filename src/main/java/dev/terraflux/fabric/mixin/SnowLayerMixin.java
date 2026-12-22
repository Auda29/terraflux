package dev.terraflux.fabric.mixin;

import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.layers.RoofPhysics;
import dev.terraflux.fabric.layers.SnowColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowLayerBlock.class)
abstract class SnowLayerMixin {
	// Vanilla would silently remove the entire cap at light > 11, including under cover.
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void terraflux$vapor(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!state.is(Blocks.SNOW) || level.dimension() != Level.OVERWORLD) return;
		ci.cancel();
		if (!LocalClimate.loaded(level, pos) || !SnowColumns.heated(level, pos)) return;
		int layers = state.getValue(SnowLayerBlock.LAYERS);
		if (layers == 1) level.removeBlock(pos, false);
		else level.setBlockAndUpdate(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1));
		SnowColumns.vapor(level, pos);
	}

	// Extend vanilla support to upright stairs. Snow above a bottom slab would float half a block.
	@Inject(method = "canSurvive", at = @At("RETURN"), cancellable = true)
	private void terraflux$roofSnow(BlockState state, LevelReader view, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		BlockState support = view.getBlockState(pos.below());
		if (ClimateBlocks.isSeasonalIce(support)) {
			cir.setReturnValue(false);
			return;
		}
		if (!cir.getReturnValueZ() && state.is(Blocks.SNOW) && view instanceof Level level
				&& level.dimension() == Level.OVERWORLD && RoofPhysics.supportsSnow(support)) {
			cir.setReturnValue(true);
		}
	}
}
