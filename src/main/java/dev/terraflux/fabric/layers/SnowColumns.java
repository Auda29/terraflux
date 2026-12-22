package dev.terraflux.fabric.layers;

import dev.terraflux.core.layers.AvalancheRule;
import dev.terraflux.core.thermal.HeatModel;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.data.SnowpackData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Column snapshots are short-lived. Callers must check the loaded neighborhood before reading. */
public final class SnowColumns {
	public static final int MAX_SNOW_LAYERS = AvalancheRule.CAPACITY;
	private static final int BLOCK_LAYERS = 8;

	private SnowColumns() {
	}

	public static boolean isSnow(BlockState state) {
		return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK);
	}

	public static boolean seasonal(ServerLevel level, BlockPos pos) {
		return seasonal(level, pos, level.getBlockState(pos));
	}

	private static boolean seasonal(ServerLevel level, BlockPos pos, BlockState state) {
		return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) && SnowpackData.get(level).contains(pos.asLong());
	}

	/** Remove only seasonal load before its supporting canopy disappears. */
	public static void clearLoad(ServerLevel level, BlockPos support) {
		BlockPos top = support;
		while (seasonal(level, top.above())) top = top.above();
		while (top.getY() > support.getY()) {
			level.removeBlock(top, false);
			top = top.below();
		}
	}

	public static boolean heated(ServerLevel level, BlockPos pos) {
		return HeatModel.heated(level.getBrightness(LightLayer.BLOCK, pos))
				|| HeatModel.heated(level.getBrightness(LightLayer.BLOCK, pos.above()));
	}

	public static void vapor(ServerLevel level, BlockPos top) {
		level.sendParticles(ParticleTypes.CLOUD, top.getX() + 0.5, top.getY() + 0.6,
				top.getZ() + 0.5, 5, 0.22, 0.15, 0.22, 0.025);
	}

	public static Column surface(ServerLevel level, BlockPos pos) {
		int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
		return fromTop(level, pos.atY(y - 1));
	}

	static boolean groundCover(BlockState state) {
		return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(BlockTags.SMALL_FLOWERS);
	}

	// WORLD_SURFACE includes plants. A slide lands on the soil beneath them.
	static Column landing(ServerLevel level, BlockPos pos) {
		Column surface = surface(level, pos);
		return surface.layers() == 0 && groundCover(level.getBlockState(surface.ground()))
				? fromTop(level, surface.ground().below()) : surface;
	}

	static Column fromTop(ServerLevel level, BlockPos top) {
		BlockPos ground = top;
		int layers = 0;
		for (int i = 0; i < MAX_SNOW_LAYERS / BLOCK_LAYERS; i++) {
			BlockState state = level.getBlockState(ground);
			if (!seasonal(level, ground, state)) break;
			layers += state.is(Blocks.SNOW_BLOCK) ? BLOCK_LAYERS : state.getValue(SnowLayerBlock.LAYERS);
			ground = ground.below();
		}
		return new Column(ground, layers);
	}

	public record Column(BlockPos ground, int layers) {
		public BlockPos top() {
			return ground.above(blocks(layers));
		}

		private static int blocks(int count) {
			return Math.ceilDiv(count, BLOCK_LAYERS);
		}

		boolean canHold(ServerLevel level, int count) {
			if (count < 0 || count > MAX_SNOW_LAYERS || level.isOutsideBuildHeight(ground)
					|| seasonal(level, ground)) return false; // deeper seasonal snowpack
			if (count <= layers) return true;
			if (count > BLOCK_LAYERS) {
				SnowpackData data = SnowpackData.get(level);
				// Only new support tiers consume tracking slots.
				int needed = blocks(count) - Math.max(1, blocks(layers));
				if (needed > data.remaining()) return false;
			}
			if (ClimateBlocks.isSeasonalIce(level.getBlockState(ground))) return false;
			if (heated(level, ground.above(blocks(count)))) return false;
			if (layers == 0 && !Blocks.SNOW.defaultBlockState().canSurvive(level, ground.above())) return false;
			for (int i = blocks(layers) + 1; i <= blocks(count); i++) {
				BlockPos pos = ground.above(i);
				if (level.isOutsideBuildHeight(pos)) return false;
				BlockState state = level.getBlockState(pos);
				if (!state.isAir() && !groundCover(state)) return false;
			}
			return true;
		}

		/** After validation, remove top-down and build bottom-up so a cap never loses its support. */
		boolean write(ServerLevel level, int count) {
			int height = blocks(count);
			for (int i = blocks(layers); i > height; i--) {
				level.removeBlock(ground.above(i), false);
			}
			// Leave existing support tiers untouched, including legacy eight-layer supports.
			for (int i = Math.max(1, Math.min(blocks(layers), height)); i <= height; i++) {
				BlockPos pos = ground.above(i);
				BlockState state = i < height ? Blocks.SNOW_BLOCK.defaultBlockState()
						: Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, count - (i - 1) * BLOCK_LAYERS);
				BlockState previous = level.getBlockState(pos);
				if (previous == state) continue;
				boolean fullBlock = state.is(Blocks.SNOW_BLOCK);
				if (fullBlock && !SnowpackData.get(level).track(pos.asLong())) return false;
				if (state.getCollisionShape(level, pos).max(Direction.Axis.Y)
						> previous.getCollisionShape(level, pos).max(Direction.Axis.Y)) {
					Block.pushEntitiesUp(previous, state, level, pos);
				}
				if (!level.setBlockAndUpdate(pos, state)) {
					if (fullBlock) SnowpackData.get(level).remove(pos.asLong());
					return false;
				}
			}
			return true;
		}

		boolean addLayer(ServerLevel level) {
			return canHold(level, layers + 1) && write(level, layers + 1);
		}

		boolean transfer(ServerLevel level, Column target, int amount) {
			if (amount <= 0 || !canHold(level, layers - amount) || !target.canHold(level, target.layers + amount)) {
				return false;
			}
			return target.write(level, target.layers + amount) && write(level, layers - amount);
		}
	}
}
