package dev.terraflux.fabric;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class ClimateSounds {
	public static final SoundEvent ROOF_CREAK = sound("block.roof.creak");
	public static final SoundEvent THIN_ICE_CRACK = sound("block.thin_ice.crack");
	public static final SoundEvent THIN_ICE_FRACTURE = sound("block.thin_ice.fracture");
	public static final SoundEvent LEAF_PILE_CUSHION = sound("block.leaf_pile.cushion");

	private ClimateSounds() {}

	private static SoundEvent sound(String path) {
		return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(TerraFluxMod.MOD_ID, path));
	}

	public static void register() {
		Registry.register(BuiltInRegistries.SOUND_EVENT, ROOF_CREAK.getLocation(), ROOF_CREAK);
		Registry.register(BuiltInRegistries.SOUND_EVENT, THIN_ICE_CRACK.getLocation(), THIN_ICE_CRACK);
		Registry.register(BuiltInRegistries.SOUND_EVENT, THIN_ICE_FRACTURE.getLocation(), THIN_ICE_FRACTURE);
		Registry.register(BuiltInRegistries.SOUND_EVENT, LEAF_PILE_CUSHION.getLocation(), LEAF_PILE_CUSHION);
	}
}
