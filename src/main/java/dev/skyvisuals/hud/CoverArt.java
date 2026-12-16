package dev.skyvisuals.hud;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.render.GpuImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * The cover of the playing song as a texture. {@code art} is a file the Windows helper wrote or an https address
 * (Linux, macOS). Loaded off the render thread (PNG or JPEG, center-cropped and scaled to {@value #SIZE} px), then
 * uploaded on it; only the current cover is kept. Render thread only, except the loading task.
 */
public final class CoverArt {
	static final int SIZE = 96;
	private static final long MAX_BYTES = 4 << 20;
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
		.followRedirects(HttpClient.Redirect.NORMAL).build();

	private static String wanted = "";
	private static String shownKey = "";
	private static Identifier shown;
	private static int counter;
	private static int shownColor;

	private CoverArt() {}

	/** The main colour of the cover {@link #get} last returned for {@code art} (opaque ARGB), or 0 when there is none. */
	public static int color(String art) {
		return art != null && art.equals(shownKey) && shown != null ? shownColor : 0;
	}

	/**
	 * The colour a cover reads as: pixels weighted by how saturated and bright they are (so a colourful detail beats
	 * a big grey or black area), then brightened so it shows on the dark card. Pure (unit-tested).
	 */
	public static int mainColor(int[] argb) {
		double r = 0, g = 0, b = 0, total = 0;
		for (int p : argb) {
			if ((p >>> 24) < 128) continue;
			int pr = p >> 16 & 255, pg = p >> 8 & 255, pb = p & 255;
			int max = Math.max(pr, Math.max(pg, pb));
			int min = Math.min(pr, Math.min(pg, pb));
			double sat = max == 0 ? 0 : (max - min) / (double) max;
			double w = 0.02 + sat * sat * (max / 255.0);
			r += pr * w;
			g += pg * w;
			b += pb * w;
			total += w;
		}
		if (total == 0) return 0;
		r /= total;
		g /= total;
		b /= total;
		double peak = Math.max(r, Math.max(g, b));
		double lift = peak < 1 ? 1 : Math.max(1, 200 / peak);
		return 0xFF000000 | (int) Math.min(255, r * lift) << 16 | (int) Math.min(255, g * lift) << 8 | (int) Math.min(255, b * lift);
	}

	/** The texture for {@code art}, or null while it loads, when there is none, or when it could not be read. */
	public static Identifier get(String art) {
		if (art == null || art.isEmpty()) return null;
		if (art.equals(shownKey)) return shown;
		if (!art.equals(wanted)) {
			wanted = art;
			CompletableFuture.supplyAsync(() -> load(art), Util.ioPool()).whenComplete((img, err) -> {
				if (err != null) SkyVisualsClient.LOGGER.debug("Cover could not be loaded", err);
				Minecraft.getInstance().execute(() -> show(art, img));
			});
		}
		return null;
	}

	private static void show(String art, NativeImage img) {
		if (!art.equals(wanted)) {
			if (img != null) img.close();
			return;
		}
		var textures = Minecraft.getInstance().getTextureManager();
		if (shown != null) textures.release(shown);
		shown = null;
		shownKey = art;
		shownColor = 0;
		if (img == null) return;
		int[] argb = new int[SIZE * SIZE];
		for (int i = 0; i < argb.length; i++) argb[i] = img.getPixel(i % SIZE, i / SIZE);
		shownColor = mainColor(argb);
		shown = SkyVisualsClient.id("dynamic/cover_" + counter++);
		textures.register(shown, new GpuImage("Sky Visuals cover", img));
	}

	private static NativeImage load(String art) {
		try {
			byte[] bytes = art.startsWith("https://") ? download(art) : Files.readAllBytes(Path.of(art));
			return bytes == null || bytes.length == 0 ? null : decode(bytes);
		} catch (IOException | RuntimeException e) {
			SkyVisualsClient.LOGGER.debug("Cover could not be read", e);
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}

	private static byte[] download(String url) throws IOException, InterruptedException {
		HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build();
		HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
		try (InputStream in = res.body()) {
			if (res.statusCode() != 200) return null;
			byte[] b = in.readNBytes((int) MAX_BYTES + 1);
			return b.length > MAX_BYTES ? null : b;
		}
	}

	/** PNG or JPEG through STB (Minecraft's own reader takes PNG only), cropped square and box-scaled. */
	private static NativeImage decode(byte[] bytes) throws IOException {
		ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			buf.put(bytes).flip();
			IntBuffer w = stack.mallocInt(1);
			IntBuffer h = stack.mallocInt(1);
			IntBuffer comp = stack.mallocInt(1);
			ByteBuffer px = STBImage.stbi_load_from_memory(buf, w, h, comp, 4);
			if (px == null) throw new IOException("Could not decode cover: " + STBImage.stbi_failure_reason());
			try {
				int[] rgba = new int[w.get(0) * h.get(0)];
				px.order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(rgba);
				int[] out = scale(rgba, w.get(0), h.get(0), SIZE);
				NativeImage img = new NativeImage(SIZE, SIZE, false);
				for (int i = 0; i < out.length; i++) img.setPixelABGR(i % SIZE, i / SIZE, out[i]);
				return img;
			} finally {
				STBImage.stbi_image_free(px);
			}
		} finally {
			MemoryUtil.memFree(buf);
		}
	}

	/**
	 * Center square of a {@code w x h} picture, box-averaged to {@code size x size}. Pixels are packed as read from
	 * bytes R,G,B,A in little-endian ints (so ABGR), which is what {@link NativeImage#setPixelABGR} takes. Pure.
	 */
	public static int[] scale(int[] px, int w, int h, int size) {
		int side = Math.min(w, h);
		int x0 = (w - side) / 2;
		int y0 = (h - side) / 2;
		int[] out = new int[size * size];
		for (int oy = 0; oy < size; oy++) {
			int sy0 = y0 + oy * side / size;
			int sy1 = Math.max(sy0 + 1, y0 + (oy + 1) * side / size);
			for (int ox = 0; ox < size; ox++) {
				int sx0 = x0 + ox * side / size;
				int sx1 = Math.max(sx0 + 1, x0 + (ox + 1) * side / size);
				long a = 0, b = 0, g = 0, r = 0;
				int n = 0;
				for (int y = sy0; y < sy1; y++) {
					for (int x = sx0; x < sx1; x++) {
						int p = px[y * w + x];
						r += p & 255;
						g += p >> 8 & 255;
						b += p >> 16 & 255;
						a += p >>> 24;
						n++;
					}
				}
				out[oy * size + ox] = (int) (a / n) << 24 | (int) (b / n) << 16 | (int) (g / n) << 8 | (int) (r / n);
			}
		}
		return out;
	}
}
