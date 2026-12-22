package dev.terraflux.fabric.client;

import dev.terraflux.fabric.block.ClimateBlocks;
import dev.terraflux.fabric.client.particle.FallingLeafParticle;
import dev.terraflux.fabric.ecology.FoliageTags;
import dev.terraflux.fabric.network.TerraFluxSyncPayload;
import dev.terraflux.fabric.particle.ClimateParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorResolverRegistry;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public final class TerraFluxClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(TerraFluxSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientClimateState.apply(payload))
		);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientClimateState.reset());
		ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, level) -> ClientClimateState.changeLevel(level));
		ClientTickEvents.END_CLIENT_TICK.register(ClientClimateState::refreshSections);
		ClientTickEvents.END_CLIENT_TICK.register(ClientClimateState::tickBlizzard);
		ParticleFactoryRegistry.getInstance().register(ClimateParticles.FALLING_LEAF, FallingLeafParticle.Provider::new);
		ColorResolverRegistry.register(ClientClimateState.BIOME_TEMPERATURE);
		BlockRenderLayerMap.INSTANCE.putBlock(ClimateBlocks.THIN_ICE, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ClimateBlocks.MELTWATER, RenderType.translucent());
		ColorProviderRegistry.BLOCK.register((state, view, pos, tint) -> 0xFF594F4B, ClimateBlocks.CHARRED_GROUND);
		ColorProviderRegistry.BLOCK.register((state, view, pos, tint) ->
				view == null || pos == null ? 0xFF3F76E4 : 0xFF000000 | BiomeColors.getAverageWaterColor(view, pos),
				ClimateBlocks.MELTWATER);

		// Vanilla providers exist after startup. Tags are synced later and may change on reload.
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			registerGrass(Blocks.GRASS_BLOCK);
			registerGrass(Blocks.SHORT_GRASS);
			registerGrass(Blocks.TALL_GRASS);
			registerGrass(Blocks.FERN);
			registerGrass(Blocks.LARGE_FERN);
			registerLeaves(Blocks.VINE);
			for (Block block : BuiltInRegistries.BLOCK) {
				if (block instanceof LeavesBlock) registerLeaves(block);
			}
		});
	}

	private static void registerGrass(Block block) {
		BlockColor original = ColorProviderRegistry.BLOCK.get(block);
		ColorProviderRegistry.BLOCK.register((state, view, pos, tint) -> {
			int base = original == null ? -1 : original.getColor(state, view, pos, tint);
			if (base == -1) return -1;
			base = 0xFF000000 | base;
			if (view == null || pos == null || tint != 0) return base;
			int height = block == Blocks.GRASS_BLOCK ? 0 : block instanceof DoublePlantBlock
					&& state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER ? 2 : 1;
			return ClientClimateState.grassColor(base, view, pos.below(height));
		}, block);
	}

	private static void registerLeaves(Block block) {
		if (block == Blocks.AZALEA_LEAVES || block == Blocks.FLOWERING_AZALEA_LEAVES || block == Blocks.CHERRY_LEAVES) return;
		BlockColor original = ColorProviderRegistry.BLOCK.get(block);
		ColorProviderRegistry.BLOCK.register((state, view, pos, tint) -> {
			int base = original == null ? -1 : 0xFF000000 | original.getColor(state, view, pos, tint);
			if (tint != 0 || (block != Blocks.VINE && !FoliageTags.deciduous(state))) return base;
			if (view == null || pos == null) return ClientClimateState.fallbackFoliageColor(base);
			return ClientClimateState.foliageColor(base, view, pos);
		}, block);
	}
}
