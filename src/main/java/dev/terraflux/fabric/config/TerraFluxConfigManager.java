package dev.terraflux.fabric.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.terraflux.core.config.TerraFluxConfig;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TerraFluxConfigManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("terraflux");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE_NAME = "terraflux.json";

	private static TerraFluxConfig current = new TerraFluxConfig();

	private TerraFluxConfigManager() {
	}

	public static TerraFluxConfig get() {
		return current;
	}

	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				TerraFluxConfig loaded = GSON.fromJson(reader, TerraFluxConfig.class);
				if (loaded != null) {
					current = loaded;
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to read {}, falling back to defaults", path, e);
				current = new TerraFluxConfig();
			}
		} else {
			current = new TerraFluxConfig();
		}
		save(path);
	}

	private static void save(Path path) {
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path)) {
				GSON.toJson(current, writer);
			}
		} catch (IOException e) {
			LOGGER.warn("Failed to write {}", path, e);
		}
	}
}
