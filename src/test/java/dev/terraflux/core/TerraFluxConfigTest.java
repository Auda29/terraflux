package dev.terraflux.core;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.SeasonClock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerraFluxConfigTest {
	@Test
	void survivalHintsAndSeasonAnnouncementsAreIndependent() {
		var config = new TerraFluxConfig();
		assertTrue(config.survivalHintsEnabled);
		config.seasonAnnouncementEnabled = false;
		config.sanitize();
		assertTrue(config.survivalHintsEnabled);
		config.seasonAnnouncementEnabled = true;
		config.survivalHintsEnabled = false;
		config.sanitize();
		assertFalse(config.survivalHintsEnabled);
		assertTrue(config.seasonAnnouncementEnabled);
	}

	@Test
	void nonFiniteValuesRevertToDefaults() {
		for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
			TerraFluxConfig config = new TerraFluxConfig();
			config.seasonalAmplitude = config.altitudeLapseRate = invalid;
			config.blizzardTempThreshold = config.blizzardWindThreshold = invalid;
			config.blizzardHungerMultiplier = config.charredGrowthMultiplier = invalid;
			config.sanitize();
			assertEquals(0.75, config.seasonalAmplitude);
			assertEquals(0.010, config.altitudeLapseRate);
			assertEquals(0.05, config.blizzardTempThreshold);
			assertEquals(0.65, config.blizzardWindThreshold);
			assertEquals(2.0, config.blizzardHungerMultiplier);
			assertEquals(3.5, config.charredGrowthMultiplier);
		}
	}

	@Test
	void clockAndConfigUseAtLeastOneDay() {
		for (int days : new int[]{0, -1, Integer.MIN_VALUE}) {
			TerraFluxConfig config = new TerraFluxConfig();
			config.seasonLengthDays = days;
			assertEquals(1, SeasonClock.evaluate(24000, 0, config).daysPerSeason());
			config.sanitize();
			assertEquals(1, config.seasonLengthDays);
		}
	}

	@Test
	void clampsSimulationAndNetworkLimits() {
		TerraFluxConfig config = new TerraFluxConfig();
		config.seasonLengthDays = 999;
		config.seasonalAmplitude = -1;
		config.altitudeLapseRate = 1;
		config.blizzardTempThreshold = -10;
		config.blizzardWindThreshold = 2;
		config.blizzardHungerMultiplier = -2;
		config.flatRoofBreakLayers = 25;
		config.roofSupportRadius = 0;
		config.avalancheDiffThreshold = 25;
		config.avalancheBudgetPerTick = 0;
		config.snowToMeltwaterRatio = -1;
		config.waterMoistureRadius = 9;
		config.charredGrowthMultiplier = 100;
		config.syncIntervalTicks = -1;
		config.sanitize();
		assertEquals(365, config.seasonLengthDays);
		assertEquals(0.1, config.seasonalAmplitude);
		assertEquals(0.1, config.altitudeLapseRate);
		assertEquals(-2, config.blizzardTempThreshold);
		assertEquals(1, config.blizzardWindThreshold);
		assertEquals(1, config.blizzardHungerMultiplier);
		assertEquals(24, config.flatRoofBreakLayers);
		assertEquals(1, config.roofSupportRadius);
		assertEquals(16, config.avalancheDiffThreshold);
		assertEquals(1, config.avalancheBudgetPerTick);
		assertEquals(1, config.snowToMeltwaterRatio);
		assertEquals(8, config.waterMoistureRadius);
		assertEquals(7, config.charredGrowthMultiplier);
		assertEquals(20, config.syncIntervalTicks);
		config.syncIntervalTicks = Integer.MAX_VALUE;
		config.sanitize();
		assertEquals(24000, config.syncIntervalTicks);
	}
}
