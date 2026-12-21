package dev.terraflux.fabric.ecology;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.LeafCycleModel;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.block.LeafPileBlock;
import dev.terraflux.fabric.data.DormantFoliageData;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.LinkedHashMap;

/** One loaded chunk per tick, rotating through players and their 5x5 neighborhoods. */
public final class FoliageSimulation {
	private static final int SCAN_LIMIT = 2048;
	private static final int TEMPERATURE_LIMIT = 64;
	private static final int SHED_LIMIT = 6;
	private static final int DRIFT_LIMIT = 4;
	private static final int REGROW_LIMIT = 12;
	private static final int LOG_RADIUS = LeavesBlock.DECAY_DISTANCE - 1;
	private static final int WIDTH = 5;

	private final LinkedHashMap<Long, Integer> cursors = new LinkedHashMap<>();
	private int playerIndex;
	private int offset = WIDTH * WIDTH / 2;

	public void reset() {
		cursors.clear();
		playerIndex = 0;
		offset = WIDTH * WIDTH / 2;
	}

	public void tick(ServerLevel level, TerraFluxConfig config) {
		var players = level.players();
		if (players.isEmpty()) return;
		if (playerIndex >= players.size()) playerIndex = 0;
		ChunkPos center = players.get(playerIndex++).chunkPosition();
		int x = center.x + offset % WIDTH - WIDTH / 2;
		int z = center.z + offset / WIDTH - WIDTH / 2;
		if (playerIndex == players.size()) {
			playerIndex = 0;
			offset = (offset + 1) % (WIDTH * WIDTH);
		}
		LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
		if (chunk == null) return;
		// Require a loaded border for log search, neighbor updates, biome sampling and drift.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return;
			}
		}

		TerraFluxWorldData climate = TerraFluxWorldData.get(level);
		double year = climate.getSeasonSnapshot(level, config).yearProgress();
		DormantFoliageData data = DormantFoliageData.get(level);
		long key = chunk.getPos().toLong();
		if (!LeafCycleModel.cooling(year)) regrow(level, key, data, year, config);
		scan(level, chunk, data, year, config, climate.getWindState(level));
	}

	private void scan(ServerLevel level, LevelChunk chunk, DormantFoliageData data,
					  double year, TerraFluxConfig config, WindState wind) {
		long key = chunk.getPos().toLong();
		int end = chunk.getSectionsCount() * 4096;
		int cursor = Math.min(cursors.getOrDefault(key, end), end) - 1;
		int scans = 0;
		int temperatures = 0;
		int sheds = 0;
		int drifts = 0;
		boolean cooling = LeafCycleModel.cooling(year) && !data.full();
		scan: while (cursor >= 0 && scans < SCAN_LIMIT) {
			int index = cursor >> 12;
			LevelChunkSection section = chunk.getSection(index);
			if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(LeafPileBlock.INSTANCE) || cooling && natural(s))) {
				cursor = (index << 12) - 1;
				continue;
			}
			while (cursor >= (index << 12) && scans < SCAN_LIMIT) {
				int x = cursor & 15;
				int z = (cursor >> 4) & 15;
				int y = cursor >> 8;
				cursor--;
				scans++;
				BlockState state = section.getBlockState(x, y & 15, z);
				if (state.is(LeafPileBlock.INSTANCE)) {
					LeafPiles.drift(level, chunk.getPos().getBlockAt(x, level.getMinBuildHeight() + y, z), state, wind);
					if (++drifts == DRIFT_LIMIT) break scan;
				} else if (cooling && natural(state) && !data.full()
						&& state.getValue(LeavesBlock.DISTANCE) < LeavesBlock.DECAY_DISTANCE) {
					BlockPos pos = chunk.getPos().getBlockAt(x, level.getMinBuildHeight() + y, z);
					if (LeafCycleModel.shouldShed(temperature(level, pos, year, config), year)
							&& !supportsLeaves(level, pos, state)) {
						shed(level, pos, state, data);
						if (++sheds == SHED_LIMIT) break scan;
					}
					if (++temperatures == TEMPERATURE_LIMIT) break scan;
				}
			}
		}
		if (cursor < 0) cursors.remove(key);
		else cursors.putLast(key, cursor + 1);
		if (cursors.size() > 512) cursors.pollFirstEntry();
	}

	private static boolean natural(BlockState state) {
		return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)
				&& FoliageTags.deciduous(state);
	}

	private static double temperature(ServerLevel level, BlockPos pos, double year, TerraFluxConfig config) {
		return TemperatureModel.evaluate(level.getBiome(pos).value().getBaseTemperature(), year,
				pos.getY(), level.getSeaLevel(), level.isRaining(), 0, config).total();
	}

	private static boolean supportsLeaves(ServerLevel level, BlockPos pos, BlockState state) {
		// Shed from the outside inward so vanilla decay cannot consume the rest of the crown.
		for (Direction direction : Direction.values()) {
			BlockState neighbor = level.getBlockState(pos.relative(direction));
			if (natural(neighbor) && neighbor.getValue(LeavesBlock.DISTANCE) > state.getValue(LeavesBlock.DISTANCE)) {
				return true;
			}
		}
		return false;
	}

	private static void shed(ServerLevel level, BlockPos pos, BlockState state, DormantFoliageData data) {
		BlockPos anchor = nearestLog(level, pos);
		if (!level.removeBlock(pos, false)) return;
		if (anchor != null) {
			data.store(new DormantFoliageData.Leaf(pos.asLong(), BuiltInRegistries.BLOCK.getKey(state.getBlock()), anchor.asLong()));
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, state),
				pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 5, 0.35, 0.12, 0.35, 0.02);
		if (level.random.nextBoolean()) LeafPiles.drop(level, pos);
	}

	private static BlockPos nearestLog(ServerLevel level, BlockPos pos) {
		// Vanilla leaf distance uses Manhattan shells. Radius six visits at most 377 positions.
		for (BlockPos candidate : BlockPos.withinManhattan(pos, LOG_RADIUS, LOG_RADIUS, LOG_RADIUS)) {
			if (pos.distManhattan(candidate) > LOG_RADIUS) break;
			if (level.getBlockState(candidate).is(BlockTags.LOGS)) return candidate.immutable();
		}
		return null;
	}

	private static void regrow(ServerLevel level, long key, DormantFoliageData data, double year, TerraFluxConfig config) {
		int attempts = Math.min(REGROW_LIMIT, data.count(key));
		for (int i = 0; i < attempts; i++) {
			DormantFoliageData.Leaf leaf = data.next(key);
			BlockPos pos = BlockPos.of(leaf.pos());
			if (!LeafCycleModel.shouldRegrow(temperature(level, pos, year, config), year)) continue;
			BlockPos anchor = BlockPos.of(leaf.anchorLogPos());
			BlockState target = level.getBlockState(pos);
			BlockState restored = BuiltInRegistries.BLOCK.get(leaf.blockId()).defaultBlockState();
			if (pos.distManhattan(anchor) > LOG_RADIUS || !level.getBlockState(anchor).is(BlockTags.LOGS)
					|| !natural(restored) || !(target.isAir() || target.is(Blocks.SNOW) || target.is(LeafPileBlock.INSTANCE))) {
				data.remove(key, leaf.pos());
				continue;
			}
			// Wait for an adjacent log or live leaf. A default distance of 7 would decay immediately.
			int distance = LeavesBlock.DECAY_DISTANCE;
			for (Direction direction : Direction.values()) {
				BlockState neighbor = level.getBlockState(pos.relative(direction));
				distance = Math.min(distance, 1 + LeavesBlock.getOptionalDistanceAt(neighbor).orElse(distance));
			}
			if (distance < LeavesBlock.DECAY_DISTANCE
					&& level.setBlockAndUpdate(pos, restored.setValue(LeavesBlock.DISTANCE, distance))) {
				data.remove(key, leaf.pos());
			}
		}
	}
}
