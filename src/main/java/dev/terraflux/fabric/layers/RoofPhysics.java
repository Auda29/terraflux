package dev.terraflux.fabric.layers;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.layers.RoofLoadRule;
import dev.terraflux.fabric.LocalClimate;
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
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

public final class RoofPhysics {
	private static final TagKey<Block> WOOD = TagKey.create(Registries.BLOCK,
			ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, "collapsible_roofs"));
	private static final int SLIDE_THRESHOLD = 3;
	private long nextCreak;

	void reset() {
		nextCreak = 0;
	}

	public static boolean supportsSnow(BlockState state) {
		return state.getFluidState().isEmpty() && (stairs(state) || state.getBlock() instanceof SlabBlock && flatWood(state));
	}

	static boolean flatWood(BlockState state) {
		return state.is(WOOD) && !(state.getBlock() instanceof StairBlock)
				&& (!(state.getBlock() instanceof SlabBlock) || state.getValue(SlabBlock.TYPE) != SlabType.BOTTOM);
	}

	static boolean stairs(BlockState state) {
		return state.is(BlockTags.STAIRS) && state.getBlock() instanceof StairBlock
				&& state.getValue(StairBlock.HALF) == Half.BOTTOM;
	}

	static boolean needsCheck(BlockState roof, int layers, TerraFluxConfig config) {
		return stairs(roof) && layers >= SLIDE_THRESHOLD
				|| config.roofCollapseEnabled && layers >= config.flatRoofBreakLayers - 2 && flatWood(roof);
	}

	/** Returns true if the column changed and its snapshot must be discarded. */
	boolean check(ServerLevel level, Column snow, TerraFluxConfig config, AvalancheScheduler queue) {
		BlockPos pos = snow.ground();
		BlockState roof = level.getBlockState(pos);
		if (!needsCheck(roof, snow.layers(), config)) return false;
		if (stairs(roof)) return slide(level, snow, roof, queue);
		boolean unsupported = unsupported(level, pos, config.roofSupportRadius);
		switch (RoofLoadRule.classify(config.roofCollapseEnabled, flatWood(roof), unsupported, snow.layers(), config.flatRoofBreakLayers)) {
			case SAFE -> { return false; }
			case WARNING -> {
				if (level.getGameTime() >= nextCreak) {
					nextCreak = level.getGameTime() + 30;
					level.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.4F, 0.55F);
					level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, roof),
							pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5, 5, 0.3, 0.05, 0.3, 0);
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
				// A custom radius can extend beyond our original 3x3 neighborhood.
				if (i % 16 == 0 && i < radius && !LocalClimate.loaded(level, support)) return false;
				if (level.getBlockState(support).isFaceSturdy(level, support, Direction.UP)) return false;
			}
		}
		return true;
	}

	private static boolean slide(ServerLevel level, Column snow, BlockState roof, AvalancheScheduler queue) {
		Direction downhill = roof.getValue(StairBlock.FACING).getOpposite();
		BlockPos previous = snow.ground();
		// Follow descending courses to the eaves, bounded by the checked chunk border.
		for (int i = 0; i < 15; i++) {
			Column next = SnowColumns.surface(level, previous.relative(downhill));
			if (next.ground().getY() >= previous.getY()) return false;
			if (stairs(level.getBlockState(next.ground()))) {
				previous = next.ground();
				continue;
			}
			int amount = Math.min(snow.layers(), SnowColumns.MAX_SNOW_LAYERS - next.layers());
			if (!snow.transfer(level, next, amount)) return false;
			queue.enqueueAround(snow.ground());
			queue.enqueueAround(next.ground());
			level.playSound(null, next.top(), SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, 0.8F, 0.75F);
			level.sendParticles(ParticleTypes.SNOWFLAKE, next.top().getX() + 0.5, next.top().getY() + 1,
					next.top().getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.08);
			return true;
		}
		return false;
	}
}
