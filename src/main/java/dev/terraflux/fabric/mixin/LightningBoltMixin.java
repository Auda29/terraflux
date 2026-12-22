package dev.terraflux.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.ecology.WildfireScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningBolt.class)
abstract class LightningBoltMixin {
	@Shadow private boolean visualOnly;

	// Vanilla also tries random positions around the strike. Check each bank independently.
	@WrapOperation(method = "spawnFire", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/state/BlockState;canSurvive(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean terraflux$protectBank(BlockState fire, LevelReader view, BlockPos pos, Operation<Boolean> original) {
		return !(view instanceof ServerLevel level && WildfireScheduler.protectedBank(level, pos.below()))
				&& original.call(fire, view, pos);
	}

	@Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
	private void terraflux$ignite(int count, CallbackInfo ci) {
		LightningBolt bolt = (LightningBolt) (Object) this;
		if (!visualOnly && bolt.level() instanceof ServerLevel level) {
			if (WildfireScheduler.protectedBank(level, bolt.blockPosition().below())) ci.cancel();
			else TerraFluxMod.FIRE.lightning(level, bolt.blockPosition());
		}
	}
}
