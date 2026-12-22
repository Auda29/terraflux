package dev.terraflux.fabric.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.terraflux.fabric.client.ClientClimateState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Shadow @Nullable private ClientLevel level;

	@WrapOperation(method = {"renderSnowAndRain", "tickRain"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation terraflux$seasonalPrecipitation(Biome biome, BlockPos pos,
			Operation<Biome.Precipitation> original) {
		Biome.Precipitation vanilla = original.call(biome, pos);
		return ClientClimateState.precipitation(this.level, biome, pos, vanilla);
	}
}
