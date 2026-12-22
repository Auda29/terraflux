package dev.terraflux.fabric.particle;

import dev.terraflux.fabric.TerraFluxMod;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public final class ClimateParticles {
	public static final ParticleType<ColorParticleOption> FALLING_LEAF =
			FabricParticleTypes.complex(ColorParticleOption::codec, ColorParticleOption::streamCodec);

	private ClimateParticles() {}

	public static void register() {
		Registry.register(BuiltInRegistries.PARTICLE_TYPE,
				ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, "falling_leaf"), FALLING_LEAF);
	}
}
