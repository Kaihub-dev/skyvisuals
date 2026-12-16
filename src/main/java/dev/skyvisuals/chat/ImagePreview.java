package dev.skyvisuals.chat;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.GpuImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Image previews for chat links. Only https links that end in an image extension or point at a few well-known image
 * hosts are fetched, only while you hover them with chat open, at most 8 MB, and the image is shown only to you.
 * Fetching an image does tell that host your IP address, like opening the link would; the option is off by default.
 */
public final class ImagePreview {
	private static final long MAX_BYTES = 8L * 1024 * 1024;
	private static final int MAX_SIDE = 512;
	private static final int CACHE = 24;
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
		.connectTimeout(Duration.ofSeconds(6)).build();

	private static final class Entry {
		volatile BufferedImage decoded;
		volatile String error;
		Identifier id;
		int w;
		int h;
	}

	private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>(16, 0.75F, true);
	private static int counter;

	private ImagePreview() {}

	/** True for https links that look like images. Pure (unit-tested). */
	public static boolean isImageLink(URI uri) {
		if (uri == null || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) return false;
		String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
		String host = uri.getHost().toLowerCase(Locale.ROOT);
		if (path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".gif") || path.endsWith(".bmp")) return true;
		return host.equals("i.imgur.com") || host.equals("cdn.discordapp.com") || host.equals("media.discordapp.net");
	}

	/** Draws the preview (or a loading/error note) next to the mouse. Starts the download on first hover. */
	public static void render(GuiGraphicsExtractor g, Font font, URI uri, int mouseX, int mouseY) {
		String key = uri.toString();
		Entry e = ENTRIES.get(key);
		if (e == null) {
			e = new Entry();
			ENTRIES.put(key, e);
			trim();
			load(uri, e);
		}
		if (e.id == null && e.decoded != null) upload(e);
		String note = e.error != null ? "Preview failed: " + e.error : e.id == null ? "Loading preview..." : null;
		int sw = g.guiWidth();
		int sh = g.guiHeight();
		if (note != null) {
			int w = font.width(note) + 10;
			int x = Math.min(mouseX + 8, sw - w - 2);
			int y = Math.max(2, mouseY - 22);
			Draw.panel(g, x, y, w, 14, 5, Draw.PANEL, Draw.BORDER);
			g.text(font, note, x + 5, y + 3, e.error != null ? Draw.ERROR : Draw.TEXT_DIM, false);
			return;
		}
		float scale = Math.min(1, Math.min((sw * 0.45F) / e.w, (sh * 0.55F) / e.h));
		int w = Math.max(1, Math.round(e.w * scale));
		int h = Math.max(1, Math.round(e.h * scale));
		int x = Math.min(mouseX + 10, sw - w - 6);
		int y = Math.max(4, Math.min(mouseY - h - 10, sh - h - 6));
		g.nextStratum();
		Draw.panel(g, x - 3, y - 3, w + 6, h + 6, 6, Draw.PANEL_SOLID, Draw.BORDER);
		g.blit(RenderPipelines.GUI_TEXTURED, e.id, x, y, 0f, 0f, w, h, e.w, e.h, e.w, e.h);
	}

	private static void load(URI uri, Entry e) {
		CompletableFuture.runAsync(() -> {
			try {
				HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).header("User-Agent", "Mozilla/5.0").GET().build();
				HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
				if (res.statusCode() / 100 != 2) throw new IllegalStateException("HTTP " + res.statusCode());
				byte[] bytes;
				try (InputStream in = res.body()) {
					bytes = in.readNBytes((int) MAX_BYTES + 1);
				}
				if (bytes.length > MAX_BYTES) throw new IllegalStateException("image over 8 MB");
				BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
				if (img == null) throw new IllegalStateException("not an image");
				e.decoded = downscale(img);
			} catch (Exception ex) {
				e.error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
			}
		});
	}

	private static BufferedImage downscale(BufferedImage img) {
		int w = img.getWidth();
		int h = img.getHeight();
		float s = Math.min(1, MAX_SIDE / (float) Math.max(w, h));
		int nw = Math.max(1, Math.round(w * s));
		int nh = Math.max(1, Math.round(h * s));
		BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
		var gfx = out.createGraphics();
		gfx.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		gfx.drawImage(img, 0, 0, nw, nh, null);
		gfx.dispose();
		return out;
	}

	private static void upload(Entry e) {
		BufferedImage img = e.decoded;
		e.decoded = null;
		NativeImage n = new NativeImage(img.getWidth(), img.getHeight(), false);
		for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) n.setPixel(x, y, img.getRGB(x, y));
		e.w = img.getWidth();
		e.h = img.getHeight();
		e.id = SkyVisualsClient.id("chat_image/" + counter++);
		Minecraft.getInstance().getTextureManager().register(e.id, new GpuImage("Sky Visuals chat image", n));
	}

	private static void trim() {
		while (ENTRIES.size() > CACHE) {
			var it = ENTRIES.entrySet().iterator();
			Entry old = it.next().getValue();
			it.remove();
			if (old.id != null) Minecraft.getInstance().getTextureManager().release(old.id);
		}
	}
}
