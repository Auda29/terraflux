package dev.terraflux.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.ecology.WildfireScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FireBlock.class)
abstract class FireBlockMixin {
	@Inject(method = "onPlace", at = @At("TAIL"))
	private void terraflux$ignite(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving, CallbackInfo ci) {
		if (level instanceof ServerLevel server) TerraFluxMod.FIRE.enqueue(server, pos);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void terraflux$spread(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		TerraFluxMod.FIRE.enqueue(level, pos);
	}

	@ModifyReturnValue(method = "isNearRain", at = @At("RETURN"))
	private boolean terraflux$stormRain(boolean rain, Level level, BlockPos pos) {
		return rain && !(level instanceof ServerLevel server && WildfireScheduler.dryStorm(server, pos.below()));
	}

	// Only scan moisture on the successful burn branch, before it consumes a block.
	@Inject(method = "checkBurnOut", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"),
			cancellable = true)
	private void terraflux$protectFuel(Level level, BlockPos pos, int chance, RandomSource random, int age, CallbackInfo ci) {
		if (level instanceof ServerLevel server && WildfireScheduler.protectedFromSpread(server, pos)) ci.cancel();
	}

	@Inject(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I",
			at = @At("RETURN"), cancellable = true)
	private void terraflux$protectBank(LevelReader level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (cir.getReturnValueI() > 0 && level instanceof ServerLevel server && WildfireScheduler.protectedFromSpread(server, pos.below())) {
			cir.setReturnValue(0);
		}
	}
}
