package dev.skyvisuals.sky;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxMode;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxSettings;
import dev.skyvisuals.render.GpuImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Loads and caches sky textures from {@code config/skyvisuals/}. Images are decoded and uploaded on the render thread
 * the first time they are needed; anything missing or unreadable logs one warning and the vanilla sky is used.
 * Textures are registered with the TextureManager so the settings screen can show thumbnails.
 */
public final class SkyboxManager {
	private static final Map<String, GpuImage> IMAGES = new HashMap<>();
	private static final Map<String, Identifier> IDS = new HashMap<>();
	private static final Map<String, List<GpuImage>> SEQUENCES = new HashMap<>();
	private static final Set<String> FAILED = new HashSet<>();
	private static final Pattern NUMBER = Pattern.compile("(\\d+)");
	private static GpuImage cloudNoise;
	private static long sequenceBytes;
	private static String sequenceStatus = "";
	private static int idCounter;

	private SkyboxManager() {}

	/** The resolved sky for the current dimension, or null for vanilla. */
	public static SkyboxSettings active() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return null;
		return SkyboxSelector.select(SkyVisualsClient.cfg().skybox, mc.level.dimension().identifier().toString());
	}

	/** Drop every loaded texture (after paths or modes change). */
	public static void invalidate() {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			IDS.values().forEach(id -> mc.getTextureManager().release(id));
			IDS.clear();
			IMAGES.clear();
			SEQUENCES.values().forEach(list -> list.forEach(GpuImage::close));
			SEQUENCES.clear();
			FAILED.clear();
			sequenceBytes = 0;
			sequenceStatus = "";
		});
	}

	public static GpuImage image(String relativePath) {
		if (relativePath == null || relativePath.isBlank()) return null;
		String key = relativePath.trim();
		GpuImage cached = IMAGES.get(key);
		if (cached != null || FAILED.contains(key)) return cached;
		Path file = SkyVisualsClient.configManager().assetDir().resolve(key).normalize();
		GpuImage img = load(file);
		if (img == null) {
			FAILED.add(key);
			return null;
		}
		if (img.width != img.height * 2 && !SkyboxSelector.isGrid(SkyVisualsConfig.ImageLayout.AUTO, img.width, img.height)) {
			SkyVisualsClient.LOGGER.warn("Sky image {} is {}x{}; expected a 2:1 panorama or a 3:2 resource-pack face grid", file, img.width, img.height);
		}
		Identifier id = SkyVisualsClient.id("sky/" + (idCounter++));
		Minecraft.getInstance().getTextureManager().register(id, img);
		IDS.put(key, id);
		IMAGES.put(key, img);
		return img;
	}

	/** Texture id for thumbnails, or null if not loaded. */
	public static Identifier textureId(String relativePath) {
		if (relativePath == null) return null;
		image(relativePath);
		return IDS.get(relativePath.trim());
	}

	/** Frames of a sequence, preloaded up to the configured memory cap. */
	public static List<GpuImage> frames(String folder) {
		if (folder == null || folder.isBlank()) return List.of();
		String key = folder.trim();
		List<GpuImage> cached = SEQUENCES.get(key);
		if (cached != null) return cached;
		if (FAILED.contains(key)) return List.of();
		Path dir = SkyVisualsClient.configManager().assetDir().resolve(key).normalize();
		List<Path> files;
		try (Stream<Path> s = Files.list(dir)) {
			files = s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
				.sorted(Comparator.comparingLong(SkyboxManager::frameNumber).thenComparing(Path::toString))
				.toList();
		} catch (IOException e) {
			SkyVisualsClient.LOGGER.warn("Sky frame folder {} not found; using the vanilla sky", dir);
			FAILED.add(key);
			return List.of();
		}
		long cap = SkyVisualsClient.cfg().skybox.maxFrameMemoryMb * 1024L * 1024L;
		List<GpuImage> frames = new ArrayList<>();
		long bytes = 0;
		for (Path f : files) {
			GpuImage img = load(f);
			if (img == null) continue;
			if (bytes + img.bytes() > cap && !frames.isEmpty()) {
				img.close();
				SkyVisualsClient.LOGGER.warn("Sky frame memory cap ({} MiB) reached: loaded {} of {} frames from {}",
					SkyVisualsClient.cfg().skybox.maxFrameMemoryMb, frames.size(), files.size(), dir);
				break;
			}
			bytes += img.bytes();
			frames.add(img);
		}
		if (frames.isEmpty()) {
			SkyVisualsClient.LOGGER.warn("No readable .png frames in {}; using the vanilla sky", dir);
			FAILED.add(key);
			return List.of();
		}
		sequenceBytes += bytes;
		sequenceStatus = String.format(Locale.ROOT, "%d frames, %.1f MiB GPU", frames.size(), bytes / 1048576.0);
		SkyVisualsClient.LOGGER.info("Loaded sky frame sequence {}: {}", dir, sequenceStatus);
		SEQUENCES.put(key, frames);
		return frames;
	}

	public static String sequenceStatus() {
		return sequenceStatus;
	}

	/** Tileable cloud noise for the Sunset Clouds preset, generated once at runtime (no bundled image). */
	public static GpuImage cloudNoise() {
		if (cloudNoise == null) {
			cloudNoise = new GpuImage("skyvisuals cloud noise", CloudNoise.generate(256, 1337L));
		}
		return cloudNoise;
	}

	private static GpuImage load(Path file) {
		if (!Files.isRegularFile(file)) {
			SkyVisualsClient.LOGGER.warn("Sky image {} not found; using the vanilla sky", file);
			return null;
		}
		try (InputStream in = Files.newInputStream(file)) {
			NativeImage image = NativeImage.read(in);
			return new GpuImage("skyvisuals " + file.getFileName(), image);
		} catch (IOException | RuntimeException e) {
			SkyVisualsClient.LOGGER.warn("Sky image {} could not be read ({}); using the vanilla sky", file, e.getMessage());
			return null;
		}
	}

	static long frameNumber(Path p) {
		Matcher m = NUMBER.matcher(p.getFileName().toString());
		long last = Long.MAX_VALUE;
		while (m.find()) {
			try {
				last = Long.parseLong(m.group(1));
			} catch (NumberFormatException ignored) {
				// keep previous
			}
		}
		return last;
	}

	/** Whether the settings have everything they need loaded; false means draw the vanilla sky. */
	public static boolean ready(SkyboxSettings s) {
		return switch (s.mode) {
			case STATIC, SCROLL -> image(s.staticImagePath) != null;
			case FRAME_SEQUENCE -> !frames(s.frameFolderPath).isEmpty();
			case DAY_NIGHT_BLEND -> image(s.dayImagePath) != null && image(s.nightImagePath) != null;
			case PRESET -> true;
		};
	}
}
