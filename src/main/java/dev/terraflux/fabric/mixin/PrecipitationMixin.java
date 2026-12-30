package dev.terraflux.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.terraflux.core.ecology.FireWindRule;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.layers.SnowColumns;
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

@Mixin(ServerLevel.class)
abstract class PrecipitationMixin {
	// Leave precipitation handling (cauldrons, etc.) intact. Only the seasonal pass creates ice.
	@WrapOperation(method = "tickPrecipitation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean terraflux$seasonalIce(Biome biome, LevelReader view, BlockPos pos, Operation<Boolean> original) {
		return ((ServerLevel) (Object) this).dimension() != Level.OVERWORLD && original.call(biome, view, pos);
	}

	@WrapOperation(method = "tickPrecipitation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean terraflux$seasonalSnow(Biome biome, LevelReader view, BlockPos pos, Operation<Boolean> original) {
		ServerLevel level = (ServerLevel) (Object) this;
		if (level.dimension() != Level.OVERWORLD) return original.call(biome, view, pos);
		if (!biome.hasPrecipitation() || level.isOutsideBuildHeight(pos) || !LocalClimate.loaded(level, pos)
				|| level.getBrightness(LightLayer.BLOCK, pos) >= 10) return false;
		if (SnowColumns.isSnow(level.getBlockState(pos.below()))) return false;
		BlockState state = level.getBlockState(pos);
		if (!state.isAir() && !state.is(Blocks.SNOW)) return false;
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		return TemperatureModel.isFreezing(LocalClimate.temperature(level, pos, year, config))
				&& Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
	}

	@WrapOperation(method = "tickPrecipitation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation terraflux$seasonalPrecipitation(Biome biome, BlockPos pos,
			Operation<Biome.Precipitation> original) {
		Biome.Precipitation vanilla = original.call(biome, pos);
		ServerLevel level = (ServerLevel) (Object) this;
		if (vanilla == Biome.Precipitation.NONE || level.dimension() != Level.OVERWORLD || !LocalClimate.loaded(level, pos)) {
			return vanilla;
		}
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		double ambient = LocalClimate.ambient(level, pos, year, config);
		if (FireWindRule.dryStorm(level.isThundering(), year, ambient, false)) return Biome.Precipitation.NONE;
		double temp = LocalClimate.temperature(level, pos, year, config);
		return TemperatureModel.isFreezing(temp) ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}
}
