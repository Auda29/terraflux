package dev.terraflux.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.terraflux.fabric.block.LeafPileBlock;
import dev.terraflux.fabric.layers.SnowColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpreadingSnowyDirtBlock.class)
abstract class SpreadingSnowyDirtBlockMixin {
	@ModifyReturnValue(method = "canBeGrass", at = @At("RETURN"))
	private static boolean terraflux$winterGrass(boolean survives, BlockState state, LevelReader view, BlockPos pos) {
		return survives || (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM)) && view instanceof ServerLevel level
				&& level.dimension() == Level.OVERWORLD
				&& (SnowColumns.seasonal(level, pos.above()) || level.getBlockState(pos.above()).is(LeafPileBlock.INSTANCE));
	}
}
