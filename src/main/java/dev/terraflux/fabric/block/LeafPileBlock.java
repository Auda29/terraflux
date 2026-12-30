package dev.terraflux.fabric.block;

import dev.terraflux.core.ecology.LeafCycleModel;
import dev.terraflux.core.layers.LayerDriftRule;
import dev.terraflux.core.season.Season;
import dev.terraflux.fabric.ClimateSounds;
import dev.terraflux.fabric.TerraFluxMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class LeafPileBlock extends SnowLayerBlock {
	public static final LeafPileBlock INSTANCE = new LeafPileBlock();

	private LeafPileBlock() {
		// No random ticks, so the snow light-melting behavior never runs.
		super(Properties.of().mapColor(MapColor.COLOR_ORANGE).sound(SoundType.GRASS)
				.strength(0.1F).noLootTable().pushReaction(PushReaction.DESTROY));
	}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK,
				ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, "leaf_pile"), INSTANCE);
	}

	public static boolean decompose(ServerLevel level, BlockPos pos, BlockState state, double temp, double year,
									boolean catchUp) {
		// Defer decay until thaw has removed any supported snow or upper pile.
		BlockState above = level.getBlockState(pos.above());
		if (above.is(INSTANCE) || above.is(Blocks.SNOW) || above.is(Blocks.SNOW_BLOCK)) return false;
		double chance = LeafCycleModel.decayChance(temp, year, level.isRaining());
		if (chance == 0 || !catchUp && level.random.nextDouble() >= chance) return false;
		int layers = state.getValue(LAYERS);
		return level.setBlockAndUpdate(pos, layers == 1 || catchUp && year >= Season.SUMMER.startProgress()
				? Blocks.AIR.defaultBlockState() : state.setValue(LAYERS, layers - 1));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE_BY_LAYER[state.getValue(LAYERS)];
	}

	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
		BlockPos cursor = pos;
		int layers = state.getValue(LAYERS);
		// Only a full lower block can support a second pile. Stop as soon as the threshold is met.
		while (!LayerDriftRule.cushionsFall(layers)) {
			cursor = cursor.below();
			BlockState below = level.getBlockState(cursor);
			if (!below.is(this)) break;
			layers += below.getValue(LAYERS);
		}
		if (!(entity instanceof LivingEntity) || !LayerDriftRule.cushionsFall(layers)) {
			super.fallOn(level, state, pos, entity, distance);
			return;
		}
		if (level instanceof ServerLevel server && distance > 1) {
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
					entity.getX(), entity.getY() + 0.15, entity.getZ(), 22, 0.4, 0.15, 0.4, 0.12);
			server.playSound(null, entity.blockPosition(), ClimateSounds.LEAF_PILE_CUSHION, SoundSource.BLOCKS, 1, 0.85F);
		}
	}
}
