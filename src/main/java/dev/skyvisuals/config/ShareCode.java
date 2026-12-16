package dev.skyvisuals.config;

import com.google.gson.JsonParseException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Settings as one line of text to send to a friend: {@code SV1:} and the gzipped settings JSON in base64.
 * Personal values never leave the computer: the Hypixel API key, the command whitelist, the Discord application,
 * slot locks and your item names are left at their defaults in a code, and an imported code keeps your own.
 */
public final class ShareCode {
	public static final String PREFIX = "SV1:";
	/** Largest settings JSON a code may unpack to; a real one is a few kilobytes. */
	private static final int MAX_JSON = 1 << 20;

	private ShareCode() {}

	public static String export(SkyVisualsConfig config) {
		SkyVisualsConfig shared = ConfigManager.copy(config);
		keepLocal(new SkyVisualsConfig(), shared);
		byte[] json = ConfigManager.GSON.toJson(shared).getBytes(StandardCharsets.UTF_8);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
			gzip.write(json);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
	}

	/** The settings in a code, with {@code local}'s personal values kept. Throws with a short reason when the code is not valid. */
	public static SkyVisualsConfig read(String code, SkyVisualsConfig local) {
		String c = code == null ? "" : code.strip();
		if (!c.startsWith(PREFIX)) throw new IllegalArgumentException("That is not a Sky Visuals share code (it starts with " + PREFIX + ")");
		byte[] packed;
		try {
			packed = Base64.getUrlDecoder().decode(c.substring(PREFIX.length()).replaceAll("\\s", ""));
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("The code is cut off or has wrong characters");
		}
		String json;
		try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(packed))) {
			byte[] data = in.readNBytes(MAX_JSON + 1);
			if (data.length > MAX_JSON) throw new IllegalArgumentException("The code is too large");
			json = new String(data, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new IllegalArgumentException("The code is cut off or damaged");
		}
		SkyVisualsConfig read;
		try {
			read = ConfigManager.GSON.fromJson(json, SkyVisualsConfig.class);
		} catch (JsonParseException | IllegalStateException e) {
			throw new IllegalArgumentException("The code does not hold Sky Visuals settings");
		}
		if (read == null) throw new IllegalArgumentException("The code is empty");
		read.sanitize();
		keepLocal(local, read);
		return read.sanitize();
	}

	/** Copies the personal values from {@code from} into {@code to}. */
	static void keepLocal(SkyVisualsConfig from, SkyVisualsConfig to) {
		to.commands.hypixelApiKey = from.commands.hypixelApiKey;
		to.commands.whitelist = from.commands.whitelist;
		to.discord.applicationId = from.discord.applicationId;
		to.slotLocks = ConfigManager.GSON.fromJson(ConfigManager.GSON.toJson(from.slotLocks), SkyVisualsConfig.SlotLocks.class);
		to.skyblock.itemNames = new LinkedHashMap<>(from.skyblock.itemNames);
	}
}
