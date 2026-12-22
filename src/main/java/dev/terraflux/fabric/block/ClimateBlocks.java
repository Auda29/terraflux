package dev.terraflux.fabric.block;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

public final class ClimateBlocks {
	public static final ThinIceBlock THIN_ICE = new ThinIceBlock();
	public static final Block THICK_ICE = new IceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE)
			.friction(0.989F).pushReaction(PushReaction.BLOCK).randomTicks().noLootTable()) {
		@Override
		protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
			if (level.dimension() != Level.OVERWORLD || !LocalClimate.loaded(level, pos)) return;
			var config = TerraFluxConfigManager.get();
			double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
			if (!TemperatureModel.isFreezing(LocalClimate.ambient(level, pos.above(), year, config))) {
				level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
			}
		}
	};
	public static final MeltwaterBlock MELTWATER = new MeltwaterBlock();
	public static final CharredGroundBlock CHARRED_GROUND = new CharredGroundBlock();

	private ClimateBlocks() {}

	public static boolean isSeasonalIce(BlockState state) {
		return state.is(THIN_ICE) || state.is(THICK_ICE);
	}

	public static void register() {
		register("thin_ice", THIN_ICE);
		register("thick_ice", THICK_ICE);
		register("meltwater", MELTWATER);
		register("charred_ground", CHARRED_GROUND);
	}

	private static void register(String name, Block block) {
		Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, name), block);
	}
}
