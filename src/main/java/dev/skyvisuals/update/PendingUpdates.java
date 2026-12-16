package dev.skyvisuals.update;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The files the updater keeps in the mods folder: {@code skyvisuals-<version>.jar.pending} (a verified download that
 * Fabric ignores), {@code .pending.part} (a download in progress) and {@code .jar.old} (the previous jar while it is
 * being replaced). Pure Java (unit-tested).
 */
public final class PendingUpdates {
	private static final Pattern PENDING = Pattern.compile("skyvisuals-(\\d+(?:\\.\\d+)*)\\.jar\\.pending");

	private PendingUpdates() {}

	/** The version in a pending file name, or null when the name is not one. */
	public static @Nullable String versionOf(String fileName) {
		Matcher m = PENDING.matcher(fileName);
		return m.matches() ? m.group(1) : null;
	}

	public static String fileName(String version) {
		return "skyvisuals-" + version + ".jar.pending";
	}

	/** The newest pending download in {@code dir}, or null. */
	public static @Nullable Path newest(Path dir) {
		Path best = null;
		String bestVersion = null;
		for (Path p : list(dir)) {
			String v = versionOf(p.getFileName().toString());
			if (v != null && (bestVersion == null || UpdateManifest.compareVersions(v, bestVersion) > 0)) {
				best = p;
				bestVersion = v;
			}
		}
		return best;
	}

	/**
	 * Cleans the mods folder: unfinished downloads, leftover {@code .jar.old} files, and every pending download that is
	 * not newer than {@code current} or not the newest one. Returns the pending download that is left, or null.
	 */
	public static @Nullable Path tidy(Path dir, String current) {
		Path newest = newest(dir);
		if (newest != null && UpdateManifest.compareVersions(versionOf(newest.getFileName().toString()), current) <= 0) newest = null;
		for (Path p : list(dir)) {
			String name = p.getFileName().toString();
			String lower = name.toLowerCase(Locale.ROOT);
			boolean stale = lower.startsWith("skyvisuals") && (lower.endsWith(".pending.part") || lower.endsWith(".jar.old"));
			boolean outdated = versionOf(name) != null && !p.equals(newest);
			if (stale || outdated) {
				try {
					Files.deleteIfExists(p);
				} catch (IOException ignored) {
					// In use or read-only: tried again at the next start.
				}
			}
		}
		return newest;
	}

	private static List<Path> list(Path dir) {
		try (Stream<Path> files = Files.list(dir)) {
			return files.filter(Files::isRegularFile).toList();
		} catch (IOException e) {
			return new ArrayList<>();
		}
	}
}
