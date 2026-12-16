package dev.skyvisuals.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Animated capes: built-in designs drawn frame by frame at runtime, in the vanilla cape layout at 4x (256x128), and
 * painted designs shipped as frames in that layout at 8x (512x256, {@code textures/cosmetics/capes/<id>_<frame>.png}).
 * The frame shown follows the clock, so the cape and elytra animate wherever the cape texture is used.
 */
public final class AnimatedCapes {
	public static final List<String> IDS = List.of("AURORA", "STARFIELD", "RAINBOW", "EMBER");
	static final int FRAMES = 16;
	static final int FRAME_MS = 110;
	/** Painted capes: 8 frames of 512x256, shown 200 ms each. */
	public static final List<String> PIXEL = List.of("NIGHT_SKY", "DRAGON_SCALE", "LAVA_ROCK", "OCEAN_WAVE", "CHERRY_BLOSSOM",
		"ROYAL_CAPE", "ENDERMAN", "SUNSET_PALM", "CIRCUIT_BOARD", "WITHER");
	static final int PIXEL_FRAMES = 8;
	static final int PIXEL_FRAME_MS = 200;
	private static final int W = 256;
	private static final int H = 128;
	private static final Map<String, Identifier[]> TEXTURES = new HashMap<>();

	private AnimatedCapes() {}

	public static boolean isAnimated(String id) {
		return IDS.contains(id) || PIXEL.contains(id);
	}

	/** Texture size {w, h} of an animated cape. */
	public static int[] size(String id) {
		return PIXEL.contains(id) ? new int[] {512, 256} : new int[] {W, H};
	}

	/** The frame index for a point in time. Pure (unit-tested). */
	static int frameAt(long millis, int frames) {
		return frameAt(millis, frames, FRAME_MS);
	}

	static int frameAt(long millis, int frames, int frameMs) {
		return (int) (millis / frameMs % frames);
	}

	/** The current frame of a built-in animated cape. */
	public static Identifier current(String id) {
		if (PIXEL.contains(id)) {
			int f = frameAt(Util.getMillis(), PIXEL_FRAMES, PIXEL_FRAME_MS);
			return Cosmetics.texture("capes", id.toLowerCase(java.util.Locale.ROOT) + "_" + f);
		}
		Identifier[] frames = TEXTURES.computeIfAbsent(id, AnimatedCapes::make);
		return frames[frameAt(Util.getMillis(), frames.length)];
	}

	private static Identifier[] make(String id) {
		Identifier[] out = new Identifier[FRAMES];
		for (int f = 0; f < FRAMES; f++) {
			NativeImage img = new NativeImage(W, H, false);
			float phase = f / (float) FRAMES;
			for (int y = 0; y < H; y++) {
				for (int x = 0; x < W; x++) img.setPixel(x, y, pixel(id, x, y, phase));
			}
			out[f] = SkyVisualsClient.id("dynamic/cape_" + id.toLowerCase(java.util.Locale.ROOT) + "_" + f);
			Minecraft.getInstance().getTextureManager().register(out[f], new DynamicTexture(() -> "Sky Visuals cape " + id, img));
		}
		return out;
	}

	/** ARGB colour of one texel. The cape's front is texels 4..44 x 4..68; the rest gets the same pattern, darker. */
	static int pixel(String id, int x, int y, float phase) {
		float u = x / 40F;
		float v = y / 64F;
		double t = phase * Math.PI * 2;
		int c = switch (id) {
			case "AURORA" -> {
				double band = Math.sin(u * 3 + v * 5 - t) * 0.5 + 0.5;
				double band2 = Math.sin(u * 5 - v * 3 + t * 2 + 1) * 0.5 + 0.5;
				yield mix(mix(0x0B1030, 0x23E39A, band * (1 - v * 0.6)), 0xA45CFF, band2 * 0.45);
			}
			case "STARFIELD" -> {
				int base = mix(0x14062E, 0x2A0F5C, v);
				long h = (long) x * 73856093L ^ (long) y * 19349663L;
				h = (h ^ (h >>> 13)) * 0x5bd1e995L;
				double r = ((h >>> 8) & 0xFFFF) / 65535.0;
				if (r > 0.985) {
					double tw = Math.sin(t + r * 600) * 0.5 + 0.5;
					yield mix(base, 0xFFFFFF, tw);
				}
				yield base;
			}
			case "RAINBOW" -> hsv((float) ((u * 0.5 + v * 0.35 + phase) % 1.0), 0.65F, 1F);
			default -> { // EMBER
				int base = mix(0x1A0505, 0x5A0E0A, 1 - v);
				double rise = (v + phase) % 1.0;
				double spark = Math.sin(u * 23 + Math.floor(rise * 6) * 7) * Math.sin(rise * Math.PI * 6);
				yield spark > 0.85 ? mix(base, 0xFF9A3C, (spark - 0.85) / 0.15) : base;
			}
		};
		boolean front = x >= 4 && x < 44 && y >= 4 && y < 68;
		if (!front) c = mix(c, 0x000000, 0.35);
		return 0xFF000000 | c;
	}

	private static int mix(int a, int b, double t) {
		t = Math.max(0, Math.min(1, t));
		int r = (int) Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
		int g = (int) Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
		int bl = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | g << 8 | bl;
	}

	private static int hsv(float h, float s, float v) {
		return java.awt.Color.HSBtoRGB(h, s, v) & 0xFFFFFF;
	}
}
