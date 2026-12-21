package dev.terraflux.fabric.layers;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.layers.LayerDriftRule;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.layers.SnowColumns.Column;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public final class WinterSimulation {
	private static final int SAMPLES_PER_TICK = 12;
	private static final int SAMPLE_RADIUS = 40;
	private final AvalancheScheduler avalanches = new AvalancheScheduler();
	private int playerIndex;

	public void reset() {
		avalanches.reset();
		playerIndex = 0;
	}

	public int queued() {
		return avalanches.size();
	}

	public void tick(ServerLevel level, TerraFluxConfig config) {
		var players = level.players();
		if (players.isEmpty()) {
			avalanches.tick(level, config);
			return;
		}
		TerraFluxWorldData climate = TerraFluxWorldData.get(level);
		double year = climate.getSeasonSnapshot(level, config).yearProgress();
		WindState wind = climate.getWindState(level);
		if (level.isRaining() && wind.speed() > config.blizzardWindThreshold) {
			for (ServerPlayer player : players) {
				if (exposed(player, config)) freeze(player);
			}
		}
		if (playerIndex >= players.size()) playerIndex = 0;
		BlockPos center = players.get(playerIndex++).blockPosition();
		for (int i = 0; i < SAMPLES_PER_TICK; i++) {
			BlockPos pos = center.offset(level.random.nextIntBetweenInclusive(-SAMPLE_RADIUS, SAMPLE_RADIUS),
					0, level.random.nextIntBetweenInclusive(-SAMPLE_RADIUS, SAMPLE_RADIUS));
			if (!LocalClimate.loaded(level, pos)) continue;
			// WORLD_SURFACE includes roofs, foliage and even a single layer of snow.
			Column snow = SnowColumns.surface(level, pos);
			if (snow.layers() == 0 && !level.isRaining()) continue;
			// Recheck existing roof loads after chunk reloads or manual snow placement, even in calm weather.
			if (snow.layers() > 0 && RoofPhysics.needsCheck(level.getBlockState(snow.ground()), snow.layers(), config)) {
				avalanches.enqueueAround(pos);
			}
			if (!TemperatureModel.isFreezing(LocalClimate.temperature(level, snow.ground().above(), year, config))) continue;
			if (level.isRaining() && level.random.nextInt(3) == 0 && snow.addLayer(level)) {
				avalanches.enqueueAround(pos);
			} else if (snow.layers() > 0) {
				drift(level, snow, wind);
			}
		}
		avalanches.tick(level, config);
	}

	private void drift(ServerLevel level, Column snow, WindState wind) {
		if (RoofPhysics.stairs(level.getBlockState(snow.ground()))) return;
		LayerDriftRule.Step step = LayerDriftRule.downwind(wind);
		int dx = step.dx();
		int dz = step.dz();
		BlockPos base = snow.ground().above();
		// Shelter immediately behind a wall retains snow. Closed diagonal corners cannot leak.
		boolean sheltered = blocked(level, base.offset(-dx, 0, -dz));
		if (!LayerDriftRule.shouldDrift(wind, level.random.nextDouble(), sheltered)) return;
		Column target = snow;
		for (int distance = 0; distance < 5; distance++) {
			BlockPos next = base.offset(dx, 0, dz);
			if (blocked(level, next) || dx != 0 && dz != 0 && blocked(level, base.offset(dx, 0, 0))
					&& blocked(level, base.offset(0, 0, dz))) break;
			Column candidate = SnowColumns.surface(level, next);
			if (candidate.ground().getY() > target.ground().getY()
					|| !candidate.canHold(level, candidate.layers() + 1)) break;
			target = candidate;
			if (target.ground().getY() < snow.ground().getY()) break;
			base = next;
		}
		if (target != snow && snow.transfer(level, target, 1)) {
			avalanches.enqueueAround(target.ground());
			avalanches.enqueueAround(snow.ground());
		}
	}

	private static boolean blocked(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !state.isAir() && !SnowColumns.isSnow(state);
	}

	public void snowball(ServerLevel level, BlockPos hit) {
		if (!LocalClimate.loaded(level, hit) || hitSnow(level, hit)) return;
		for (Direction direction : Direction.values()) {
			if (hitSnow(level, hit.relative(direction))) return;
		}
	}

	private boolean hitSnow(ServerLevel level, BlockPos pos) {
		if (!SnowColumns.isSnow(level.getBlockState(pos))) return false;
		BlockPos top = pos;
		for (int i = 0; i < 2 && SnowColumns.isSnow(level.getBlockState(top.above())); i++) top = top.above();
		Column snow = SnowColumns.fromTop(level, top);
		snow.addLayer(level);
		avalanches.enqueueAround(pos);
		return true;
	}

	public static boolean exposed(ServerPlayer player, TerraFluxConfig config) {
		ServerLevel level = player.serverLevel();
		if (level.dimension() != Level.OVERWORLD || player.isCreative() || player.isSpectator() || !player.isAlive()) return false;
		BlockPos pos = player.blockPosition();
		return LocalClimate.blizzard(level, pos, config) > 0
				&& level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= player.getEyeY();
	}

	private static void freeze(ServerPlayer player) {
		// Vanilla already handles powder snow. Otherwise it thaws two ticks before this end-of-tick pass.
		if (player.isInPowderSnow || !player.canFreeze()) return;
		player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze(), player.getTicksFrozen() + 3));
		if (player.isFullyFrozen() && player.tickCount % 40 == 0) {
			player.hurt(player.damageSources().freeze(), 1);
		}
	}
}
