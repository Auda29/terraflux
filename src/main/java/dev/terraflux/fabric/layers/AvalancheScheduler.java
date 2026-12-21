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
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.LinkedHashSet;

/** Server-thread only. Queue keys omit Y so a changing surface cannot enqueue duplicate work. */
public final class AvalancheScheduler {
	private static final int CAPACITY = 8192;
	private static final TagKey<Block> STOPPERS = TagKey.create(Registries.BLOCK,
			ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, "avalanche_stoppers"));
	private final LinkedHashSet<BlockPos> pending = new LinkedHashSet<>();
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
		if (pending.size() < CAPACITY) pending.add(key);
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			if (pending.size() >= CAPACITY) break;
			pending.add(key.relative(direction));
		}
	}

	void tick(ServerLevel level, TerraFluxConfig config) {
		// Even an unloaded or stable entry costs one slot. Each check can transfer at most once.
		for (int i = 0; i < config.avalancheBudgetPerTick && !pending.isEmpty(); i++) {
			BlockPos key = pending.removeFirst();
			if (!LocalClimate.loaded(level, key)) continue;
			Column upper = SnowColumns.surface(level, key);
			if (upper.layers() == 0 || roofs.check(level, upper, config, this)) continue;
			if (RoofPhysics.stairs(level.getBlockState(upper.ground())) || stopped(level, upper, upper.layers())) continue;
			Column target = null;
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				Column lower = SnowColumns.surface(level, key.relative(direction));
				if (!AvalancheRule.canTransfer(upper.layers(), lower.layers(), upper.ground().getY(),
						lower.ground().getY(), config.avalancheDiffThreshold, false)) continue;
				if (target != null && lower.ground().getY() >= target.ground().getY()) continue;
				if (!lower.canHold(level, lower.layers() + 1) || stopped(level, lower, lower.layers() + 1)) continue;
				target = lower;
			}
			if (target == null || !upper.transfer(level, target, 1)) continue;
			enqueueAround(target.ground());
			enqueueAround(upper.ground());
			if (target.ground().getY() < upper.ground().getY()) effects(level, target.top());
		}
	}

	private static boolean stopped(ServerLevel level, Column column, int layers) {
		BlockPos base = column.ground();
		// Include the arriving layer even when it would start a new cap above a full block.
		if (level.getBlockState(base).is(STOPPERS)) return true;
		int height = Math.ceilDiv(layers, 8);
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-1, 1, -1), base.offset(1, height, 1))) {
			if (level.getBlockState(pos).is(STOPPERS)) return true;
		}
		return false;
	}

	private void effects(ServerLevel level, BlockPos pos) {
		level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
				3, 0.3, 0.15, 0.3, 0.04);
		if (level.getGameTime() >= nextRumble) {
			nextRumble = level.getGameTime() + 20;
			level.playSound(null, pos, SoundEvents.GOAT_RAM_IMPACT, SoundSource.BLOCKS, 0.9F, 0.5F);
		}
	}
}
