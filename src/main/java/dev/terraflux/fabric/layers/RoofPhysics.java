package dev.terraflux.fabric.layers;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.layers.RoofLoadRule;
import dev.terraflux.fabric.ClimateSounds;
import dev.terraflux.fabric.SurvivalNotices;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.layers.SnowColumns.Column;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

final class RoofPhysics {
	private static final TagKey<Block> WOOD = TagKey.create(Registries.BLOCK,
			ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, "collapsible_roofs"));
	private long nextCreak;

	void reset() {
		nextCreak = 0;
	}

	static boolean flatWood(BlockState state) {
		return state.is(WOOD) && !(state.getBlock() instanceof StairBlock)
				&& (!(state.getBlock() instanceof SlabBlock) || state.getValue(SlabBlock.TYPE) != SlabType.BOTTOM);
	}

	static boolean needsCheck(BlockState roof, int layers, TerraFluxConfig config) {
		return config.roofCollapseEnabled && layers >= config.flatRoofBreakLayers - 2 && flatWood(roof);
	}

	/** Returns true if the column changed and its snapshot must be discarded. */
	boolean check(ServerLevel level, Column snow, TerraFluxConfig config, AvalancheScheduler queue) {
		BlockPos pos = snow.ground();
		BlockState roof = level.getBlockState(pos);
		if (!needsCheck(roof, snow.layers(), config)) return false;
		boolean unsupported = unsupported(level, pos, config.roofSupportRadius);
		switch (RoofLoadRule.classify(config.roofCollapseEnabled, flatWood(roof), unsupported, snow.layers(), config.flatRoofBreakLayers)) {
			case SAFE -> { return false; }
			case WARNING -> {
				if (level.getGameTime() >= nextCreak) {
					nextCreak = level.getGameTime() + 30;
					if (config.survivalHintsEnabled) {
						for (var player : level.players()) {
							if (pos.closerToCenterThan(player.position(), 10)) SurvivalNotices.roofHint(player, config);
						}
					}
					level.playSound(null, pos, ClimateSounds.ROOF_CREAK, SoundSource.BLOCKS, 0.4F, 0.55F);
					level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, roof),
							pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5, 8, 0.35, 0.05, 0.35, 0);
				}
				return false;
			}
			case COLLAPSE -> {
				for (BlockPos p = snow.top(); p.getY() > pos.getY(); p = p.below()) {
					level.destroyBlock(p, true);
				}
				level.destroyBlock(pos, true);
				level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.5F, 0.55F);
				level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
						24, 0.5, 0.4, 0.5, 0.1);
				queue.enqueueAround(pos);
				return true;
			}
		}
		return false;
	}

	private static boolean unsupported(ServerLevel level, BlockPos roof, int radius) {
		BlockPos below = roof.below();
		boolean northSouth = flatWood(level.getBlockState(roof.north())) || flatWood(level.getBlockState(roof.south()));
		boolean eastWest = flatWood(level.getBlockState(roof.east())) || flatWood(level.getBlockState(roof.west()));
		if (!RoofLoadRule.interior(level.isEmptyBlock(below), northSouth, eastWest)) return false;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			for (int i = 1; i <= radius; i++) {
				BlockPos support = below.relative(direction, i);
				BlockState state = level.getBlockState(support);
				if (state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS)
						|| state.isFaceSturdy(level, support, Direction.UP)) return false;
			}
		}
		return true;
	}
}
