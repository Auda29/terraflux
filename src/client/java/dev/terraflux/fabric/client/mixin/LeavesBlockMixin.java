package dev.terraflux.fabric.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.terraflux.fabric.client.ClientClimateState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LeavesBlock.class)
abstract class LeavesBlockMixin {
	@WrapOperation(method = "animateTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;isRainingAt(Lnet/minecraft/core/BlockPos;)Z"))
	private boolean terraflux$dripInRain(Level level, BlockPos pos, Operation<Boolean> original) {
		if (!original.call(level, pos)) return false;
		if (!(level instanceof ClientLevel clientLevel)) return true;
		return ClientClimateState.precipitation(clientLevel, clientLevel.getBiome(pos).value(), pos,
				Biome.Precipitation.RAIN) == Biome.Precipitation.RAIN;
	}
}
