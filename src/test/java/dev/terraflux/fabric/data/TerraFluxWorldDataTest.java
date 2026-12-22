package dev.terraflux.fabric.data;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerraFluxWorldDataTest {
	@Test
	void normalizesEditedOverridesWithoutMarkingWorldDirty() {
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("windOverrideActive", true);
		tag.putDouble("windOverrideAngle", -450);
		tag.putDouble("windOverrideSpeed", 2);
		var loaded = TerraFluxWorldData.load(tag, null);
		assertFalse(loaded.isDirty());
		var saved = loaded.save(new CompoundTag(), null);
		assertEquals(270, saved.getDouble("windOverrideAngle"));
		assertEquals(1, saved.getDouble("windOverrideSpeed"));
		assertEquals("N", loaded.getWindState(null).cardinalLabel());

		tag.putDouble("windOverrideAngle", Double.NEGATIVE_INFINITY);
		tag.putDouble("windOverrideSpeed", Double.NaN);
		var wind = TerraFluxWorldData.load(tag, null).getWindState(null);
		assertEquals("E", wind.cardinalLabel());
		assertEquals(0, wind.angleDegrees());
		assertEquals(0.5, wind.speed());
	}
}
