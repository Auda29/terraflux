package dev.terraflux.fabric.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.terraflux.fabric.client.ClientClimateState;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	@Shadow private static float fogRed;
	@Shadow private static float fogGreen;
	@Shadow private static float fogBlue;

	@Inject(method = "setupColor", at = @At("RETURN"))
	private static void terraflux$color(Camera camera, float partialTick, ClientLevel level, int distance,
										float darken, CallbackInfo ci) {
		float intensity = ClientClimateState.blizzard();
		if (intensity <= 0 || camera.getFluidInCamera() != FogType.NONE) return;
		float light = Mth.clamp(Mth.cos(level.getTimeOfDay(partialTick) * Mth.TWO_PI) * 2.0F + 0.5F, 0.18F, 1.0F);
		fogRed = Mth.lerp(intensity, fogRed, 0.76F * light);
		fogGreen = Mth.lerp(intensity, fogGreen, 0.79F * light);
		fogBlue = Mth.lerp(intensity, fogBlue, 0.82F * light);
		RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0);
	}

	@Inject(method = "setupFog", at = @At("RETURN"))
	private static void terraflux$density(Camera camera, FogRenderer.FogMode mode, float distance, boolean thickFog,
										  float partialTick, CallbackInfo ci) {
		float intensity = ClientClimateState.blizzard();
		if (intensity <= 0 || camera.getFluidInCamera() != FogType.NONE) return;
		float end = Mth.lerp(intensity, 48, 10);
		RenderSystem.setShaderFogStart(Math.min(RenderSystem.getShaderFogStart(), end * 0.1F));
		RenderSystem.setShaderFogEnd(Math.min(RenderSystem.getShaderFogEnd(), end));
	}
}
