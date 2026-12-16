package dev.skyvisuals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Loads and saves {@link SkyVisualsConfig}. Holds the single live instance that rendering code reads every frame,
 * so edits made in the settings screen apply immediately. Pure Java: the paths are injected, which keeps it testable.
 */
public final class ConfigManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("Sky Visuals");
	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path file;
	private final Path assetDir;
	private SkyVisualsConfig config = new SkyVisualsConfig();

	/**
	 * @param file     JSON file, normally {@code config/skyvisuals.json}
	 * @param assetDir folder for user fonts and skies, normally {@code config/skyvisuals/}
	 */
	public ConfigManager(Path file, Path assetDir) {
		this.file = file;
		this.assetDir = assetDir;
	}

	public SkyVisualsConfig get() {
		return config;
	}

	public Path file() {
		return file;
	}

	public Path assetDir() {
		return assetDir;
	}

	/** Load from disk. A missing file writes defaults; a broken file is backed up to *.bak and replaced. */
	public SkyVisualsConfig load() {
		try {
			Files.createDirectories(assetDir);
		} catch (IOException e) {
			LOGGER.warn("Could not create {}", assetDir, e);
		}
		if (!Files.exists(file)) {
			config = new SkyVisualsConfig();
			save();
			return config;
		}
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			SkyVisualsConfig loaded = GSON.fromJson(reader, SkyVisualsConfig.class);
			config = (loaded == null ? new SkyVisualsConfig() : loaded).sanitize();
		} catch (IOException | JsonParseException | IllegalStateException e) {
			LOGGER.warn("Config file {} is invalid ({}); backing it up and using defaults", file, e.getMessage());
			try {
				Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored) {
				// best effort
			}
			config = new SkyVisualsConfig();
			save();
		}
		return config;
	}

	public void save() {
		config.sanitize();
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(config, writer);
			}
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (java.nio.file.AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			LOGGER.error("Could not save config to {}", file, e);
		}
	}

	/** Replace the live config with the given one (used by "discard changes"). */
	public void set(SkyVisualsConfig newConfig) {
		this.config = newConfig.sanitize();
	}

	public static SkyVisualsConfig copy(SkyVisualsConfig c) {
		return GSON.fromJson(GSON.toJson(c), SkyVisualsConfig.class).sanitize();
	}

	public static boolean sameContent(SkyVisualsConfig a, SkyVisualsConfig b) {
		return GSON.toJson(a).equals(GSON.toJson(b));
	}
}
