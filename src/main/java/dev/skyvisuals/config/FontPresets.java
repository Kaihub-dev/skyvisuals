package dev.skyvisuals.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Font preset names and the custom-font fallback rule. Pure Java (unit-tested).
 * <p>
 * Presets map to font definitions shipped in {@code assets/skyvisuals/font/}. "custom" loads a user TTF from the
 * config folder; if that file is missing or not a TrueType font we fall back to the vanilla font.
 */
public final class FontPresets {
	public static final String DEFAULT = "default";
	public static final String SANS = "sans";
	public static final String MONOSPACE = "monospace";
	public static final String SERIF = "serif";
	public static final String CUSTOM = "custom";
	public static final List<String> NAMES = List.of(DEFAULT, SANS, MONOSPACE, SERIF, CUSTOM);

	private FontPresets() {}

	public static String normalize(String name) {
		if (name == null) return DEFAULT;
		String n = name.trim().toLowerCase(Locale.ROOT);
		return NAMES.contains(n) ? n : DEFAULT;
	}

	/** Result of resolving a preset: the font id path under the skyvisuals namespace (null = vanilla font). */
	public record Resolution(String fontId, String warning) {
		public boolean isVanilla() {
			return fontId == null;
		}
	}

	public enum CustomFontStatus { OK, EMPTY_PATH, MISSING, NOT_TRUETYPE, UNREADABLE }

	public static Resolution resolve(String family, Path configDir, String customPath) {
		return switch (normalize(family)) {
			case SANS -> new Resolution("sans", null);
			case MONOSPACE -> new Resolution("mono", null);
			case SERIF -> new Resolution("serif", null);
			case CUSTOM -> {
				CustomFontStatus status = checkCustomFont(configDir, customPath);
				yield status == CustomFontStatus.OK
					? new Resolution("custom", null)
					: new Resolution(null, describe(status, configDir, customPath));
			}
			default -> new Resolution(null, null);
		};
	}

	public static Path customFontFile(Path configDir, String customPath) {
		return configDir.resolve(customPath == null ? "" : customPath.trim()).normalize();
	}

	public static CustomFontStatus checkCustomFont(Path configDir, String customPath) {
		if (customPath == null || customPath.isBlank()) return CustomFontStatus.EMPTY_PATH;
		Path file;
		try {
			file = customFontFile(configDir, customPath);
		} catch (RuntimeException e) {
			return CustomFontStatus.MISSING;
		}
		if (!Files.isRegularFile(file)) return CustomFontStatus.MISSING;
		try (InputStream in = Files.newInputStream(file)) {
			byte[] magic = in.readNBytes(4);
			return isTrueTypeMagic(magic) ? CustomFontStatus.OK : CustomFontStatus.NOT_TRUETYPE;
		} catch (IOException e) {
			return CustomFontStatus.UNREADABLE;
		}
	}

	/** Minecraft's FreeType loader only accepts TrueType outlines: 0x00010000 or "true". "OTTO" (CFF) is rejected. */
	public static boolean isTrueTypeMagic(byte[] m) {
		if (m == null || m.length < 4) return false;
		boolean v1 = m[0] == 0 && m[1] == 1 && m[2] == 0 && m[3] == 0;
		boolean apple = m[0] == 't' && m[1] == 'r' && m[2] == 'u' && m[3] == 'e';
		return v1 || apple;
	}

	public static String describe(CustomFontStatus status, Path configDir, String customPath) {
		String where = customPath == null || customPath.isBlank() ? "(empty path)" : customFontFile(configDir, customPath).toString();
		return switch (status) {
			case OK -> null;
			case EMPTY_PATH -> "Custom font path is empty; using the default font";
			case MISSING -> "Custom font file not found: " + where + "; using the default font";
			case NOT_TRUETYPE -> "Custom font is not a TrueType (.ttf) file: " + where + "; using the default font";
			case UNREADABLE -> "Custom font could not be read: " + where + "; using the default font";
		};
	}
}
