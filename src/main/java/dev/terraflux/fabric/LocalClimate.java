package dev.terraflux.fabric;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.BlizzardModel;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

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

	public static double temperature(ServerLevel level, BlockPos pos, double year, TerraFluxConfig config) {
		return TemperatureModel.evaluate(level.getBiome(pos).value().getBaseTemperature(), year,
				pos.getY(), level.getSeaLevel(), level.isRaining(), 0, config).total();
	}

	public static double blizzard(ServerLevel level, BlockPos pos, TerraFluxConfig config) {
		if (!level.isRaining() || !loaded(level, pos)) return 0;
		TerraFluxWorldData climate = TerraFluxWorldData.get(level);
		double year = climate.getSeasonSnapshot(level, config).yearProgress();
		return BlizzardModel.intensity(true, temperature(level, pos, year, config), climate.getWindState(level).speed(),
				config.blizzardTempThreshold, config.blizzardWindThreshold);
	}
}
