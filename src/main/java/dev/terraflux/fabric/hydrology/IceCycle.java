package dev.terraflux.fabric.hydrology;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.data.MeltwaterData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;

public final class IceCycle {
	private IceCycle() {}

	public static void sample(ServerLevel level, BlockPos pos, BlockState state, double temp, boolean summer) {
		boolean freezing = TemperatureModel.isFreezing(temp);
		if (state.is(ClimateBlocks.THIN_ICE)) {
			if (!freezing) level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
			else if (!level.getBlockTicks().hasScheduledTick(pos, ClimateBlocks.THIN_ICE)) {
				level.scheduleTick(pos, ClimateBlocks.THIN_ICE, 1200);
			}
		} else if (state.is(ClimateBlocks.THICK_ICE)) {
			if (!freezing) level.setBlockAndUpdate(pos, ClimateBlocks.THIN_ICE.defaultBlockState());
		} else if (state.is(Blocks.WATER) && state.getFluidState().isSource() && level.canSeeSky(pos.above())) {
			if (freezing && shore(level, pos) && !ClimateBlocks.THIN_ICE.recentlyBroken(level, pos)
					&& surfaceClear(level, pos)) {
				level.setBlockAndUpdate(pos, ClimateBlocks.THIN_ICE.defaultBlockState());
			} else if (summer && TemperatureModel.isSummerDroughtZone(temp) && level.random.nextInt(128) == 0) {
				dryPuddle(level, pos);
			}
		}
	}

	private static boolean surfaceClear(ServerLevel level, BlockPos pos) {
		// Leave room for swimmers to surface even when fully below the source block.
		var surface = new AABB(pos.getX() - 0.1, pos.getY() - 1.5, pos.getZ() - 0.1,
				pos.getX() + 1.1, pos.getY() + 1.2, pos.getZ() + 1.1);
		return level.getEntitiesOfClass(Entity.class, surface,
				e -> !e.isSpectator() && (e instanceof LivingEntity || e instanceof Boat)).isEmpty();
	}

	private static boolean shore(ServerLevel level, BlockPos pos) {
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos side = pos.relative(direction);
			BlockState state = level.getBlockState(side);
			if (state.is(ClimateBlocks.THIN_ICE) || state.is(ClimateBlocks.THICK_ICE) || state.is(Blocks.ICE)
					|| state.is(Blocks.PACKED_ICE) || state.isFaceSturdy(level, side, direction.getOpposite())) return true;
		}
		return false;
	}

	/** Validate the entire enclosed pool before removing a single source. */
	private static void dryPuddle(ServerLevel level, BlockPos start) {
		var pool = new ArrayList<BlockPos>();
		pool.add(start);
		for (int i = 0; i < pool.size(); i++) {
			BlockPos pos = pool.get(i);
			BlockPos below = pos.below();
			if (!LocalClimate.loaded(level, pos) || MeltwaterData.get(level).contains(pos.asLong())
					|| level.isRaining() && level.getBiome(pos).value().hasPrecipitation()
					|| !level.isEmptyBlock(pos.above()) || !level.canSeeSky(pos.above())
					|| !HydrologyScheduler.naturalSoil(level.getBlockState(below))
					|| !level.getFluidState(below).isEmpty() || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return;
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos next = pos.relative(direction);
				if (pool.contains(next)) continue;
				BlockState state = level.getBlockState(next);
				if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
					if (pool.size() == 2) return;
					pool.add(next);
				} else if (!HydrologyScheduler.naturalSoil(state) || !state.getFluidState().isEmpty()
						|| !state.isFaceSturdy(level, next, direction.getOpposite())) return;
			}
		}
		for (BlockPos pos : pool) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
	}
}
