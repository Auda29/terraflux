package dev.terraflux.fabric.mixin;

import dev.terraflux.fabric.layers.RoofPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowLayerBlock.class)
abstract class SnowLayerMixin {
	// Upright stairs and bottom slabs lack the full top face vanilla snow normally requires.
	@Inject(method = "canSurvive", at = @At("RETURN"), cancellable = true)
	private void terraflux$roofSnow(BlockState state, LevelReader view, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && state.is(Blocks.SNOW) && view instanceof Level level
				&& level.dimension() == Level.OVERWORLD && RoofPhysics.supportsSnow(view.getBlockState(pos.below()))) {
			cir.setReturnValue(true);
		}
	}
}
