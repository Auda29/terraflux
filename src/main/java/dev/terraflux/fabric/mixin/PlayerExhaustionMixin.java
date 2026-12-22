package dev.terraflux.fabric.mixin;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.layers.WinterSimulation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class PlayerExhaustionMixin {
	// Multiply actual activity costs, independent of saturation or the food tick's 4-point rollover.
	@ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
	private float terraflux$blizzardExhaustion(float amount) {
		if ((Object) this instanceof ServerPlayer player) {
			TerraFluxConfig config = TerraFluxConfigManager.get();
			if (player.canFreeze() && WinterSimulation.exposed(player, config)) return (float) (amount * config.blizzardHungerMultiplier);
		}
		return amount;
	}
}
