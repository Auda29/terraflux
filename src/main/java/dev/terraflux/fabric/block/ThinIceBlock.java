package dev.terraflux.fabric.block;

import dev.terraflux.core.layers.IceLoadRule;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.fabric.ClimateSounds;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.SurvivalNotices;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;

public final class ThinIceBlock extends IceBlock {
	public static final IntegerProperty CRACKS = IntegerProperty.create("cracks", 0, 2);

	private final LinkedHashMap<BlockPos, Long> footfalls = new LinkedHashMap<>();
	private final LinkedHashMap<BlockPos, Long> brokenUntil = new LinkedHashMap<>();

	public void reset() {
		footfalls.clear();
		brokenUntil.clear();
	}

	public boolean recentlyBroken(ServerLevel level, BlockPos pos) {
		Long until = brokenUntil.get(pos);
		if (until == null) return false;
		if (level.getGameTime() < until) return true;
		brokenUntil.remove(pos);
		return false;
	}

	private void recordBreak(ServerLevel level, BlockPos pos) {
		if (level.dimension() != Level.OVERWORLD) return;
		brokenUntil.putLast(pos.immutable(), level.getGameTime() + 160);
		if (brokenUntil.size() > 1024) brokenUntil.pollFirstEntry();
	}

	@Override
	public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
			@Nullable BlockEntity blockEntity, ItemStack tool) {
		super.playerDestroy(level, player, pos, state, blockEntity, tool);
		if (level instanceof ServerLevel server && server.getBlockState(pos).is(Blocks.WATER)) {
			recordBreak(server, pos);
		}
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
		super.onPlace(state, level, pos, previous, moving);
		if (level instanceof ServerLevel server && level.dimension() == Level.OVERWORLD && !previous.is(this)) {
			footfalls.remove(pos);
			brokenUntil.remove(pos);
			server.scheduleTick(pos, this, 1200);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.dimension() != Level.OVERWORLD) return;
		if (!LocalClimate.loaded(level, pos)) {
			level.scheduleTick(pos, this, 200);
			return;
		}
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		if (TemperatureModel.isFreezing(LocalClimate.temperature(level, pos.above(), year, config))) {
			level.setBlockAndUpdate(pos, ClimateBlocks.THICK_ICE.defaultBlockState());
		} else {
			level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
		}
	}

	ThinIceBlock() {
		super(Properties.of().mapColor(MapColor.ICE).friction(0.98F).strength(0.35F)
				.pushReaction(PushReaction.BLOCK).sound(SoundType.GLASS).noOcclusion().noLootTable());
		registerDefaultState(defaultBlockState().setValue(CRACKS, 0));
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
		return neighbor.is(Blocks.ICE) || neighbor.is(ClimateBlocks.THICK_ICE) || super.skipRendering(state, neighbor, side);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CRACKS);
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		crack(level, pos, state, entity, 0);
	}

	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
		super.fallOn(level, state, pos, entity, distance);
		crack(level, pos, state, entity, distance);
	}

	private void crack(Level level, BlockPos pos, BlockState state, Entity entity, float fall) {
		if (!(level instanceof ServerLevel server) || !LocalClimate.loaded(server, pos)
				|| !(entity instanceof LivingEntity) || level.getBlockState(pos) != state) return;
		int cracks = state.getValue(CRACKS);
		int next = IceLoadRule.cracks(cracks, entity.isSteppingCarefully(), entity.isSprinting(), fall,
				server.getGameTime() < footfalls.getOrDefault(pos, 0L));
		if (next == cracks) return;
		// stepOn fires every movement tick. Debounce one footfall, including a sprint landing.
		footfalls.putLast(pos.immutable(), server.getGameTime() + 6);
		if (footfalls.size() > 1024) footfalls.pollFirstEntry();
		boolean broken = next >= 3;
		if (!server.setBlockAndUpdate(pos, broken ? Blocks.WATER.defaultBlockState() : state.setValue(CRACKS, next))) return;
		if (entity instanceof ServerPlayer player) {
			SurvivalNotices.thinIceHint(player, TerraFluxConfigManager.get());
		}
		if (broken) {
			recordBreak(server, pos);
			server.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F - cracks * 0.2F);
		} else {
			if (next == 2) {
				server.playSound(null, pos, ClimateSounds.THIN_ICE_FRACTURE, SoundSource.BLOCKS, 0.8F, 1.1F);
			} else {
				server.playSound(null, pos, ClimateSounds.THIN_ICE_CRACK, SoundSource.BLOCKS, 0.6F, 1.4F);
			}
		}
		server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5,
				pos.getY() + 1, pos.getZ() + 0.5, 10, 0.3, 0.1, 0.3, 0.08);
	}
}
