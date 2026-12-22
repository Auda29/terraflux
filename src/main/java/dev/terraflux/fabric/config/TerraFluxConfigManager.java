package dev.terraflux.fabric.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.terraflux.core.config.TerraFluxConfig;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.ReadOnlyFileSystemException;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.regex.Pattern;

public final class TerraFluxConfigManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("terraflux");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE_NAME = "terraflux.json";

	// Minecraft 1.21.1's Gson accepts mixed-case literals even with lenient parsing off.
	private static final Pattern BOOLEAN_LITERAL = Pattern.compile(":\\s*(true|false)", Pattern.CASE_INSENSITIVE);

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
		String original = null;
		try {
			if (!Files.notExists(path)) original = Files.readString(path);
			next = original == null ? new TerraFluxConfig() : read(original);
			next.sanitize();
		} catch (IOException | JsonParseException | NumberFormatException e) {
			LOGGER.error("Cannot read {}: {}. Keeping current settings and leaving the file untouched.",
					path.toAbsolutePath(), e.getMessage());
			return false;
		}
		String normalized = GSON.toJson(next);
		if (!normalized.equals(original)) {
			try {
				// A directory may allow replacement even when the file itself is read-only.
				if (original == null || Files.isWritable(path)) save(path, normalized);
				else LOGGER.warn("Loaded read-only {} without rewriting it.", path.toAbsolutePath());
			} catch (IOException | ReadOnlyFileSystemException e) {
				if (original == null) {
					LOGGER.error("Cannot create {}. Keeping current settings.", path.toAbsolutePath(), e);
					return false;
				}
				LOGGER.warn("Loaded {} but could not save normalized settings.", path.toAbsolutePath(), e);
			}
		}
		current = next;
		return true;
	}

	private static TerraFluxConfig read(String json) throws IOException {
		var settings = new JsonObject();
		var seen = new HashSet<String>();
		var booleans = BOOLEAN_LITERAL.matcher(json);
		try (JsonReader reader = new JsonReader(new StringReader(json))) {
			if (reader.peek() != JsonToken.BEGIN_OBJECT) throw new JsonSyntaxException("Expected a configuration object");
			reader.beginObject();
			while (reader.hasNext()) {
				String key = reader.nextName();
				if (!seen.add(key)) throw new JsonSyntaxException("Duplicate key " + key);
				Class<?> type = fieldType(key);
				JsonToken token = reader.peek();
				if (type == boolean.class && token == JsonToken.BOOLEAN) {
					boolean value = reader.nextBoolean();
					if (!booleans.find() || !Boolean.toString(value).equals(booleans.group(1))) {
						throw new JsonSyntaxException("Expected lowercase true or false for " + key);
					}
					settings.addProperty(key, value);
				} else if (type != boolean.class && token == JsonToken.NUMBER) {
					String number = reader.nextString();
					try {
						if (type == int.class) settings.addProperty(key, new BigDecimal(number).intValueExact());
						else settings.addProperty(key, Double.parseDouble(number));
					} catch (ArithmeticException | NumberFormatException e) {
						throw new JsonSyntaxException("Invalid number for " + key, e);
					}
				} else {
					throw new JsonSyntaxException("Expected " + type.getName() + " for " + key + ", got " + token);
				}
			}
			reader.endObject();
			if (reader.peek() != JsonToken.END_DOCUMENT) throw new JsonSyntaxException("Trailing configuration data");
			return GSON.fromJson(settings, TerraFluxConfig.class);
		}
	}

	private static Class<?> fieldType(String key) {
		try {
			var field = TerraFluxConfig.class.getField(key);
			if (!Modifier.isStatic(field.getModifiers())) return field.getType();
		} catch (NoSuchFieldException ignored) {
			// Static constants and undeclared names are both invalid settings.
		}
		throw new JsonSyntaxException("Unknown key " + key);
	}

	private static void save(Path path, String json) throws IOException {
		Path parent = path.toAbsolutePath().getParent();
		Files.createDirectories(parent);
		Path temp = Files.createTempFile(parent, FILE_NAME + ".", ".tmp");
		try {
			Files.writeString(temp, json);
			try {
				Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				LOGGER.warn("Atomic move unavailable for {}. Using non-atomic replacement.", path.toAbsolutePath());
				Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp);
		}
	}
}
