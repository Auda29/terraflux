package dev.terraflux.fabric;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.thermal.HeatModel;
import dev.terraflux.core.thermal.SunShadowModel;
import dev.terraflux.core.weather.BlizzardModel;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LightLayer;

public final class LocalClimate {
	private LocalClimate() {
	}

	/** Reserve a loaded border for biome interpolation, neighboring columns and block updates. */
	public static boolean loaded(ServerLevel level, BlockPos pos) {
		int x = pos.getX() >> 4;
		int z = pos.getZ() >> 4;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
			}
		}
		return true;
	}

	public static double ambient(ServerLevel level, BlockPos pos, double year, TerraFluxConfig config) {
		return TemperatureModel.evaluate(level.getBiome(pos).value().getBaseTemperature(), year,
				pos.getY(), level.getSeaLevel(), level.isRaining(), 0, config).total();
	}

	public static double temperature(ServerLevel level, BlockPos pos, double year, TerraFluxConfig config) {
		return breakdown(level, pos, year, config).total();
	}

	public static TemperatureModel.Breakdown breakdown(ServerLevel level, BlockPos pos, double year, TerraFluxConfig config) {
		double base = level.getBiome(pos).value().getBaseTemperature();
		var ambient = TemperatureModel.evaluate(base, year, pos.getY(), level.getSeaLevel(), level.isRaining(), 0, config);
		double heat = HeatModel.thermalBonus(level.getBrightness(LightLayer.BLOCK, pos), ambient.total());
		if (heat == 0) return ambient;
		return new TemperatureModel.Breakdown(base, ambient.seasonalDelta(), ambient.altitudeDelta(),
				ambient.weatherDelta(), heat, ambient.total() + heat);
	}

	public static boolean directSunlight(ServerLevel level, BlockPos origin) {
		if (!loaded(level, origin)) return false;
		BlockPos.MutableBlockPos cursor = origin.mutable();
		return SunShadowModel.visible(SunShadowModel.direction(level.getDayTime()), (x, y, z) -> {
			int oldX = cursor.getX() >> 4;
			int oldZ = cursor.getZ() >> 4;
			cursor.setWithOffset(origin, x, y, z);
			if ((oldX != cursor.getX() >> 4 || oldZ != cursor.getZ() >> 4) && !loaded(level, cursor)) return true;
			var state = level.getBlockState(cursor);
			return state.canOcclude() || state.is(BlockTags.LEAVES);
		});
	}

	public static double blizzard(ServerLevel level, BlockPos pos, TerraFluxConfig config) {
		if (!level.isRaining() || !loaded(level, pos) || !level.getBiome(pos).value().hasPrecipitation()) return 0;
		TerraFluxWorldData climate = TerraFluxWorldData.get(level);
		double year = climate.getSeasonSnapshot(level, config).yearProgress();
		return BlizzardModel.intensity(true, temperature(level, pos, year, config), climate.getWindState(level).speed(),
				config.blizzardTempThreshold, config.blizzardWindThreshold);
	}
}
