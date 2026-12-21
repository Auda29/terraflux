package dev.terraflux.fabric.block;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

public final class CharredGroundBlock extends Block {
	CharredGroundBlock() {
		super(Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5F).sound(SoundType.GRAVEL).randomTicks());
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.dimension() != Level.OVERWORLD || !LocalClimate.loaded(level, pos)) return;
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		BlockPos top = pos.above();
		BlockState above = level.getBlockState(top);
		if (above.is(BlockTags.FIRE) || TemperatureModel.isFreezing(LocalClimate.temperature(level, top, year, config))) return;
		if (above.is(BlockTags.LOGS)) {
			level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
		} else if (above.isAir() && level.getMaxLocalRawBrightness(top) >= 9) {
			if (random.nextInt(32) == 0) {
				var biome = level.getBiome(top);
				Block sapling = biome.value().getBaseTemperature() < 0.5 ? Blocks.SPRUCE_SAPLING
						: biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)
						? Blocks.BIRCH_SAPLING : Blocks.OAK_SAPLING;
				level.setBlockAndUpdate(top, sapling.defaultBlockState());
			} else if (random.nextInt(level.isRainingAt(top) ? 4 : 16) == 0) {
				level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
			}
		}
	}
}
