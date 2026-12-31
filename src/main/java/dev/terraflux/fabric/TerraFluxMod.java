package dev.terraflux.fabric;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.block.LeafPileBlock;
import dev.terraflux.fabric.command.TerraFluxCommands;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.ecology.FoliageSimulation;
import dev.terraflux.fabric.ecology.Moisture;
import dev.terraflux.fabric.ecology.WildfireScheduler;
import dev.terraflux.fabric.hydrology.HydrologyScheduler;
import dev.terraflux.fabric.layers.WinterSimulation;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import dev.terraflux.fabric.particle.ClimateParticles;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TerraFluxMod implements ModInitializer {
	public static final String MOD_ID = "terraflux";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final WinterSimulation WINTER = new WinterSimulation();
	public static final HydrologyScheduler WATER = new HydrologyScheduler();
	public static final WildfireScheduler FIRE = new WildfireScheduler();
	private final FoliageSimulation foliage = new FoliageSimulation();
	private static Season lastAnnouncedSeason;
	private int syncTickCounter = 0;

	@Override
	public void onInitialize() {
		TerraFluxConfigManager.load();
		LeafPileBlock.register();
		ClimateBlocks.register();
		ClimateParticles.register();
		ClimateSounds.register();

		PayloadTypeRegistry.playS2C().register(TerraFluxSyncPayload.TYPE, TerraFluxSyncPayload.STREAM_CODEC);

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				TerraFluxCommands.register(dispatcher)
		);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				sendClimateToPlayer(server, handler.getPlayer())
		);

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SurvivalNotices.disconnect(handler.getPlayer()));

		ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			lastAnnouncedSeason = null;
			SurvivalNotices.reset();
			foliage.reset();
			WINTER.reset();
			WATER.reset();
			FIRE.reset();
			Moisture.reset();
			ClimateBlocks.THIN_ICE.reset();
			syncTickCounter = 0;
		});

		LOGGER.info("TerraFlux initialized (seasonLengthDays={}, roofCollapseEnabled={})",
				TerraFluxConfigManager.get().seasonLengthDays,
				TerraFluxConfigManager.get().roofCollapseEnabled);
	}

	private void onServerTick(MinecraftServer server) {
		TerraFluxConfig config = TerraFluxConfigManager.get();
		ServerLevel overworld = server.overworld();
		announceSeason(overworld, config);
		if (server.tickRateManager().runsNormally()) {
			foliage.tick(overworld, config);
			WINTER.tick(overworld, config);
			WATER.tick(overworld, config);
			FIRE.tick(overworld, config);
		}
		int interval = Math.max(20, config.syncIntervalTicks);
		syncTickCounter++;
		if (syncTickCounter >= interval) {
			syncTickCounter = 0;
			broadcastClimate(server);
		}
	}

	public static void syncAnnouncedSeason(ServerLevel overworld, TerraFluxConfig config) {
		lastAnnouncedSeason = TerraFluxWorldData.get(overworld).getSeasonSnapshot(overworld, config).season();
	}

	public static void announceSeason(ServerLevel overworld, TerraFluxConfig config) {
		var snapshot = TerraFluxWorldData.get(overworld).getSeasonSnapshot(overworld, config);
		Season current = snapshot.season();
		if (config.seasonAnnouncementEnabled && lastAnnouncedSeason != null && lastAnnouncedSeason != current) {
			Component message = Component.translatable("actionbar.terraflux.season." + current.id(), snapshot.dayInSeason());
			for (ServerPlayer player : overworld.players()) {
				player.displayClientMessage(message, true);
				SurvivalNotices.seasonAnnounced(player);
			}
		}
		lastAnnouncedSeason = current;
	}

	public static void broadcastClimate(MinecraftServer server) {
		TerraFluxSyncPayload payload = buildSyncPayload(server);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	private static void sendClimateToPlayer(MinecraftServer server, ServerPlayer player) {
		ServerPlayNetworking.send(player, buildSyncPayload(server));
	}

	private static TerraFluxSyncPayload buildSyncPayload(MinecraftServer server) {
		ServerLevel overworld = server.overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		SeasonClock.Snapshot season = data.getSeasonSnapshot(overworld, config);
		WindState wind = data.getWindState(overworld);
		return TerraFluxSyncPayload.from(season, wind, config);
	}
}
