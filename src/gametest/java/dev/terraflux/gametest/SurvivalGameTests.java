package dev.terraflux.gametest;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.Season;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.block.LeafPileBlock;
import dev.terraflux.fabric.block.ThinIceBlock;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.MeltwaterData;
import dev.terraflux.fabric.data.SnowpackData;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.ecology.WildfireScheduler;
import dev.terraflux.fabric.hydrology.HydrologyScheduler;
import dev.terraflux.fabric.layers.WinterSimulation;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

public final class SurvivalGameTests implements FabricGameTest {
	private static final BlockState SNOW = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8);

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void roofLoad(GameTestHelper test) {
		var level = test.getLevel();
		var winter = new WinterSimulation();
		// The test walls must be outside the three-block support radius.
		BlockPos wood = new BlockPos(3, 3, 3);
		BlockPos stone = new BlockPos(6, 3, 3);
		BlockPos bridge = new BlockPos(3, 3, 6);
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				test.setBlock(wood.offset(x, 0, z), Blocks.OAK_PLANKS);
				test.setBlock(stone.offset(x, 0, z), Blocks.STONE);
			}
			test.setBlock(bridge.offset(x, 0, 0), Blocks.OAK_PLANKS);
		}
		for (BlockPos pos : new BlockPos[]{wood, stone, bridge}) {
			test.setBlock(pos.above(), SNOW);
			winter.snowball(level, test.absolutePos(pos.above()));
		}
		test.assertTrue(winter.queued() == 3, "All three loads must be checked");
		winter.tick(level, new TerraFluxConfig());
		test.assertBlockPresent(Blocks.AIR, wood);
		test.assertBlockPresent(Blocks.STONE, stone);
		test.assertBlockPresent(Blocks.OAK_PLANKS, bridge);
		test.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void snowballCascade(GameTestHelper test) {
		var level = test.getLevel();
		BlockPos peak = new BlockPos(2, 4, 3);
		for (int i = 0; i < 4; i++) {
			BlockPos step = peak.offset(i, -i, 0);
			test.setBlock(step, i == 3 ? Blocks.OAK_LOG : Blocks.STONE);
			test.setBlock(step.north().above(), Blocks.STONE);
			test.setBlock(step.south().above(), Blocks.STONE);
		}
		test.setBlock(peak.west().above(), Blocks.STONE);
		test.setBlock(peak.above(), SNOW);
		var start = Vec3.atCenterOf(test.absolutePos(peak.above(2)));
		var ball = new Snowball(level, start.x, start.y, start.z);
		ball.setDeltaMovement(0, -1, 0);
		level.addFreshEntity(ball);
		test.succeedWhen(() -> {
			test.assertBlockPresent(Blocks.AIR, peak.above());
			test.assertBlockProperty(peak.offset(2, -1, 0), SnowLayerBlock.LAYERS, 8);
			test.assertBlockPresent(Blocks.AIR, peak.offset(3, -2, 0));
		});
	}

	// A single inlet one block above the west rim drains into the same corner every time.
	private static BlockPos basin(GameTestHelper test) {
		BlockPos corner = new BlockPos(3, 2, 3);
		for (int x = -1; x <= 2; x++) {
			for (int z = -1; z <= 2; z++) {
				BlockPos pos = corner.offset(x, 0, z);
				test.setBlock(pos.below(), Blocks.DIRT);
				if (x == -1 || x == 2 || z == -1 || z == 2) test.setBlock(pos, Blocks.STONE);
			}
		}
		test.setBlock(corner.west(2), Blocks.STONE);
		return test.absolutePos(corner);
	}

	private static void melt(HydrologyScheduler scheduler, ServerLevel level, BlockPos corner, int layers) {
		for (int i = 1; i <= layers; i++) scheduler.meltLayer(level, corner.west().above(), i == layers, 4);
	}

	private static void assertTracked(GameTestHelper test, BlockPos pos) {
		var level = test.getLevel();
		test.assertTrue(level.getFluidState(pos).isSourceOfType(Fluids.WATER), "Missing source at " + pos);
		test.assertTrue(MeltwaterData.get(level).contains(pos.asLong()), "Missing ownership at " + pos);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void runoffCrossesTrackedSources(GameTestHelper test) {
		var level = test.getLevel();
		var water = new HydrologyScheduler();
		BlockPos corner = basin(test);
		for (int i = 0; i < 4; i++) melt(water, level, corner, 4);
		for (var pos : BlockPos.betweenClosed(corner, corner.east().south())) assertTracked(test, pos);

		// Two adjacent tracked sources cannot regenerate a removed corner.
		var flowing = Fluids.FLOWING_WATER.getFlowing(7, false);
		level.setBlockAndUpdate(corner, flowing.createLegacyBlock());
		flowing.tick(level, corner);
		test.assertFalse(level.getFluidState(corner).isSource(), "Meltwater multiplied");
		for (var pos : BlockPos.betweenClosed(corner, corner.east().south())) MeltwaterData.get(level).remove(pos.asLong());
		level.setBlockAndUpdate(corner, flowing.createLegacyBlock());
		flowing.tick(level, corner);
		test.assertTrue(level.getFluidState(corner).isSource(), "Vanilla source conversion must still work");
		melt(water, level, corner, 4);
		test.assertTrue(level.isEmptyBlock(corner.west().above()), "Farm pool flooded its bank");
		test.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void separateMeltsFillEnclosedTiers(GameTestHelper test) {
		var level = test.getLevel();
		var water = new HydrologyScheduler();
		BlockPos corner = basin(test);
		for (int i = 0; i < 4; i++) melt(water, level, corner, 4);
		test.assertTrue(water.size() == 0, "Filling the first tier left pending meltwater");
		melt(water, level, corner, 4);
		for (var pos : BlockPos.betweenClosed(corner, corner.east().south())) {
			assertTracked(test, pos);
			test.assertTrue(level.isEmptyBlock(pos.above()), "Shallow basin overflowed at " + pos);
		}
		test.assertTrue(water.size() == 0, "Shallow basin retained overflow");

		// Raise the rim around the full first tier and feed the same inlet from above.
		for (var pos : BlockPos.betweenClosed(corner.north().west(2), corner.south(2).east(2))) {
			if (level.getBlockState(pos).is(Blocks.STONE)) {
				level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
			}
		}
		BlockPos lowerWall = corner.east(2);
		level.setBlockAndUpdate(lowerWall, Blocks.AIR.defaultBlockState());
		melt(water, level, corner.above(), 4);
		for (var pos : BlockPos.betweenClosed(corner.above(), corner.east().south().above())) {
			test.assertTrue(level.isEmptyBlock(pos), "Water rose above a leaking first tier at " + pos);
		}
		test.assertTrue(water.size() == 0, "Leaking basin retained overflow");

		level.setBlockAndUpdate(lowerWall, Blocks.STONE.defaultBlockState());
		for (int i = 0; i < 4; i++) melt(water, level, corner.above(), 4);
		for (var pos : BlockPos.betweenClosed(corner, corner.east().south().above())) assertTracked(test, pos);
		test.assertTrue(water.size() == 0, "Filling the second tier left pending meltwater");
		test.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void overflowUsesAnotherOpening(GameTestHelper test) {
		var level = test.getLevel();
		BlockPos corner = basin(test);
		BlockPos east = corner.east();
		BlockPos queued = east.south();
		SnowpackData.get(level).track(east.asLong());
		level.setBlockAndUpdate(east, Blocks.SNOW_BLOCK.defaultBlockState());
		melt(TerraFluxMod.WATER, level, corner, 12);
		// The queued cell gets buried while another one opens. Its own melt stays reserved.
		SnowpackData.get(level).track(queued.asLong());
		level.setBlockAndUpdate(queued, Blocks.SNOW_BLOCK.defaultBlockState());
		for (int i = 0; i < 3; i++) TerraFluxMod.WATER.meltLayer(level, queued, false, 4);
		level.removeBlock(east, false);
		test.runAtTickTime(12, () -> {
			assertTracked(test, east);
			test.assertTrue(level.getBlockState(queued).is(Blocks.SNOW_BLOCK), "Buried cell was filled");
			level.removeBlock(queued, false);
			TerraFluxMod.WATER.meltLayer(level, queued, true, 4);
			assertTracked(test, queued);
			test.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void overflowWaitsForSnow(GameTestHelper test) {
		var level = test.getLevel();
		BlockPos corner = basin(test);
		BlockPos covered = corner.east();
		// Flowing water washes away ordinary layers before the first retry.
		SnowpackData.get(level).track(covered.asLong());
		level.setBlockAndUpdate(covered, Blocks.SNOW_BLOCK.defaultBlockState());
		melt(TerraFluxMod.WATER, level, corner, 16);
		assertTracked(test, corner);
		assertTracked(test, corner.south());
		test.runAtTickTime(12, () -> {
			assertTracked(test, corner.south().east());
			test.assertTrue(level.getBlockState(covered).is(Blocks.SNOW_BLOCK), "Snow overwritten");
			level.removeBlock(covered, false);
		});
		test.runAtTickTime(24, () -> {
			assertTracked(test, covered);
			test.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "storm")
	public void dryLightningAndMoistBank(GameTestHelper test) {
		var level = test.getLevel();
		var config = TerraFluxConfigManager.get();
		TerraFluxWorldData.get(level).setSeason(level, Season.SUMMER, config);
		var fire = level.getGameRules().getRule(GameRules.RULE_DOFIRETICK);
		boolean previous = fire.get();
		fire.set(true, level.getServer());
		level.setRainLevel(1);
		level.setThunderLevel(1);
		try {
			BlockPos dry = test.absolutePos(new BlockPos(1, 2, 3));
			BlockPos bank = dry.east();
			level.setBlockAndUpdate(dry.east(5), Blocks.WATER.defaultBlockState());
			for (BlockPos ground : new BlockPos[]{dry, bank}) {
				level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
				level.setBlockAndUpdate(ground.above(), Blocks.SHORT_GRASS.defaultBlockState());
			}
			test.assertTrue(WildfireScheduler.dryStorm(level, dry), "Expected summer drought");
			test.assertTrue(WildfireScheduler.protectedFromSpread(level, bank), "Moist bank allows spread");
			for (BlockPos ground : new BlockPos[]{dry, bank}) {
				var bolt = new LightningBolt(EntityType.LIGHTNING_BOLT, level);
				bolt.setPos(Vec3.atBottomCenterOf(ground.above()));
				bolt.tick();
			}
			test.assertTrue(level.getBlockState(dry.above()).is(Blocks.FIRE), "Dry grass did not ignite");
			test.assertTrue(level.getBlockState(bank.above()).is(Blocks.SHORT_GRASS), "Bank burned");
		} finally {
			level.setRainLevel(0);
			level.setThunderLevel(0);
			fire.set(previous, level.getServer());
			TerraFluxWorldData.get(level).setSeason(level, Season.SPRING, config);
		}
		test.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void iceLoadMiningAndFrostWalker(GameTestHelper test) {
		var level = test.getLevel();
		var player = FakePlayer.get(level);
		player.setGameMode(GameType.SURVIVAL);
		BlockPos pos = test.absolutePos(new BlockPos(3, 2, 3));
		level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
		var thin = ClimateBlocks.THIN_ICE.defaultBlockState();
		level.setBlockAndUpdate(pos, thin);
		test.assertFalse(SNOW.canSurvive(level, pos.above()), "Snow stayed on thin ice");
		test.assertTrue(thin.getPistonPushReaction() == PushReaction.BLOCK, "Thin ice moved");
		test.assertTrue(ClimateBlocks.THICK_ICE.defaultBlockState().getPistonPushReaction() == PushReaction.BLOCK, "Thick ice moved");
		player.setShiftKeyDown(true);
		ClimateBlocks.THIN_ICE.stepOn(level, pos, thin, player);
		test.assertTrue(level.getBlockState(pos) == thin, "Sneaking cracked ice");
		player.setShiftKeyDown(false);
		ClimateBlocks.THIN_ICE.stepOn(level, pos, thin, player);
		test.assertTrue(level.getBlockState(pos).getValue(ThinIceBlock.CRACKS) == 1, "Missing crack");
		player.setSprinting(true);
		ClimateBlocks.THIN_ICE.stepOn(level, pos, level.getBlockState(pos), player);
		player.setSprinting(false);
		test.assertTrue(level.getBlockState(pos).is(Blocks.WATER), "Sprint did not break ice");

		MeltwaterData.get(level).track(pos.asLong());
		level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
		test.assertTrue(MeltwaterData.get(level).contains(pos.asLong()), "Frost Walker lost ownership");
		level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
		assertTracked(test, pos);
		level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
		test.assertTrue(player.gameMode.destroyBlock(pos), "Frost Walker ice mining failed");
		assertTracked(test, pos);
		level.setBlockAndUpdate(pos, thin);
		test.assertTrue(player.gameMode.destroyBlock(pos), "Mining failed");
		assertTracked(test, pos);
		test.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void coveredThickIceThaws(GameTestHelper test) {
		var level = test.getLevel();
		BlockPos pos = new BlockPos(3, 2, 3);
		test.setBlock(pos.below(), Blocks.STONE);
		test.setBlock(pos, ClimateBlocks.THICK_ICE);
		test.setBlock(pos.above(2), Blocks.OAK_PLANKS);
		MeltwaterData.get(level).track(test.absolutePos(pos).asLong());
		test.randomTick(pos);
		assertTracked(test, test.absolutePos(pos));
		test.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void winterGroundCover(GameTestHelper test) {
		for (int x = 1; x <= 2; x++) {
			var soil = x == 1 ? Blocks.GRASS_BLOCK : Blocks.MYCELIUM;
			for (int z = 1; z <= 2; z++) {
				BlockPos pos = new BlockPos(x, 2, z);
				test.setBlock(pos, soil);
				test.setBlock(pos.above(), z == 1 ? SNOW : LeafPileBlock.INSTANCE.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8));
				test.randomTick(pos);
				test.assertBlockPresent(soil, pos);
			}
		}
		test.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void consecutiveSeasonChanges(GameTestHelper test) {
		var climate = new TerraFluxWorldData();
		var config = new TerraFluxConfig();
		var level = test.getLevel();
		climate.setSeason(level, Season.WINTER, config);
		long year = climate.getSeasonSnapshot(level, config).yearNumber();
		climate.setSeason(level, Season.SPRING, config);
		climate.setSeason(level, Season.SUMMER, config);
		var current = climate.getSeasonSnapshot(level, config);
		test.assertTrue(current.yearNumber() == year + 1 && current.season() == Season.SUMMER
				&& current.dayInSeason() == 1, "Season change rewound the year");
		test.succeed();
	}
}
