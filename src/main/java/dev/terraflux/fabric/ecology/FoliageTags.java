package dev.terraflux.fabric.ecology;

import dev.terraflux.fabric.TerraFluxMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class FoliageTags {
	private static final TagKey<Block> DECIDUOUS = tag("deciduous_leaves");
	private static final TagKey<Block> EVERGREEN = tag("evergreen_leaves");

	private FoliageTags() {
	}

	private static TagKey<Block> tag(String name) {
		return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, name));
	}

	public static boolean deciduous(BlockState state) {
		return state.is(DECIDUOUS) && !state.is(EVERGREEN);
	}
}
