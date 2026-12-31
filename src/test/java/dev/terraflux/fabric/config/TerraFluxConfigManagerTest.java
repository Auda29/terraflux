package dev.terraflux.fabric.config;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import static org.junit.jupiter.api.Assertions.*;

class TerraFluxConfigManagerTest {
	@TempDir Path directory;

	@AfterEach
	void restoreDefaults() {
		assertTrue(TerraFluxConfigManager.loadFrom(directory.resolve("defaults.json")));
	}

	@Test
	void createsMissingConfigAndReplacesCleanFileWithSanitizedValues() throws IOException {
		Path path = directory.resolve("config/terraflux.json");
		Path temp = path.resolveSibling("terraflux.json.tmp");
		assertTrue(TerraFluxConfigManager.loadFrom(path));
		assertFalse(Files.exists(temp));
		var defaults = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
		assertTrue(defaults.get("seasonAnnouncementEnabled").getAsBoolean());
		assertTrue(defaults.get("survivalHintsEnabled").getAsBoolean());
		assertEquals(12, defaults.get("seasonLengthDays").getAsInt());
		assertEquals(3, defaults.get("roofSupportRadius").getAsInt());
		assertEquals(16, defaults.get("avalancheBudgetPerTick").getAsInt());

		Files.writeString(temp, "interrupted write");
		Files.writeString(path, """
				{"seasonAnnouncementEnabled":false,"seasonLengthDays":0,"blizzardHungerMultiplier":-1,"seasonalAmplitude":1e999,"roofCollapseEnabled":false}
				""");
		assertTrue(TerraFluxConfigManager.loadFrom(path));
		assertEquals("interrupted write", Files.readString(temp));
		try (var files = Files.list(path.getParent())) {
			assertEquals(2, files.count(), "Temporary file was not cleaned up");
		}
		var saved = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
		assertFalse(TerraFluxConfigManager.get().seasonAnnouncementEnabled);
		assertTrue(TerraFluxConfigManager.get().survivalHintsEnabled);
		assertTrue(saved.get("survivalHintsEnabled").getAsBoolean());
		assertEquals(1, saved.get("seasonLengthDays").getAsInt());
		assertEquals(1, saved.get("blizzardHungerMultiplier").getAsDouble());
		assertEquals(0.75, saved.get("seasonalAmplitude").getAsDouble());
		assertFalse(TerraFluxConfigManager.get().roofCollapseEnabled);
	}

	@Test
	void failedReloadPreservesBytesAndPreviousSettings() throws IOException {
		Path path = directory.resolve("terraflux.json");
		Files.writeString(path, "{\"seasonLengthDays\":42,\"survivalHintsEnabled\":false}");
		assertTrue(TerraFluxConfigManager.loadFrom(path));
		var previous = TerraFluxConfigManager.get();
		assertEquals(42, previous.seasonLengthDays);
		assertFalse(previous.survivalHintsEnabled);
		assertTrue(previous.seasonAnnouncementEnabled);
		for (String invalid : new String[]{"{\"seasonAnnouncementEnabled\":\"false\"}", "{", "", "null", "[]", "{} {}", "{unquoted:1}",
				"{\"survivalHintsEnabled\":false,\"survivalHintsEnabled\":true}", "{\"survivalHintEnabled\":false}",
				"{\"survivalHintsEnabled\":False}", "{\"survivalHintsEnabled\":\"true\"}", "{\"survivalHintsEnabled\":1}",
				"{\"roofCollapseEnable\":false}", "{\"TICKS_PER_DAY\":1}",
				"{\"roofCollapseEnabled\":false,\"roofCollapseEnabled\":true}",
				"{\"roofCollapseEnabled\":TRUE}", "{\"roofCollapseEnabled\":FaLsE}",
				"{\"seasonLengthDays\":1.5}", "{\"seasonLengthDays\":2147483648}", "{\"seasonLengthDays\":\"12\"}",
				"{\"roofCollapseEnabled\":\"oops\"}", "{\"seasonalAmplitude\":null}", "{\"waterMoistureRadius\":{}}"}) {
			Files.writeString(path, invalid);
			byte[] before = Files.readAllBytes(path);
			assertFalse(TerraFluxConfigManager.loadFrom(path), invalid);
			assertArrayEquals(before, Files.readAllBytes(path));
			assertSame(previous, TerraFluxConfigManager.get());
			assertFalse(Files.exists(path.resolveSibling("terraflux.json.tmp")));
		}
	}

	@Test
	void loadsValidReadOnlyConfigWithoutReplacingIt() throws IOException {
		String json = "{\"roofCollapseEnabled\":false}";
		Path path = Files.writeString(directory.resolve("terraflux.json"), json);
		assertTrue(path.toFile().setReadOnly());
		boolean readOnly = !Files.isWritable(path); // Privileged users may still have write access.
		try {
			assertTrue(TerraFluxConfigManager.loadFrom(path));
			assertFalse(TerraFluxConfigManager.get().roofCollapseEnabled);
			if (readOnly) assertEquals(json, Files.readString(path));
		} finally {
			assertTrue(path.toFile().setWritable(true));
		}
	}

	@Test
	void failedNormalizationStillActivatesSanitizedSettings() throws IOException {
		String json = "{\"roofCollapseEnabled\":false,\"seasonLengthDays\":0}";
		Path path = Files.writeString(directory.resolve("terraflux.json"), json);
		// A writable file can still live in a directory that forbids creating a temp file.
		boolean changed = directory.toFile().setWritable(false, false);
		try {
			assertTrue(TerraFluxConfigManager.loadFrom(path));
			assertFalse(TerraFluxConfigManager.get().roofCollapseEnabled);
			assertEquals(1, TerraFluxConfigManager.get().seasonLengthDays);
			if (!Files.isWritable(directory)) assertEquals(json, Files.readString(path));
		} finally {
			if (changed) assertTrue(directory.toFile().setWritable(true));
		}
	}

	@Test
	void canonicalConfigIsNotRewritten() throws IOException {
		Path path = directory.resolve("terraflux.json");
		assertTrue(TerraFluxConfigManager.loadFrom(path));
		Files.setLastModifiedTime(path, FileTime.fromMillis(100000));
		var timestamp = Files.getLastModifiedTime(path);
		assertTrue(TerraFluxConfigManager.loadFrom(path));
		assertEquals(timestamp, Files.getLastModifiedTime(path));
	}

	@Test
	void readErrorKeepsCurrentSettings() {
		var previous = TerraFluxConfigManager.get();
		assertFalse(TerraFluxConfigManager.loadFrom(directory));
		assertTrue(Files.isDirectory(directory));
		assertSame(previous, TerraFluxConfigManager.get());
	}
}
