package dev.terraflux.fabric.block;

import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;

import java.util.LinkedHashMap;

public final class ThinIceBlock extends HalfTransparentBlock {
	public static final IntegerProperty CRACKS = IntegerProperty.create("cracks", 0, 2);

	private final LinkedHashMap<BlockPos, Long> footfalls = new LinkedHashMap<>();

	public void reset() {
		footfalls.clear();
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.dimension() != Level.OVERWORLD || !LocalClimate.loaded(level, pos)) return;
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		if (TemperatureModel.isFreezing(LocalClimate.temperature(level, pos.above(), year, config))) {
			level.setBlockAndUpdate(pos, ClimateBlocks.THICK_ICE.defaultBlockState());
		}
	}

	ThinIceBlock() {
		super(Properties.of().mapColor(MapColor.ICE).friction(0.98F).strength(0.35F)
				.sound(SoundType.GLASS).noOcclusion().noLootTable());
		registerDefaultState(defaultBlockState().setValue(CRACKS, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CRACKS);
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (entity.isSprinting() && !entity.isSteppingCarefully()) crack(level, pos, state);
	}

	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
		super.fallOn(level, state, pos, entity, distance);
		if (distance > 1.5F) crack(level, pos, state);
	}

	private void crack(Level level, BlockPos pos, BlockState state) {
		if (!(level instanceof ServerLevel server) || !LocalClimate.loaded(server, pos)
				|| level.getBlockState(pos) != state || server.getGameTime() < footfalls.getOrDefault(pos, 0L)) return;
		// stepOn fires every movement tick. Debounce one footfall, including a sprint landing.
		footfalls.putLast(pos.immutable(), server.getGameTime() + 6);
		if (footfalls.size() > 1024) footfalls.pollFirstEntry();
		int cracks = state.getValue(CRACKS);
		server.setBlockAndUpdate(pos, cracks == 2 ? Blocks.WATER.defaultBlockState() : state.cycle(CRACKS));
		server.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F - cracks * 0.2F);
		server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5,
				pos.getY() + 1, pos.getZ() + 0.5, 10, 0.3, 0.1, 0.3, 0.08);
	}
}
