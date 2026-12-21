package dev.terraflux.fabric.layers;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.layers.LayerDriftRule;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.thermal.SunShadowModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.block.LeafPileBlock;
import dev.terraflux.fabric.data.ChunkClimateData;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.hydrology.IceCycle;
import dev.terraflux.fabric.layers.SnowColumns.Column;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.LinkedHashMap;

public final class WinterSimulation {
	private static final int SAMPLES_PER_TICK = 24;
	private final AvalancheScheduler avalanches = new AvalancheScheduler();
	private final LinkedHashMap<ChunkPos, Integer> catchUp = new LinkedHashMap<>();
	private int playerIndex;

	public void reset() {
		avalanches.reset();
		catchUp.clear();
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
		var season = climate.getSeasonSnapshot(level, config);
		double year = season.yearProgress();
		long time = climate.climateTime(level);
		ChunkClimateData data = ChunkClimateData.get(level);
		catchUp(level, config, season.season(), year);
		WindState wind = climate.getWindState(level);
		if (level.isRaining() && wind.speed() > config.blizzardWindThreshold) {
			for (ServerPlayer player : players) {
				if (exposed(player, config)) freeze(player);
			}
		}
		if (playerIndex >= players.size()) playerIndex = 0;
		BlockPos center = players.get(playerIndex++).blockPosition();
		int radius = Math.clamp(level.getServer().getPlayerList().getSimulationDistance() * 14, 48, 96);
		for (int i = 0; i < SAMPLES_PER_TICK; i++) {
			int dx, dz;
			do {
				dx = level.random.nextIntBetweenInclusive(-radius, radius);
				dz = level.random.nextIntBetweenInclusive(-radius, radius);
			} while (dx * dx + dz * dz > radius * radius);
			BlockPos pos = center.offset(dx, 0, dz);
			if (!LocalClimate.loaded(level, pos)) continue;
			ChunkPos chunk = new ChunkPos(pos);
			if (catchUp.size() < 256 && data.visit(chunk.toLong(), time, config.ticksPerSeason())) {
				catchUp.putIfAbsent(chunk, 0);
			}
			Column snow = SnowColumns.surface(level, pos);
			// Look beneath legacy alpha.1 meltwater until it disappears.
			for (int depth = 0; depth < 4 && snow.layers() == 0
					&& level.getBlockState(snow.ground()).is(ClimateBlocks.MELTWATER); depth++) {
				snow = SnowColumns.fromTop(level, snow.ground().below());
			}
			BlockState ground = level.getBlockState(snow.ground());
			if (snow.layers() == 0 && (ground.is(Blocks.WATER) || ground.is(ClimateBlocks.THIN_ICE)
					|| ground.is(ClimateBlocks.THICK_ICE))) {
				IceCycle.sample(level, snow.ground(), ground, LocalClimate.temperature(level, snow.ground().above(),
						year, config), season.season() == Season.SUMMER);
				continue;
			}
			if (snow.layers() == 0 && !level.isRaining()) continue;
			if (snow.layers() > 0 && melt(level, snow, year, season.season(), config)) continue;
			// Recheck existing roof loads after chunk reloads or manual snow placement, even in calm weather.
			if (snow.layers() > 0 && RoofPhysics.needsCheck(level.getBlockState(snow.ground()), snow.layers(), config)) {
				avalanches.enqueueAround(pos);
			}
			if (!TemperatureModel.isFreezing(LocalClimate.temperature(level, snow.ground().above(), year, config))) continue;
			if (level.isRaining() && level.random.nextInt(3) == 0
					&& level.getBiome(snow.top()).value().hasPrecipitation() && snow.addLayer(level)) {
				avalanches.enqueueAround(pos);
			} else if (snow.layers() > 0) {
				drift(level, snow, wind);
			}
		}
		avalanches.tick(level, config);
	}

	private static boolean melt(ServerLevel level, Column snow, double year,
								Season season, TerraFluxConfig config) {
		BlockPos top = snow.top();
		boolean heat = SnowColumns.heated(level, top);
		if (!heat) {
			double ambient = LocalClimate.ambient(level, top, year, config);
			boolean spring = season == Season.SPRING;
			if (ambient < (spring ? 0.05 : 0.15)) return false;
			boolean sun = LocalClimate.directSunlight(level, top.above());
			if (level.random.nextDouble() >= SunShadowModel.meltChance(ambient, spring, sun)) return false;
		}
		if (!snow.canHold(level, snow.layers() - 1)) return false;
		snow.write(level, snow.layers() - 1);
		if (heat) {
			SnowColumns.vapor(level, top);
		} else if (season == Season.SPRING) {
			TerraFluxMod.WATER.meltLayer(level, snow.ground().above(), snow.layers() == 1, config.snowToMeltwaterRatio);
		}
		return true;
	}

	/** Amortize missed seasonal transitions across 32 ticks per chunk, away from chunk loading. */
	private void catchUp(ServerLevel level, TerraFluxConfig config, Season season, double year) {
		if (catchUp.isEmpty()) return;
		var entry = catchUp.pollFirstEntry();
		ChunkPos chunk = entry.getKey();
		if (!LocalClimate.loaded(level, chunk.getWorldPosition())) return;
		int start = entry.getValue();
		for (int i = start; i < start + 8; i++) {
			Column column = SnowColumns.surface(level, chunk.getBlockAt(i & 15, 0, i >> 4));
			BlockPos pos = column.top();
			BlockState state = level.getBlockState(pos);
			double temp = LocalClimate.temperature(level, pos, year, config);
			if (TemperatureModel.isFreezing(temp)) continue;
			if (state.is(LeafPileBlock.INSTANCE)) LeafPileBlock.decompose(level, pos, state, temp, year, true);
			else if (state.is(ClimateBlocks.CHARRED_GROUND)) level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
			else if (season == Season.SUMMER) {
				if (column.layers() > 0 && column.canHold(level, 0)) column.write(level, 0);
				else if (state.is(ClimateBlocks.THIN_ICE) || state.is(ClimateBlocks.THICK_ICE)) {
					level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
				}
			}
		}
		if (start + 8 < 256) catchUp.putLast(chunk, start + 8);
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
			if (!LocalClimate.loaded(level, next) || blocked(level, next) || dx != 0 && dz != 0 && blocked(level, base.offset(dx, 0, 0))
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
