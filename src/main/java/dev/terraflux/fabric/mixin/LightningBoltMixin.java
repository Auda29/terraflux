package dev.terraflux.fabric.mixin;

import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.ecology.WildfireScheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningBolt.class)
abstract class LightningBoltMixin {
	@Shadow private boolean visualOnly;

	@Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
	private void terraflux$ignite(int count, CallbackInfo ci) {
		LightningBolt bolt = (LightningBolt) (Object) this;
		if (!visualOnly && bolt.level() instanceof ServerLevel level) {
			if (WildfireScheduler.protectedBank(level, bolt.blockPosition().below())) ci.cancel();
			else TerraFluxMod.FIRE.lightning(level, bolt.blockPosition());
		}
	}
}
