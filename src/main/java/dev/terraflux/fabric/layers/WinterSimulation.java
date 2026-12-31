package dev.terraflux.fabric.layers;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.layers.AvalancheRule;
import dev.terraflux.core.layers.LayerDriftRule;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.thermal.SunShadowModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.SurvivalNotices;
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
import net.minecraft.tags.BlockTags;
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
	private final LinkedHashMap<ChunkPos, Long> freshCharred = new LinkedHashMap<>();
	private int playerIndex;

	public void reset() {
		avalanches.reset();
		catchUp.clear();
		freshCharred.clear();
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
		long time = climate.climateTime(level);
		ChunkClimateData data = ChunkClimateData.get(level);
		catchUp(level, config, season);
		WindState wind = climate.getWindState(level);
		boolean storm = level.isRaining() && wind.speed() > config.blizzardWindThreshold;
		for (ServerPlayer player : players) {
			boolean blizzard = storm && localBlizzard(player, config);
			boolean danger = blizzard && openSky(player) && player.canFreeze();
			SurvivalNotices.tick(player, config, blizzard, danger);
			if (danger) freeze(player);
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
			visitChunk(data, new ChunkPos(pos), time, config);
			sampleColumn(level, pos, season, config, wind);
		}
		avalanches.tick(level, config);
	}

	/** Sample one column in an already loaded neighborhood. */
	public void sampleColumn(ServerLevel level, BlockPos pos, SeasonClock.Snapshot season, TerraFluxConfig config, WindState wind) {
		Column snow = SnowColumns.surface(level, pos);
		// Look beneath legacy alpha.1 meltwater until it disappears.
		for (int depth = 0; depth < 4 && snow.layers() == 0
				&& level.getBlockState(snow.ground()).is(ClimateBlocks.MELTWATER); depth++) {
			snow = SnowColumns.fromTop(level, snow.ground().below());
		}
		Column shaded = beneathCover(level, snow);
		if (shaded != null) sample(level, shaded, season.yearProgress(), season.season(), config, wind, true);
		sample(level, snow, season.yearProgress(), season.season(), config, wind, false);
	}

	private static Column beneathCover(ServerLevel level, Column surface) {
		BlockPos cover = surface.ground();
		boolean canopy = level.getBlockState(cover).is(BlockTags.LEAVES);
		BlockPos pos = cover.below();
		if (canopy) {
			// A snow-covered crown can itself be motion blocking. Look through that crown too.
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cover.getX(), cover.getZ());
			pos = pos.atY(Math.min(y, pos.getY()));
		}
		int limit = canopy ? 48 : 32;
		boolean gap = false;
		for (int i = 0; i < limit && !level.isOutsideBuildHeight(pos); i++, pos = pos.below()) {
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || canopy && state.is(BlockTags.LEAVES)) {
				gap = true;
				continue;
			}
			if (canopy || state.is(LeafPileBlock.INSTANCE) || ClimateBlocks.isSeasonalIce(state)
					|| SnowColumns.seasonal(level, pos)) return SnowColumns.fromTop(level, pos);
			// The surface counts toward the three-block roof. Never skip a floor after air.
			if (gap || i + 1 >= 3) return null;
		}
		return null;
	}

	private void sample(ServerLevel level, Column snow, double year, Season season, TerraFluxConfig config,
						WindState wind, boolean shaded) {
		BlockPos pos = snow.ground();
		BlockState ground = level.getBlockState(pos);
		if (ground.is(Blocks.WATER) || ClimateBlocks.isSeasonalIce(ground)) {
			if (snow.layers() > 0 && snow.canHold(level, 0)) snow.write(level, 0);
			IceCycle.sample(level, pos, ground, LocalClimate.temperature(level, pos.above(), year, config),
					season == Season.SUMMER);
			return;
		}
		if (snow.layers() > 0 && melt(level, snow, year, season, config)) return;
		if (snow.layers() == 0 && ground.is(LeafPileBlock.INSTANCE)
				&& LeafPileBlock.decompose(level, pos, ground, LocalClimate.temperature(level, pos, year, config), year, false)) return;
		if (shaded) return;
		boolean roof = RoofPhysics.flatWood(ground);
		if (snow.layers() > 0 && RoofPhysics.needsCheck(ground, snow.layers(), config)) {
			avalanches.enqueue(pos, false);
		}
		if (snow.layers() == 0 && !level.isRaining()) return;
		if (!TemperatureModel.isFreezing(LocalClimate.temperature(level, pos.above(), year, config))) return;
		if (level.isRaining() && level.getBiome(snow.top()).value().hasPrecipitation()) {
			if (ground.is(LeafPileBlock.INSTANCE) && snow.layers() == 0 && ground.getValue(LeafPileBlock.LAYERS) < 8) {
				BlockState fresh = Blocks.SNOW.defaultBlockState();
				if (!SnowColumns.heated(level, pos) && fresh.canSurvive(level, pos)) level.setBlockAndUpdate(pos, fresh);
				return;
			}
			// Normal terrain fills to one block. Slopes can overload, and drifts have extra headroom.
			if (snow.layers() < snowfallLimit(level, snow, ground, config) && snow.addLayer(level)) {
				snow = new Column(pos, snow.layers() + 1);
				if (roof || snow.layers() >= AvalancheRule.OVERLOAD) avalanches.enqueue(pos, false);
			}
		}
		if (LayerDriftRule.driftSnow(wind, snow.layers(), roof, level.random.nextDouble())) {
			drift(level, snow, wind);
		}
	}

	private static int snowfallLimit(ServerLevel level, Column snow, BlockState ground, TerraFluxConfig config) {
		if (RoofPhysics.flatWood(ground)) return Math.max(8, config.flatRoofBreakLayers);
		if (snow.layers() < 8 || ground.is(BlockTags.LEAVES) || ground.is(LeafPileBlock.INSTANCE)) return 8;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			Column side = SnowColumns.landing(level, snow.ground().relative(direction));
			if (side.ground().getY() < snow.ground().getY()) return AvalancheRule.OVERLOAD;
		}
		return 8;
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
		if (!snow.canHold(level, snow.layers() - 1) || !snow.write(level, snow.layers() - 1)) return false;
		if (heat) {
			SnowColumns.vapor(level, top);
		} else {
			TerraFluxMod.WATER.meltLayer(level, snow.ground().above(), snow.layers() == 1, config.snowToMeltwaterRatio);
		}
		return true;
	}

	public void markFreshCharred(ServerLevel level, BlockPos pos) {
		freshCharred.putLast(new ChunkPos(pos), TerraFluxWorldData.get(level).climateTime(level));
		if (freshCharred.size() > 4096) freshCharred.pollFirstEntry();
	}

	public void visitChunk(ChunkClimateData data, ChunkPos chunk, long time, TerraFluxConfig config) {
		if (catchUp.size() < 256 && data.visit(chunk.toLong(), time, config.ticksPerSeason())) {
			catchUp.putIfAbsent(chunk, 0);
		}
	}

	/** Amortize missed seasonal transitions across 32 ticks per chunk, away from chunk loading. */
	public void catchUp(ServerLevel level, TerraFluxConfig config, SeasonClock.Snapshot snapshot) {
		if (catchUp.isEmpty()) return;
		var entry = catchUp.pollFirstEntry();
		ChunkPos chunk = entry.getKey();
		if (!LocalClimate.loaded(level, chunk.getWorldPosition())) return;
		// A stale simulation timestamp says nothing about the age of a fire in this chunk.
		Long burned = freshCharred.get(chunk);
		if (burned != null && Math.abs(TerraFluxWorldData.get(level).climateTime(level) - burned) >= config.ticksPerSeason() / 2) {
			freshCharred.remove(chunk);
			burned = null;
		}
		boolean recoverCharred = snapshot.season() != Season.SUMMER && burned == null;
		int start = entry.getValue();
		for (int i = start; i < start + 8; i++) {
			Column column = SnowColumns.surface(level, chunk.getBlockAt(i & 15, 0, i >> 4));
			Column shaded = beneathCover(level, column);
			if (shaded != null) catchUpColumn(level, shaded, config, snapshot, recoverCharred);
			catchUpColumn(level, column, config, snapshot, recoverCharred);
		}
		if (start + 8 < 256) catchUp.putLast(chunk, start + 8);
	}

	private static void catchUpColumn(ServerLevel level, Column column, TerraFluxConfig config,
									  SeasonClock.Snapshot snapshot, boolean recoverCharred) {
		Season season = snapshot.season();
		double year = snapshot.yearProgress();
		BlockPos pos = column.top();
		BlockState state = level.getBlockState(pos);
		double temp = LocalClimate.temperature(level, pos, year, config);
		if (TemperatureModel.isFreezing(temp)) return;
		if (state.is(LeafPileBlock.INSTANCE)) LeafPileBlock.decompose(level, pos, state, temp, year, true);
		else if (state.is(ClimateBlocks.CHARRED_GROUND)) {
			if (recoverCharred && !level.getBlockState(pos.above()).is(BlockTags.FIRE)) {
				level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
			}
		} else if (column.layers() > 0) {
			if (season == Season.SUMMER && column.canHold(level, 0)) column.write(level, 0);
			else melt(level, column, year, season, config);
		} else if (ClimateBlocks.isSeasonalIce(state)) {
			level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
		}
	}

	private void drift(ServerLevel level, Column snow, WindState wind) {
		LayerDriftRule.Step step = LayerDriftRule.downwind(wind);
		int dx = step.dx();
		int dz = step.dz();
		BlockPos base = snow.ground().above();
		// Shelter immediately behind a wall retains snow. Closed diagonal corners cannot leak.
		if (blocked(level, base.offset(-dx, 0, -dz))) return;
		Column target = snow;
		for (int distance = 0; distance < 2; distance++) {
			BlockPos next = base.offset(dx, 0, dz);
			if (!LocalClimate.loaded(level, next) || blocked(level, next) || dx != 0 && dz != 0 && blocked(level, base.offset(dx, 0, 0))
					&& blocked(level, base.offset(0, 0, dz))) break;
			Column candidate = SnowColumns.landing(level, next);
			base = next;
			if (candidate.ground().getY() != snow.ground().getY()) {
				// Cross taller plants, but never skip a ledge or a hole.
				BlockState cover = level.getBlockState(next);
				if (!cover.is(Blocks.TALL_GRASS) && !cover.is(Blocks.LARGE_FERN) && !cover.is(BlockTags.FLOWERS)) return;
				target = snow;
				continue;
			}
			if (!candidate.canHold(level, candidate.layers() + 1)) return;
			target = candidate;
		}
		if (target == snow) return;
		BlockPos wall = base.offset(dx, 0, dz);
		// Each tier of drift needs a continuous windbreak up to that tier.
		for (int i = 0; i <= target.layers() / 8; i++) {
			if (!blocked(level, wall.above(i))) return;
		}
		if (snow.transfer(level, target, 1)) avalanches.enqueue(target.ground(), false);
	}

	private static boolean blocked(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !state.isAir() && !state.canBeReplaced() && !SnowColumns.groundCover(state)
				&& !state.is(Blocks.TALL_GRASS) && !state.is(Blocks.LARGE_FERN)
				&& !state.is(BlockTags.FLOWERS) && !SnowColumns.seasonal(level, pos);
	}

	public void snowball(ServerLevel level, BlockPos hit) {
		if (!LocalClimate.loaded(level, hit) || hitSnow(level, hit)) return;
		for (Direction direction : Direction.values()) {
			if (hitSnow(level, hit.relative(direction))) return;
		}
	}

	private boolean hitSnow(ServerLevel level, BlockPos pos) {
		if (!LocalClimate.loaded(level, pos) || !SnowColumns.seasonal(level, pos)) return false;
		Column snow = SnowColumns.surface(level, pos);
		if (snow.layers() < AvalancheRule.MIN_SLAB || pos.getY() <= snow.ground().getY()
				|| pos.getY() > snow.top().getY()) return false;
		avalanches.enqueue(pos, true);
		return true;
	}

	public static boolean exposed(ServerPlayer player, TerraFluxConfig config) {
		return localBlizzard(player, config) && openSky(player);
	}

	private static boolean localBlizzard(ServerPlayer player, TerraFluxConfig config) {
		ServerLevel level = player.serverLevel();
		if (level.dimension() != Level.OVERWORLD || player.isCreative() || player.isSpectator() || !player.isAlive()) return false;
		return LocalClimate.blizzard(level, player.blockPosition(), config) > 0;
	}

	private static boolean openSky(ServerPlayer player) {
		BlockPos pos = player.blockPosition();
		return player.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= player.getEyeY();
	}

	private static void freeze(ServerPlayer player) {
		// Vanilla already handles powder snow. Otherwise it thaws two ticks before this end-of-tick pass.
		if (player.isInPowderSnow) return;
		player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze(), player.getTicksFrozen() + 3));
		if (player.isFullyFrozen() && player.tickCount % 40 == 0) {
			player.hurt(player.damageSources().freeze(), 1);
		}
	}
}
