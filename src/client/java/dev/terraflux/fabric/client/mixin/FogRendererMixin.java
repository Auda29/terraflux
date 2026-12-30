package dev.terraflux.fabric.client.mixin;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.terraflux.fabric.client.ClientClimateState;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	@Shadow private static float fogRed;
	@Shadow private static float fogGreen;
	@Shadow private static float fogBlue;

	@Unique
	private static boolean terraflux$vanillaFog(Camera camera) {
		return camera.getFluidInCamera() != FogType.NONE || camera.getEntity() instanceof LivingEntity living
				&& (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
	}

	@Inject(method = "setupColor", at = @At("RETURN"))
	private static void terraflux$color(Camera camera, float partialTick, ClientLevel level, int distance,
										float darken, CallbackInfo ci) {
		float intensity = ClientClimateState.blizzard();
		if (intensity <= 0 || terraflux$vanillaFog(camera)) return;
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
		if (intensity <= 0 || terraflux$vanillaFog(camera)) return;
		float baseStart = RenderSystem.getShaderFogStart();
		float baseEnd = RenderSystem.getShaderFogEnd();
		float stormEnd = Math.min(baseEnd, 22.0F);
		RenderSystem.setShaderFogStart(Mth.lerp(intensity, baseStart, Math.min(baseStart, stormEnd * 0.15F)));
		RenderSystem.setShaderFogEnd(Mth.lerp(intensity, baseEnd, stormEnd));
		RenderSystem.setShaderFogShape(FogShape.SPHERE);
	}
}
