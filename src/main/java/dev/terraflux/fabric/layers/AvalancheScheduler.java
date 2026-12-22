package dev.terraflux.fabric.layers;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.layers.AvalancheRule;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.layers.SnowColumns.Column;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

import java.util.LinkedHashMap;

/** Server-thread only. Queue keys omit Y so a changing surface cannot enqueue duplicate work. */
public final class AvalancheScheduler {
	private static final int CAPACITY = 8192;
	private static final TagKey<Block> STOPPERS = TagKey.create(Registries.BLOCK,
			ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, "avalanche_stoppers"));
	private final LinkedHashMap<BlockPos, Boolean> pending = new LinkedHashMap<>();
	private final RoofPhysics roofs = new RoofPhysics();
	private long nextRumble;

	public void reset() {
		pending.clear();
		roofs.reset();
		nextRumble = 0;
	}

	public int size() {
		return pending.size();
	}

	void enqueueAround(BlockPos pos) {
		BlockPos key = pos.atY(0);
		enqueue(key, false);
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			if (pending.size() >= CAPACITY) break;
			enqueue(key.relative(direction), false);
		}
	}

	void enqueue(BlockPos pos, boolean disturbed) {
		BlockPos key = pos.atY(0).immutable();
		if (pending.size() < CAPACITY || pending.containsKey(key)) {
			pending.merge(key, disturbed, Boolean::logicalOr);
		}
	}

	void tick(ServerLevel level, TerraFluxConfig config) {
		// Even an unloaded or stable entry costs one slot. Each check can transfer at most once.
		for (int i = 0; i < config.avalancheBudgetPerTick && !pending.isEmpty(); i++) {
			var entry = pending.pollFirstEntry();
			BlockPos key = entry.getKey();
			if (!LocalClimate.loaded(level, key)) continue;
			Column upper = SnowColumns.surface(level, key);
			if (upper.layers() == 0 || roofs.check(level, upper, config, this)) continue;
			var ground = level.getBlockState(upper.ground());
			if (RoofPhysics.stairs(ground) || RoofPhysics.flatWood(ground)
					|| !entry.getValue() && upper.layers() < AvalancheRule.OVERLOAD
					|| stopped(level, upper, upper.layers())) continue;
			Column target = null;
			int amount = 0;
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos neighbor = key.relative(direction);
				if (!LocalClimate.loaded(level, neighbor)) continue;
				Column lower = SnowColumns.surface(level, neighbor);
				int drop = upper.ground().getY() - lower.ground().getY();
				int release = AvalancheRule.release(upper.layers(), lower.layers(), drop,
						config.avalancheDiffThreshold, entry.getValue(), false);
				if (release == 0 || !lower.canHold(level, lower.layers() + release)
						|| stopped(level, lower, lower.layers() + release)) continue;
				if (target != null && surfaceHeight(lower) >= surfaceHeight(target)) continue;
				target = lower;
				amount = release;
			}
			if (target == null || !upper.transfer(level, target, amount)) continue;
			// Each move lowers the mass's ground elevation. Reconsider the remaining slab
			// against the new heights so successive releases fan into other low neighbors.
			enqueue(target.ground(), true);
			if (upper.layers() - amount >= AvalancheRule.MIN_SLAB) enqueue(upper.ground(), true);
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos neighbor = upper.ground().relative(direction);
				if (!LocalClimate.loaded(level, neighbor)) continue;
				Column side = SnowColumns.surface(level, neighbor);
				if (side.ground().getY() > upper.ground().getY() && side.layers() >= AvalancheRule.MIN_SLAB) {
					enqueue(side.ground(), true);
				}
			}
			effects(level, upper, target, amount);
		}
	}

	private static int surfaceHeight(Column column) {
		return 8 * column.ground().getY() + column.layers();
	}

	private static boolean stopped(ServerLevel level, Column column, int layers) {
		BlockPos base = column.ground();
		// Include the arriving layer even when it would start a new cap above a full block.
		var support = level.getBlockState(base);
		if (support.is(STOPPERS) || support.is(BlockTags.LEAVES)) return true;
		int height = Math.ceilDiv(layers, 8);
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-1, 1, -1), base.offset(1, height, 1))) {
			if (level.getBlockState(pos).is(STOPPERS)) return true;
		}
		return false;
	}

	private void effects(ServerLevel level, Column upper, Column target, int amount) {
		BlockPos pos = target.ground().above(Math.ceilDiv(target.layers() + amount, 8));
		BlockPos delta = target.ground().subtract(upper.ground());
		AABB zone = new AABB(target.ground().above()).expandTowards(0, 3, 0).inflate(0.35);
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, zone, e -> !e.isSpectator())) {
			entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.4, 1, 0.4));
			entity.push(0.32 * delta.getX(), -0.08, 0.32 * delta.getZ());
			entity.hurtMarked = true;
		}
		level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
				3, 0.3, 0.15, 0.3, 0.04);
		if (level.getGameTime() >= nextRumble) {
			nextRumble = level.getGameTime() + 20;
			level.playSound(null, pos, SoundEvents.GOAT_RAM_IMPACT, SoundSource.BLOCKS, 0.9F, 0.5F);
		}
	}
}
