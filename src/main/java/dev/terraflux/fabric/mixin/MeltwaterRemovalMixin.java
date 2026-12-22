package dev.terraflux.fabric.mixin;

import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.data.MeltwaterData;
import dev.terraflux.fabric.data.SnowpackData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class MeltwaterRemovalMixin {
	// Forget bucketed or replaced sources immediately, even if a player refills the same voxel.
	@Inject(method = "onBlockStateChange", at = @At("HEAD"))
	private void terraflux$forgetSource(BlockPos pos, BlockState old, BlockState state, CallbackInfo ci) {
		ServerLevel level = (ServerLevel) (Object) this;
		if (level.dimension() != Level.OVERWORLD) return;
		if (old.is(Blocks.SNOW_BLOCK) && !state.is(Blocks.SNOW_BLOCK)) SnowpackData.get(level).remove(pos.asLong());
		if (terraflux$waterOrIce(old) && !terraflux$waterOrIce(state)) MeltwaterData.get(level).remove(pos.asLong());
	}

	private static boolean terraflux$waterOrIce(BlockState state) {
		return state.is(Blocks.WATER) && state.getFluidState().isSource()
				|| state.is(ClimateBlocks.THIN_ICE) || state.is(ClimateBlocks.THICK_ICE);
	}
}
