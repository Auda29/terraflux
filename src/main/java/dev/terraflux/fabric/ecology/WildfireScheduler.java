package dev.terraflux.fabric.ecology;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.FireWindRule;
import dev.terraflux.core.season.Season;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.LinkedHashMap;

public final class WildfireScheduler {
	private final LinkedHashMap<BlockPos, Long> pending = new LinkedHashMap<>();

	public void reset() {
		pending.clear();
	}

	private static boolean enabled(ServerLevel level) {
		return level.dimension() == Level.OVERWORLD && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
	}

	public void enqueue(ServerLevel level, BlockPos pos) {
		if (enabled(level) && pending.size() < 4096) pending.putIfAbsent(pos.immutable(), level.getGameTime() + 8);
	}

	public static boolean dryStorm(ServerLevel level, BlockPos ground) {
		if (!level.isThundering() || !enabled(level) || !LocalClimate.loaded(level, ground)) return false;
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		return dryStorm(level, ground, year, config);
	}

	private static boolean dryStorm(ServerLevel level, BlockPos ground, double year, TerraFluxConfig config) {
		return FireWindRule.dryStorm(level.isThundering(), year, LocalClimate.ambient(level, ground, year, config),
				Moisture.protectedColumn(level, ground, config.waterMoistureRadius));
	}

	private static boolean rainedOn(ServerLevel level, BlockPos pos, double year, TerraFluxConfig config) {
		return level.isRaining() && level.getBiome(pos).value().hasPrecipitation()
				&& level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) <= pos.getY()
				&& (!level.isThundering() || !dryStorm(level, pos.below(), year, config));
	}

	public static boolean protectedBank(ServerLevel level, BlockPos pos) {
		return protectedTarget(level, pos, false);
	}

	public static boolean protectedFromSpread(ServerLevel level, BlockPos pos) {
		return protectedTarget(level, pos, true);
	}

	private static boolean protectedTarget(ServerLevel level, BlockPos pos, boolean spread) {
		if (!enabled(level)) return false;
		var config = TerraFluxConfigManager.get();
		var season = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config);
		if (season.season() != Season.SUMMER) return false;
		return !LocalClimate.loaded(level, pos) || spread && rainedOn(level, pos.above(), season.yearProgress(), config)
				|| Moisture.protectedColumn(level, pos, config.waterMoistureRadius);
	}

	public void lightning(ServerLevel level, BlockPos pos) {
		if (!enabled(level) || !LocalClimate.loaded(level, pos)) return;
		var config = TerraFluxConfigManager.get();
		double year = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config).yearProgress();
		ignite(level, pos, year, config);
	}

	public void tick(ServerLevel level, TerraFluxConfig config) {
		if (pending.isEmpty()) return;
		var climate = TerraFluxWorldData.get(level);
		var season = climate.getSeasonSnapshot(level, config);
		if (!enabled(level) || season.season() != Season.SUMMER) {
			pending.clear();
			return;
		}
		double year = season.yearProgress();
		var wind = climate.getWindState(level);
		for (int i = 0; i < 12 && !pending.isEmpty(); i++) {
			if (pending.firstEntry().getValue() > level.getGameTime()) break;
			BlockPos pos = pending.pollFirstEntry().getKey();
			if (!LocalClimate.loaded(level, pos) || !level.getBlockState(pos).is(Blocks.FIRE)) continue;
			BlockPos ground = pos.below();
			if (rainedOn(level, pos, year, config)) {
				BlockState support = level.getBlockState(ground);
				if (!support.is(level.dimensionType().infiniburn())) level.removeBlock(pos, false);
				continue;
			}
			if (!dry(level, ground, year, config)) continue;
			if (soil(level.getBlockState(ground))) level.setBlockAndUpdate(ground, ClimateBlocks.CHARRED_GROUND.defaultBlockState());
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				if (level.random.nextDouble() >= FireWindRule.spreadChance(direction.getStepX(), direction.getStepZ(), wind)) continue;
				BlockPos next = pos.relative(direction);
				if (!LocalClimate.loaded(level, next)) continue;
				if (soil(level.getBlockState(next))) next = next.above();
				else if (level.isEmptyBlock(next) || vegetation(level.getBlockState(next))) {
					BlockState lower = level.getBlockState(next.below());
					if (lower.isAir() || vegetation(lower)) next = next.below();
				}
				ignite(level, next, year, config);
			}
		}
	}

	private static boolean dry(ServerLevel level, BlockPos ground, double year, TerraFluxConfig config) {
		// Fire's own light must not create drought where grass is still green.
		return FireWindRule.canIgnite(year, LocalClimate.ambient(level, ground, year, config),
				Moisture.protectedColumn(level, ground, config.waterMoistureRadius));
	}

	private static boolean soil(BlockState state) {
		return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL);
	}

	private static boolean fuel(BlockState state) {
		return state.is(BlockTags.LOGS_THAT_BURN) || state.is(BlockTags.PLANKS) || state.is(BlockTags.LEAVES);
	}

	private static boolean vegetation(BlockState state) {
		return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN)
				|| state.is(Blocks.LARGE_FERN) || state.is(BlockTags.SAPLINGS);
	}

	private static void ignite(ServerLevel level, BlockPos pos, double year, TerraFluxConfig config) {
		BlockState target = level.getBlockState(pos);
		if (!target.getFluidState().isEmpty()) return;
		if (fuel(target)) {
			pos = pos.above();
			if (!level.isEmptyBlock(pos)) return;
		} else if (!vegetation(target)) {
			BlockState below = level.getBlockState(pos.below());
			if (!target.isAir() || !(soil(below) || fuel(below))) return;
		}
		if (rainedOn(level, pos, year, config) || !dry(level, pos.below(), year, config)) return;
		BlockState fire = BaseFireBlock.getState(level, pos);
		if (fire.canSurvive(level, pos)) level.setBlockAndUpdate(pos, fire);
	}
}
