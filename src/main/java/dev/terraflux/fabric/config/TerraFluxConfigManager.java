package dev.terraflux.fabric.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.terraflux.core.config.TerraFluxConfig;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class TerraFluxConfigManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("terraflux");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE_NAME = "terraflux.json";

	private static volatile TerraFluxConfig current = new TerraFluxConfig();

	private TerraFluxConfigManager() {
	}

	public static TerraFluxConfig get() {
		return current;
	}

	public static void load() {
		reload();
	}

	public static boolean reload() {
		return loadFrom(FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME));
	}

	static synchronized boolean loadFrom(Path path) {
		TerraFluxConfig next;
		try {
			next = Files.notExists(path) ? new TerraFluxConfig() : read(path);
			next.sanitize();
		} catch (IOException | JsonParseException | ArithmeticException | NumberFormatException e) {
			LOGGER.error("Cannot read {}. Keeping the current settings and leaving the file untouched.", path.toAbsolutePath(), e);
			return false;
		}
		try {
			save(path, next);
		} catch (IOException e) {
			LOGGER.error("Cannot write {}. Keeping the current settings.", path.toAbsolutePath(), e);
			return false;
		}
		current = next;
		return true;
	}

	private static TerraFluxConfig read(Path path) throws IOException {
		// Read strictly: Gson's convenience parser accepts malformed JSON and coerces strings.
		try (JsonReader reader = new JsonReader(Files.newBufferedReader(path))) {
			JsonElement root = GSON.getAdapter(JsonElement.class).read(reader);
			if (!root.isJsonObject() || reader.peek() != JsonToken.END_DOCUMENT) {
				throw new JsonSyntaxException("Expected a single configuration object");
			}
			var settings = root.getAsJsonObject();
			for (var field : TerraFluxConfig.class.getFields()) {
				if (Modifier.isStatic(field.getModifiers())) continue;
				JsonElement value = settings.get(field.getName());
				if (value == null) continue;
				boolean flag = field.getType() == boolean.class;
				if (!value.isJsonPrimitive() || (flag ? !value.getAsJsonPrimitive().isBoolean()
						: !value.getAsJsonPrimitive().isNumber())) {
					throw new JsonSyntaxException("Invalid type for " + field.getName());
				}
				// Gson's tree adapter would silently truncate fractional or overflowing integers.
				if (field.getType() == int.class) value.getAsBigDecimal().intValueExact();
			}
			return GSON.fromJson(settings, TerraFluxConfig.class);
		}
	}

	private static void save(Path path, TerraFluxConfig config) throws IOException {
		Files.createDirectories(path.toAbsolutePath().getParent());
		Path temp = path.resolveSibling(path.getFileName() + ".tmp");
		// Discard an interrupted write without following a link or deleting a directory.
		if (Files.isRegularFile(temp, LinkOption.NOFOLLOW_LINKS)) Files.delete(temp);
		Files.createFile(temp);
		try {
			Files.writeString(temp, GSON.toJson(config));
			try {
				Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp);
		}
	}
}
