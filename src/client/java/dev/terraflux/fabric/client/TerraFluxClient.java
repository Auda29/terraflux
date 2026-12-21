package dev.terraflux.fabric.client;

import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class TerraFluxClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(TerraFluxSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientClimateState.apply(payload))
		);
	}
}
