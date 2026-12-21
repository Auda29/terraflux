package dev.terraflux.fabric.mixin;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerLevel.class)
abstract class PrecipitationMixin {
	// Leave precipitation handling (cauldrons, etc.) intact. Only the seasonal pass creates ice.
	@Redirect(method = "tickPrecipitation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean terraflux$seasonalIce(Biome biome, LevelReader view, BlockPos pos) {
		return ((ServerLevel) view).dimension() != Level.OVERWORLD && biome.shouldFreeze(view, pos);
	}

	@Redirect(method = "tickPrecipitation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean terraflux$seasonalSnow(Biome biome, LevelReader view, BlockPos pos) {
		ServerLevel level = (ServerLevel) view;
		if (level.dimension() != Level.OVERWORLD) return biome.shouldSnow(view, pos);
		if (!LocalClimate.loaded(level, pos) || !biome.shouldSnow(view, pos)) return false;
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		return TemperatureModel.isFreezing(LocalClimate.temperature(level, pos, year, config));
	}
}
