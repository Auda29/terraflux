package dev.terraflux.fabric.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.data.MeltwaterData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
abstract class FrozenMeltwaterMixin {
	@Shadow protected ServerLevel level;

	// removeBlock clears ownership before vanilla decides whether the ice melts.
	@Inject(method = "destroyBlock", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
	private void terraflux$rememberIce(BlockPos pos, CallbackInfoReturnable<Boolean> cir,
			@Share("trackedIce") LocalBooleanRef tracked) {
		var state = level.getBlockState(pos);
		tracked.set(level.dimension() == Level.OVERWORLD && (ClimateBlocks.isSeasonalIce(state) || state.is(Blocks.FROSTED_ICE))
				&& MeltwaterData.get(level).contains(pos.asLong()));
	}

	@Inject(method = "destroyBlock", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"))
	private void terraflux$restoreMeltwater(BlockPos pos, CallbackInfoReturnable<Boolean> cir,
			@Share("trackedIce") LocalBooleanRef tracked) {
		if (!tracked.get()) return;
		var state = level.getBlockState(pos);
		if (state.is(Blocks.WATER) && state.getFluidState().isSource()) MeltwaterData.get(level).track(pos.asLong());
	}
}
