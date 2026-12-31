package dev.terraflux.gametest;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.block.LeafPileBlock;
import dev.terraflux.fabric.block.ThinIceBlock;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.ChunkClimateData;
import dev.terraflux.fabric.data.MeltwaterData;
import dev.terraflux.fabric.data.SnowpackData;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.ecology.WildfireScheduler;
import dev.terraflux.fabric.hydrology.HydrologyScheduler;
import dev.terraflux.fabric.hydrology.IceCycle;
import dev.terraflux.fabric.layers.WinterSimulation;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

public final class SurvivalGameTests implements FabricGameTest {
	private static final BlockState SNOW = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8);

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
	public void snowThawsUnderStone(GameTestHelper test) {
		var level = test.getLevel();
		var winter = new WinterSimulation();
		var config = new TerraFluxConfig();
		var spring = SeasonClock.evaluate(config.ticksPerSeason() - 1, 0, config);
		var summer = SeasonClock.evaluate(config.ticksPerSeason(), 0, config);
		var calm = WindState.fromAngleAndSpeed(0, 0, false);
		long previous = level.getDayTime();
		try {
			level.setDayTime(6000);
			// Compare several pairs so individual random melt rolls cannot dominate the result.
			int sunnyLayers = 0, shadedLayers = 0;
			for (int z = 2; z <= 4; z++) {
				BlockPos sun = test.absolutePos(new BlockPos(2, 2, z));
				BlockPos shade = sun.east(3);
				for (BlockPos pos : new BlockPos[]{sun, shade}) {
					level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
					level.setBlockAndUpdate(pos, SNOW);
				}
				// One air block beneath roofs one, two and three blocks thick.
				for (int y = 2; y <= z; y++) level.setBlockAndUpdate(shade.above(y), Blocks.STONE.defaultBlockState());
				for (int i = 0; i < 12; i++) {
					winter.sampleColumn(level, sun, spring, config, calm);
					winter.sampleColumn(level, shade, spring, config, calm);
				}
				sunnyLayers += level.getBlockState(sun).getOptionalValue(SnowLayerBlock.LAYERS).orElse(0);
				shadedLayers += level.getBlockState(shade).getOptionalValue(SnowLayerBlock.LAYERS).orElse(0);
				for (int i = 0; i < 64 && level.getBlockState(shade).is(Blocks.SNOW); i++) {
					winter.sampleColumn(level, shade, summer, config, calm);
				}
				test.assertTrue(level.isEmptyBlock(shade), "Snow persisted under stone into summer");
				test.assertTrue(level.getBlockState(shade.above(2)).is(Blocks.STONE), "Overhang changed");
			}
			test.assertTrue(sunnyLayers < shadedLayers, "Spring sunlight did not accelerate thaw");

			BlockPos ice = test.absolutePos(new BlockPos(3, 2, 6));
			level.setBlockAndUpdate(ice, ClimateBlocks.THICK_ICE.defaultBlockState());
			level.setBlockAndUpdate(ice.above(), Blocks.STONE.defaultBlockState());
			winter.sampleColumn(level, ice, summer, config, calm);
			test.assertTrue(level.getBlockState(ice).is(ClimateBlocks.THIN_ICE), "Ice touching stone did not thaw");
		} finally {
			level.setDayTime(previous);
		}
		test.succeed();
	}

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
	public void verticalRunoffFloodsNarrowRiverBank(GameTestHelper test) {
		var level = test.getLevel();
		var water = new HydrologyScheduler();
		BlockPos river = test.absolutePos(new BlockPos(2, 2, 3));
		for (int i = 0; i < 4; i++) level.setBlockAndUpdate(river.east(i), Blocks.WATER.defaultBlockState());
		BlockPos bank = river.north();
		level.setBlockAndUpdate(bank, Blocks.FARMLAND.defaultBlockState());
		level.setBlockAndUpdate(bank.above(), Blocks.WHEAT.defaultBlockState());
		for (int i = 1; i <= 4; i++) water.meltLayer(level, river.above(2), i == 4, 4);
		assertTracked(test, bank.above());
		test.succeed();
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

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "charredCatchUp")
	public void catchUpPreservesFreshCharredGround(GameTestHelper test) {
		var level = test.getLevel();
		var config = new TerraFluxConfig();
		var climate = TerraFluxWorldData.get(level);
		var data = ChunkClimateData.get(level);
		var winter = TerraFluxMod.WINTER;
		long previous = level.getDayTime();
		long season = config.ticksPerSeason();
		long now = climate.climateTime(level);
		long winterDay = previous + SeasonClock.computeOffsetForSeason(now, Season.WINTER, config);
		// Two isolated surface patches above the test area, one on either side of a chunk boundary.
		BlockPos center = test.absolutePos(new BlockPos(3, 12, 3));
		int boundary = Math.floorDiv(center.getX() + 8, 16) * 16;
		BlockPos fresh = new BlockPos(boundary, center.getY(), center.getZ());
		BlockPos old = fresh.west();
		BlockPos control = fresh.east(4);
		ChunkPos first = new ChunkPos(fresh);
		ChunkPos second = new ChunkPos(old);
		test.assertTrue(LocalClimate.loaded(level, fresh) && LocalClimate.loaded(level, old), "Catch-up chunks unloaded");
		try {
			level.setDayTime(winterDay);
			level.setBlockAndUpdate(old, ClimateBlocks.CHARRED_GROUND.defaultBlockState());
			winter.reset(); // Simulate an old burn loaded from disk without a session marker.
			for (ChunkPos chunk : new ChunkPos[]{first, second}) {
				data.visit(chunk.toLong(), climate.climateTime(level), season);
			}

			level.setDayTime(winterDay + 2 * season);
			var summer = climate.getSeasonSnapshot(level, config);
			test.assertTrue(summer.season() == Season.SUMMER, "Expected winter to summer jump");
			for (int i = 0; i < 4; i++) level.setBlockAndUpdate(fresh.east(i), ClimateBlocks.CHARRED_GROUND.defaultBlockState());
			level.setBlockAndUpdate(control, ClimateBlocks.THICK_ICE.defaultBlockState());
			winter.visitChunk(data, first, climate.climateTime(level), config);
			winter.visitChunk(data, second, climate.climateTime(level), config);
			for (int i = 0; i < 64; i++) winter.catchUp(level, config, summer);
			test.assertTrue(level.getBlockState(control).is(Blocks.WATER), "Summer catch-up did not process the patch");
			for (int i = 0; i < 4; i++) {
				test.assertTrue(level.getBlockState(fresh.east(i)).is(ClimateBlocks.CHARRED_GROUND), "Fresh summer burn erased");
			}
			test.assertTrue(level.getBlockState(old).is(ClimateBlocks.CHARRED_GROUND), "Old burn recovered in summer");

			level.setDayTime(winterDay + 3 * season);
			var autumn = climate.getSeasonSnapshot(level, config);
			level.setBlockAndUpdate(control, ClimateBlocks.CHARRED_GROUND.defaultBlockState());
			winter.visitChunk(data, first, climate.climateTime(level), config);
			winter.visitChunk(data, second, climate.climateTime(level), config);
			for (int i = 0; i < 64; i++) winter.catchUp(level, config, autumn);
			test.assertTrue(level.getBlockState(control).is(ClimateBlocks.CHARRED_GROUND), "Fresh autumn burn erased");
			test.assertTrue(level.getBlockState(old).is(Blocks.GRASS_BLOCK), "Old burn did not recover in autumn");

			level.setDayTime(winterDay + 3 * season + season / 2);
			var later = climate.getSeasonSnapshot(level, config);
			winter.visitChunk(data, first, climate.climateTime(level), config);
			for (int i = 0; i < 32; i++) winter.catchUp(level, config, later);
			test.assertTrue(level.getBlockState(control).is(Blocks.GRASS_BLOCK), "Fresh marker did not expire after half a season");
		} finally {
			for (int i = -1; i <= 4; i++) level.removeBlock(fresh.east(i), false);
			winter.reset();
			level.setDayTime(previous);
		}
		test.succeed();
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
			BlockPos cauldron = dry.south(2);
			level.setBlockAndUpdate(cauldron, Blocks.CAULDRON.defaultBlockState());
			for (int i = 0; i < 128; i++) level.tickPrecipitation(cauldron);
			test.assertTrue(level.getBlockState(cauldron).is(Blocks.CAULDRON), "Dry storm filled a cauldron");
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

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, batch = "torchStorm")
	public void torchDoesNotDryOutRain(GameTestHelper test) {
		var level = test.getLevel();
		var config = TerraFluxConfigManager.get();
		var climate = TerraFluxWorldData.get(level);
		BlockPos cauldron = test.absolutePos(new BlockPos(3, 2, 3));
		level.setBlockAndUpdate(cauldron, Blocks.CAULDRON.defaultBlockState());
		level.setBlockAndUpdate(cauldron.east().below(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(cauldron.east(), Blocks.TORCH.defaultBlockState());
		test.startSequence().thenWaitUntil(() ->
				test.assertTrue(level.getBrightness(LightLayer.BLOCK, cauldron) >= 10, "Torch light did not reach cauldron")
		).thenExecute(() -> {
			long previous = level.getDayTime();
			try {
				// Late summer puts only the torch-heated temperature above the drought threshold.
				climate.setSeason(level, Season.SUMMER, config);
				level.setDayTime(previous + config.ticksPerSeason() * 7 / 8);
				level.setRainLevel(1);
				level.setThunderLevel(1);
				double year = climate.getSeasonSnapshot(level, config).yearProgress();
				test.assertFalse(TemperatureModel.isSummerDroughtZone(LocalClimate.ambient(level, cauldron, year, config)),
						"Expected a wet summer storm");
				test.assertTrue(TemperatureModel.isSummerDroughtZone(LocalClimate.temperature(level, cauldron, year, config)),
						"Torch did not raise local temperature above the drought threshold");
				// Vanilla only fills an empty cauldron on 5% of rain ticks.
				for (int i = 0; i < 512 && level.getBlockState(cauldron).is(Blocks.CAULDRON); i++) {
					level.tickPrecipitation(cauldron);
				}
				test.assertTrue(level.getBlockState(cauldron).is(Blocks.WATER_CAULDRON), "Torch suppressed rain");
			} finally {
				level.setRainLevel(0);
				level.setThunderLevel(0);
				level.setDayTime(previous);
				climate.setSeason(level, Season.SPRING, config);
			}
		}).thenSucceed();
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

	@GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 200)
	public void brokenIceStaysOpenForSwimmers(GameTestHelper test) {
		var level = test.getLevel();
		BlockPos hole = new BlockPos(3, 3, 3);
		BlockPos pos = test.absolutePos(hole);
		test.setBlock(hole.below(2), Blocks.STONE);
		for (var side : Direction.Plane.HORIZONTAL) {
			test.setBlock(hole.relative(side).below(), Blocks.STONE);
			test.setBlock(hole.relative(side), ClimateBlocks.THIN_ICE);
		}
		test.setBlock(hole.below(), Blocks.WATER);
		test.setBlock(hole, ClimateBlocks.THIN_ICE);
		var jumper = test.spawn(EntityType.PIG, hole.above());
		ClimateBlocks.THIN_ICE.fallOn(level, level.getBlockState(pos), pos, jumper, 2);
		jumper.discard();
		test.assertBlockPresent(Blocks.WATER, hole);

		BlockPos mined = hole.east();
		for (var side : Direction.Plane.HORIZONTAL) {
			if (side != Direction.WEST) test.setBlock(mined.relative(side), Blocks.STONE);
		}
		var player = FakePlayer.get(level);
		player.setGameMode(GameType.SURVIVAL);
		BlockPos minedPos = test.absolutePos(mined);
		test.assertTrue(player.gameMode.destroyBlock(minedPos), "Thin ice mining failed");
		test.assertBlockPresent(Blocks.WATER, mined);

		Runnable freeze = () -> IceCycle.sample(level, pos, level.getBlockState(pos), -1, false);
		Runnable freezeMined = () -> IceCycle.sample(level, minedPos, level.getBlockState(minedPos), -1, false);
		freeze.run();
		freezeMined.run();
		test.assertBlockPresent(Blocks.WATER, hole);
		test.assertBlockPresent(Blocks.WATER, mined);
		test.runAfterDelay(159, () -> {
			freeze.run();
			freezeMined.run();
			test.assertBlockPresent(Blocks.WATER, hole);
			test.assertBlockPresent(Blocks.WATER, mined);
		});
		test.runAfterDelay(160, () -> {
			freezeMined.run();
			test.assertBlockPresent(ClimateBlocks.THIN_ICE, mined);
			// A cod fits entirely below the source. Only the surfacing check protects it now.
			var swimmer = test.spawn(EntityType.COD, hole.below());
			freeze.run();
			test.assertBlockPresent(Blocks.WATER, hole);
			swimmer.discard();
			var boat = test.spawn(EntityType.BOAT, hole);
			freeze.run();
			test.assertBlockPresent(Blocks.WATER, hole);
			boat.discard();
			test.spawn(EntityType.ARROW, hole);
			freeze.run();
			test.assertBlockPresent(ClimateBlocks.THIN_ICE, hole);
			test.succeed();
		});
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
