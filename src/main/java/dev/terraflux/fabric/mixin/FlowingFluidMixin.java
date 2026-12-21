package dev.terraflux.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.terraflux.fabric.data.MeltwaterData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FlowingFluid.class)
abstract class FlowingFluidMixin {
	// Only discount the horizontal source count. Flow strength and vanilla gamerules are untouched.
	@ModifyExpressionValue(method = "getNewLiquid", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/material/FluidState;isSource()Z"))
	private boolean terraflux$countSource(boolean source, @Local(argsOnly = true) Level level,
										 @Local(ordinal = 1) BlockPos neighbor) {
		if (!source || !((Object) this instanceof WaterFluid) || !(level instanceof ServerLevel server)
				|| level.dimension() != Level.OVERWORLD) return source;
		return !MeltwaterData.get(server).contains(neighbor.asLong());
	}
}
