package dev.terraflux.fabric.mixin;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
		if (!biome.hasPrecipitation() || level.isOutsideBuildHeight(pos) || !LocalClimate.loaded(level, pos)
				|| level.getBrightness(LightLayer.BLOCK, pos) >= 10) return false;
		BlockState state = level.getBlockState(pos);
		if (!state.isAir() && !state.is(Blocks.SNOW)) return false;
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		return TemperatureModel.isFreezing(LocalClimate.temperature(level, pos, year, config))
				&& Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
	}

	@Redirect(method = "tickPrecipitation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation terraflux$seasonalPrecipitation(Biome biome, BlockPos pos) {
		Biome.Precipitation vanilla = biome.getPrecipitationAt(pos);
		ServerLevel level = (ServerLevel) (Object) this;
		if (vanilla == Biome.Precipitation.NONE || level.dimension() != Level.OVERWORLD || !LocalClimate.loaded(level, pos)) {
			return vanilla;
		}
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		double temp = LocalClimate.temperature(level, pos, year, config);
		return TemperatureModel.isFreezing(temp) ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}
}
