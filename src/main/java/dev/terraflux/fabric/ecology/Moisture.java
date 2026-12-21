package dev.terraflux.fabric.ecology;

import dev.terraflux.fabric.block.ClimateBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;

public final class Moisture {
	private Moisture() {}

	/** Shared by server and mesh workers. Never retain the view or its mutable cursor. */
	public static boolean nearby(BlockGetter view, BlockPos ground, int radius) {
		int r = Math.clamp(radius, 0, 8);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r) continue;
				for (int dy = -1; dy <= 1; dy++) {
					var state = view.getBlockState(cursor.setWithOffset(ground, dx, dy, dz));
					if (state.is(Blocks.WATER) || state.is(ClimateBlocks.MELTWATER)) return true;
				}
			}
		}
		return false;
	}
}
