package dev.terraflux.fabric;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.block.LeafPileBlock;
import dev.terraflux.fabric.command.TerraFluxCommands;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.ecology.FoliageSimulation;
import dev.terraflux.fabric.layers.WinterSimulation;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TerraFluxMod implements ModInitializer {
	public static final String MOD_ID = "terraflux";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final WinterSimulation WINTER = new WinterSimulation();
	private final FoliageSimulation foliage = new FoliageSimulation();
	private int syncTickCounter = 0;

	@Override
	public void onInitialize() {
		TerraFluxConfigManager.load();
		LeafPileBlock.register();

		PayloadTypeRegistry.playS2C().register(TerraFluxSyncPayload.TYPE, TerraFluxSyncPayload.STREAM_CODEC);

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				TerraFluxCommands.register(dispatcher)
		);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				sendClimateToPlayer(server, handler.getPlayer())
		);

		ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			foliage.reset();
			WINTER.reset();
			syncTickCounter = 0;
		});

		LOGGER.info("TerraFlux initialized (seasonLengthDays={}, roofCollapseEnabled={})",
				TerraFluxConfigManager.get().seasonLengthDays,
				TerraFluxConfigManager.get().roofCollapseEnabled);
	}

	private void onServerTick(MinecraftServer server) {
		foliage.tick(server.overworld(), TerraFluxConfigManager.get());
		WINTER.tick(server.overworld(), TerraFluxConfigManager.get());
		int interval = Math.max(20, TerraFluxConfigManager.get().syncIntervalTicks);
		syncTickCounter++;
		if (syncTickCounter >= interval) {
			syncTickCounter = 0;
			broadcastClimate(server);
		}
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
