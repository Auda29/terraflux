package dev.terraflux.fabric.config;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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
		assertEquals(12, defaults.get("seasonLengthDays").getAsInt());
		assertEquals(3, defaults.get("roofSupportRadius").getAsInt());
		assertEquals(16, defaults.get("avalancheBudgetPerTick").getAsInt());

		Files.writeString(temp, "interrupted write");
		Files.writeString(path, """
				{"seasonLengthDays":0,"blizzardHungerMultiplier":-1,"seasonalAmplitude":1e999,"roofCollapseEnabled":false}
				""");
		assertTrue(TerraFluxConfigManager.loadFrom(path));
		assertFalse(Files.exists(temp));
		var saved = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
		assertEquals(1, saved.get("seasonLengthDays").getAsInt());
		assertEquals(1, saved.get("blizzardHungerMultiplier").getAsDouble());
		assertEquals(0.75, saved.get("seasonalAmplitude").getAsDouble());
		assertFalse(TerraFluxConfigManager.get().roofCollapseEnabled);
	}

	@Test
	void failedReloadPreservesBytesAndPreviousSettings() throws IOException {
		Path path = directory.resolve("terraflux.json");
		Files.writeString(path, "{\"seasonLengthDays\":42}");
		assertTrue(TerraFluxConfigManager.loadFrom(path));
		var previous = TerraFluxConfigManager.get();
		assertEquals(42, previous.seasonLengthDays);
		for (String invalid : new String[]{"{", "", "null", "[]", "{} {}", "{unquoted:1}",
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
	void blockedTempFileLeavesExistingFileAndSettingsIntact() throws IOException {
		Path path = directory.resolve("terraflux.json");
		Path temp = Files.createDirectory(path.resolveSibling("terraflux.json.tmp"));
		Files.writeString(path, "{\"seasonLengthDays\":10}");
		var previous = TerraFluxConfigManager.get();
		assertFalse(TerraFluxConfigManager.loadFrom(path));
		assertSame(previous, TerraFluxConfigManager.get());
		assertEquals("{\"seasonLengthDays\":10}", Files.readString(path));
		assertTrue(Files.isDirectory(temp));
	}

	@Test
	void readErrorKeepsCurrentSettings() {
		var previous = TerraFluxConfigManager.get();
		assertFalse(TerraFluxConfigManager.loadFrom(directory));
		assertTrue(Files.isDirectory(directory));
		assertSame(previous, TerraFluxConfigManager.get());
	}
}
