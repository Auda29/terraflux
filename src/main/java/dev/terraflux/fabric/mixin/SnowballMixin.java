package dev.terraflux.fabric.mixin;

import dev.terraflux.fabric.TerraFluxMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Snowball.class)
abstract class SnowballMixin {
	// Snowball overrides onHit but inherits onHitBlock from Projectile in 1.21.1.
	@Inject(method = "onHit", at = @At("HEAD"))
	private void terraflux$impact(HitResult hit, CallbackInfo ci) {
		if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
				&& ((Snowball) (Object) this).level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
			TerraFluxMod.WINTER.snowball(level, block.getBlockPos());
		}
	}
}
