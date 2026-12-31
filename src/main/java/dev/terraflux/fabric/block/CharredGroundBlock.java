package dev.terraflux.fabric.block;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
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
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
		super.onPlace(state, level, pos, previous, moving);
		if (!previous.is(this) && level instanceof ServerLevel server && level.dimension() == Level.OVERWORLD) {
			TerraFluxMod.WINTER.markFreshCharred(server, pos);
		}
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
			if (random.nextInt(level.isRainingAt(top) ? 4 : 16) != 0) return;
			// One recovery roll per patch, so rain speeds recovery without changing the mix.
			if (random.nextInt(12) == 0 && sprout(level, top)) return;
			level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
		}
	}

	private static boolean sprout(ServerLevel level, BlockPos top) {
		var biome = level.getBiome(top);
		Block sapling;
		if (biome.is(Biomes.CHERRY_GROVE)) sapling = Blocks.CHERRY_SAPLING;
		else if (biome.is(BiomeTags.IS_JUNGLE)) sapling = Blocks.JUNGLE_SAPLING;
		else if (biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) sapling = Blocks.BIRCH_SAPLING;
		else if (biome.is(BiomeTags.IS_TAIGA) || biome.is(Biomes.WINDSWEPT_FOREST)
				|| biome.is(Biomes.WINDSWEPT_HILLS) || biome.is(Biomes.WINDSWEPT_GRAVELLY_HILLS)) sapling = Blocks.SPRUCE_SAPLING;
		else if (biome.is(Biomes.DARK_FOREST)) sapling = Blocks.DARK_OAK_SAPLING;
		else if (biome.is(Biomes.SAVANNA) || biome.is(Biomes.SAVANNA_PLATEAU)
				|| biome.is(Biomes.WINDSWEPT_SAVANNA)) sapling = Blocks.ACACIA_SAPLING;
		else if (biome.is(BiomeTags.IS_FOREST) || biome.is(Biomes.WOODED_BADLANDS)) sapling = Blocks.OAK_SAPLING;
		else return false;

		// Dark oak needs a single 2x2 planting. Reserve the spacing around its entire footprint.
		int width = sapling == Blocks.DARK_OAK_SAPLING ? 2 : 1;
		for (BlockPos pos : BlockPos.betweenClosed(top.offset(-3, -4, -3), top.offset(width + 2, 4, width + 2))) {
			BlockState state = level.getBlockState(pos);
			if (state.is(BlockTags.SAPLINGS) || state.is(BlockTags.LOGS)) return false;
		}
		BlockPos end = top.offset(width - 1, 0, width - 1);
		for (BlockPos pos : BlockPos.betweenClosed(top, end)) {
			if (!level.isEmptyBlock(pos) || !sapling.defaultBlockState().canSurvive(level, pos)) return false;
		}
		for (BlockPos pos : BlockPos.betweenClosed(top, end)) level.setBlockAndUpdate(pos, sapling.defaultBlockState());
		return true;
	}
}
