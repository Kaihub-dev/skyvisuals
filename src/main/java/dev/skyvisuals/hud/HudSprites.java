package dev.skyvisuals.hud;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.GpuImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Your own HUD animations, like the CaseOh one: put an animated {@code .gif}, or a folder of numbered {@code .png}
 * frames, in {@code config/skyvisuals/sprites/} and pick it in one of the four sprite slots (HUD settings). Each slot
 * can be sized, sped up and moved in the HUD editor. Frames are decoded in the background and freed when unused.
 */
public final class HudSprites {
	public static final int SLOTS = 4;
	public static final int MAX_FRAMES = 300;
	/** Frames are stored at most this tall (pixels); drawn size comes from the slot's size setting. */
	public static final int MAX_HEIGHT = 200;
	public static final int BASE_HEIGHT = 80;
	public static final String NONE = "(none)";
	private static final Loaded[] LOADED = new Loaded[SLOTS];
	private static int counter;

	private HudSprites() {}

	/** A decoded animation; {@code ids} are filled once uploaded on the render thread. */
	private static final class Loaded {
		final String file;
		volatile GifFrames.Decoded decoded;
		volatile String error;
		List<Identifier> ids;
		int[] endsAt;
		int w = 1;
		int h = 1;

		Loaded(String file) {
			this.file = file;
		}
	}

	public static Path folder() {
		return SkyVisualsClient.configManager().assetDir().resolve("sprites");
	}

	/** GIF files and frame folders found in the sprites folder, plus "(none)". */
	public static List<String> choices() {
		List<String> out = new ArrayList<>();
		out.add(NONE);
		if (SkyVisualsClient.configManager() == null) return out;
		try (Stream<Path> files = Files.list(folder())) {
			files.map(p -> p.getFileName().toString())
				.filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".gif") || Files.isDirectory(folder().resolve(n)))
				.sorted(String.CASE_INSENSITIVE_ORDER).forEach(out::add);
		} catch (IOException ignored) {
			// No folder yet: only "(none)".
		}
		return out;
	}

	public static SkyVisualsConfig.SpriteSlot slot(int index) {
		List<SkyVisualsConfig.SpriteSlot> list = SkyVisualsClient.cfg().hud.sprites;
		while (list.size() < SLOTS) list.add(new SkyVisualsConfig.SpriteSlot());
		return list.get(index);
	}

	public static boolean active(int index) {
		String f = slot(index).file;
		return f != null && !f.isEmpty() && !NONE.equals(f);
	}

	/** Frame index for a time given each frame's end time (cumulative ms). Pure (unit-tested). */
	public static int frameAt(long millis, int[] endsAt) {
		if (endsAt.length == 0) return 0;
		long t = Math.floorMod(millis, (long) endsAt[endsAt.length - 1]);
		for (int i = 0; i < endsAt.length; i++) if (t < endsAt[i]) return i;
		return endsAt.length - 1;
	}

	private static Loaded loaded(int index) {
		if (!active(index)) {
			free(index);
			return null;
		}
		String file = slot(index).file;
		Loaded l = LOADED[index];
		if (l == null || !l.file.equals(file)) {
			free(index);
			Loaded fresh = new Loaded(file);
			LOADED[index] = fresh;
			Path path = folder().resolve(file).normalize();
			CompletableFuture.runAsync(() -> {
				try {
					if (!path.startsWith(folder().normalize())) throw new IOException("outside the sprites folder");
					fresh.decoded = Files.isDirectory(path) ? readFolder(path) : GifFrames.read(path, MAX_FRAMES, MAX_HEIGHT);
				} catch (Exception e) {
					fresh.error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
					SkyVisualsClient.LOGGER.warn("Sprite {} could not be loaded: {}", file, fresh.error);
				}
			});
			return null;
		}
		if (l.ids == null && l.decoded != null) upload(l);
		return l.ids == null ? null : l;
	}

	/** Numbered PNG frames in a folder, 12 fps. */
	private static GifFrames.Decoded readFolder(Path dir) throws IOException {
		List<BufferedImage> frames = new ArrayList<>();
		List<Integer> delays = new ArrayList<>();
		try (Stream<Path> files = Files.list(dir)) {
			for (Path p : files.filter(f -> f.toString().toLowerCase(Locale.ROOT).endsWith(".png")).sorted().limit(MAX_FRAMES).toList()) {
				BufferedImage img = ImageIO.read(p.toFile());
				if (img == null) continue;
				frames.add(GifFrames.scale(img, MAX_HEIGHT));
				delays.add(83);
			}
		}
		if (frames.isEmpty()) throw new IOException("no .png frames in " + dir.getFileName());
		return new GifFrames.Decoded(frames, delays);
	}

	private static void upload(Loaded l) {
		GifFrames.Decoded d = l.decoded;
		l.decoded = null;
		List<Identifier> ids = new ArrayList<>();
		int[] ends = new int[d.frames().size()];
		int t = 0;
		for (int i = 0; i < d.frames().size(); i++) {
			BufferedImage img = d.frames().get(i);
			NativeImage n = new NativeImage(img.getWidth(), img.getHeight(), false);
			for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) n.setPixel(x, y, img.getRGB(x, y));
			Identifier id = SkyVisualsClient.id("sprite/" + counter++);
			Minecraft.getInstance().getTextureManager().register(id, new GpuImage("Sky Visuals sprite", n));
			ids.add(id);
			t += d.delaysMs().get(i);
			ends[i] = t;
		}
		l.w = d.frames().getFirst().getWidth();
		l.h = d.frames().getFirst().getHeight();
		l.endsAt = ends;
		l.ids = ids;
	}

	private static void free(int index) {
		Loaded l = LOADED[index];
		LOADED[index] = null;
		if (l != null && l.ids != null) for (Identifier id : l.ids) Minecraft.getInstance().getTextureManager().release(id);
	}

	/** Drawn size {w, h} of a slot at its size setting (a square placeholder until loaded). */
	public static int[] size(int index) {
		int h = Math.round(BASE_HEIGHT * slot(index).scale);
		Loaded l = LOADED[index];
		if (l == null || l.ids == null) return new int[] {h, h};
		return new int[] {Math.max(1, Math.round(h * l.w / (float) l.h)), h};
	}

	/** Load status for the settings page. */
	public static String status(int index) {
		if (!active(index)) return "";
		Loaded l = LOADED[index];
		if (l == null) return "Not loaded yet";
		if (l.error != null) return "Error: " + l.error;
		return l.ids == null ? "Loading..." : l.ids.size() + " frames";
	}

	public static void render(GuiGraphicsExtractor g, int index) {
		Minecraft mc = Minecraft.getInstance();
		Loaded l = loaded(index);
		if (l == null || mc.getDebugOverlay().showDebugScreen()) return;
		int[] base = HudLayout.sprite(index).base(g.guiWidth(), g.guiHeight());
		long time = (long) (Util.getMillis() * Math.max(0.05F, slot(index).speed));
		Identifier frame = l.ids.get(frameAt(time, l.endsAt));
		g.blit(RenderPipelines.GUI_TEXTURED, frame, base[0], base[1], 0f, 0f, base[2], base[3], l.w, l.h, l.w, l.h);
	}
}
