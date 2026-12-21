package dev.terraflux.fabric.block;

import dev.terraflux.fabric.TerraFluxMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MeltwaterBlock extends Block {
	public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, 8);
	private static final VoxelShape[] SHAPES = new VoxelShape[9];

	static {
		for (int i = 1; i <= 8; i++) SHAPES[i] = box(0, 0, 0, 16, 2 * i, 16);
	}

	MeltwaterBlock() {
		super(Properties.of().mapColor(MapColor.WATER).noCollission().noOcclusion().noLootTable()
				.randomTicks().replaceable().pushReaction(PushReaction.DESTROY));
		registerDefaultState(defaultBlockState().setValue(LEVEL, 1));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LEVEL);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
		return SHAPES[state.getValue(LEVEL)];
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
		return neighbor.is(this) && side.getAxis().isHorizontal() && neighbor.getValue(LEVEL) >= state.getValue(LEVEL);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (entity.getY() < pos.getY() + state.getValue(LEVEL) / 8.0) entity.clearFire();
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
		if (level instanceof ServerLevel && level.dimension() == Level.OVERWORLD) TerraFluxMod.WATER.enqueue(pos);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
		if (level instanceof ServerLevel && level.dimension() == Level.OVERWORLD) TerraFluxMod.WATER.enqueue(pos);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		// Revive stable pools after reload. Only random ticks age water, independently of queue traffic.
		if (level.dimension() == Level.OVERWORLD) TerraFluxMod.WATER.age(pos);
	}
}
