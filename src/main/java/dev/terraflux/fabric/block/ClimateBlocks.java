package dev.terraflux.fabric.block;

import dev.terraflux.fabric.TerraFluxMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ClimateBlocks {
	public static final ThinIceBlock THIN_ICE = new ThinIceBlock();
	public static final Block THICK_ICE = new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_ICE)
			.friction(0.989F).noLootTable());
	public static final MeltwaterBlock MELTWATER = new MeltwaterBlock();
	public static final CharredGroundBlock CHARRED_GROUND = new CharredGroundBlock();

	private ClimateBlocks() {}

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
