package dev.terraflux.fabric.mixin;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({CropBlock.class, SaplingBlock.class, StemBlock.class})
abstract class WinterGrowthMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void terraflux$pauseGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (level.dimension() != Level.OVERWORLD || !LocalClimate.loaded(level, pos)) return;
		TerraFluxConfig config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		if (TemperatureModel.isFreezing(LocalClimate.temperature(level, pos, year, config))) ci.cancel();
	}
}
