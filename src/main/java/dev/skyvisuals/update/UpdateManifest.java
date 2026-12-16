package dev.skyvisuals.update;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The published {@code update.json}: {@code {"version", "minecraft", "url", "sha256"}}. Parsing, version comparison
 * and download checks. Pure Java (unit-tested).
 */
public record UpdateManifest(String version, String minecraft, URI url, String sha256) {
	public static UpdateManifest parse(String json) {
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		String version = string(o, "version");
		String url = string(o, "url");
		String sha = string(o, "sha256").toLowerCase(Locale.ROOT);
		if (!version.matches("\\d+(\\.\\d+)*")) throw new IllegalArgumentException("bad version: " + version);
		if (!sha.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("sha256 must be 64 hex characters");
		URI uri = URI.create(url);
		if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("download url must be https");
		return new UpdateManifest(version, o.has("minecraft") ? string(o, "minecraft") : "", uri, sha);
	}

	private static String string(JsonObject o, String key) {
		if (!o.has(key) || !o.get(key).isJsonPrimitive()) throw new IllegalArgumentException("missing \"" + key + "\"");
		return o.get(key).getAsString().strip();
	}

	/** Numeric dotted comparison: 1.0.10 > 1.0.9. Non-numeric parts count as 0. */
	public static int compareVersions(String a, String b) {
		String[] x = a.split("[.+-]");
		String[] y = b.split("[.+-]");
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int c = Integer.compare(part(x, i), part(y, i));
			if (c != 0) return c;
		}
		return 0;
	}

	private static int part(String[] p, int i) {
		if (i >= p.length) return 0;
		try {
			return Integer.parseInt(p[i]);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** True when this manifest offers a newer version for the running Minecraft version. */
	public boolean isUpdateFor(String currentVersion, String minecraftVersion) {
		return compareVersions(version, currentVersion) > 0 && (minecraft.isEmpty() || minecraft.equals(minecraftVersion));
	}

	public static String sha256(Path file) throws IOException {
		try (InputStream in = Files.newInputStream(file)) {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] buf = new byte[65536];
			for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
			return HexFormat.of().formatHex(md.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Checks a downloaded jar: the hash matches and its fabric.mod.json is Sky Visuals at the promised version.
	 * Returns null when fine, else the reason.
	 */
	public String verify(Path jar) {
		try {
			if (!sha256(jar).equals(sha256)) return "SHA-256 does not match update.json";
			try (ZipFile zip = new ZipFile(jar.toFile())) {
				ZipEntry entry = zip.getEntry("fabric.mod.json");
				if (entry == null) return "not a Fabric mod";
				JsonObject meta = JsonParser.parseReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)).getAsJsonObject();
				if (!"skyvisuals".equals(meta.get("id").getAsString())) return "jar is not Sky Visuals";
				if (!version.equals(meta.get("version").getAsString())) return "jar version is " + meta.get("version").getAsString();
			}
			return null;
		} catch (IOException | RuntimeException e) {
			return "unreadable jar (" + e.getMessage() + ")";
		}
	}
}
