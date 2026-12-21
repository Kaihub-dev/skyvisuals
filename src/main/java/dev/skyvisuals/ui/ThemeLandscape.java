package dev.skyvisuals.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.GpuImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Random;

/** A small pixel landscape for each palette. Bake once so even the three thumbnails cost just one quad each. */
final class ThemeLandscape {
	private static final int W = 192, H = 128, WATER = 82;
	private static final EnumMap<ThemePalette, Identifier> IMAGES = new EnumMap<>(ThemePalette.class);

	private static Identifier treeline;

	private ThemeLandscape() {}

	/** Transparent foreground for sky settings. Leave the actual sky gradient and tint visible. */
	static void treeline(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (treeline == null) {
			NativeImage image = new NativeImage(W, H, true);
			Random random = new Random(23);
			for (int layer = 0; layer < 2; layer++) {
				int color = layer == 0 ? 0xAA292641 : 0xF5101121;
				for (int i = 0; i < W; i++) {
					double edge = Math.abs(i - 103) / 103.0;
					int top = (int) (111 + layer * 10 - edge * 21 + Math.cos(i * .096 + layer * 3) * 4);
					for (int j = top; j < H; j++) image.setPixel(i, j, color);
					if (i % 3 == 0) pine(image, i, top + 1, (int) (random.nextInt(7, 33) * edge), color);
				}
			}
			treeline = SkyVisualsClient.id("dynamic/treeline");
			Minecraft.getInstance().getTextureManager().register(treeline, new GpuImage("Sky Visuals treeline", image));
		}
		g.blit(RenderPipelines.GUI_TEXTURED, treeline, x, y, 0, 0, w, h, W, H, W, H);
	}

	static void draw(GuiGraphicsExtractor g, ThemePalette theme, int x, int y, int w, int h) {
		int sw = Math.min(W, H * w / h);
		int sh = Math.min(H, W * h / w);
		g.blit(RenderPipelines.GUI_TEXTURED, IMAGES.computeIfAbsent(theme, ThemeLandscape::bake),
			x, y, (W - sw) / 2, (H - sh) / 2, w, h, sw, sh, W, H);
	}

	private static Identifier bake(ThemePalette t) {
		NativeImage image = new NativeImage(W, H, false);
		Random random = new Random(87 + t.ordinal());
		int sun = t == ThemePalette.SUNSET ? 0xFFFFF2B1 : 0xFFE6EEFF;
		int ink = Draw.lerpColor(t.skyTop, 0xFF090916, .62f);
		for (int y = 0; y < WATER; y++) {
			int sky = y < 36 ? Draw.lerpColor(t.skyTop, t.skyMid, y / 36f)
				: y < 62 ? Draw.lerpColor(t.skyMid, t.skyWarm, (y - 36) / 26f)
				: Draw.lerpColor(t.skyWarm, t.skyHorizon, (y - 62) / 16f);
			for (int x = 0; x < W; x++) {
				float glow = Math.max(0, 1 - (float) Math.hypot(x - 109, y - 58) / 52);
				int color = Draw.lerpColor(sky, sun, glow * glow * .58f);
				if (Math.abs(x - 109) <= 9 && Math.abs(y - 58) <= 9) color = sun;
				image.setPixel(x, y, color);
			}
		}
		for (int i = 0; i < (t == ThemePalette.NIGHT ? 156 : 43); i++) {
			int x = random.nextInt(2, W - 2), y = random.nextInt(2, 45);
			image.setPixel(x, y, Draw.lerpColor(t.skyMid, sun, random.nextFloat(.35f, 1)));
			if (i % 12 == 0) {
				image.setPixel(x, y - 1, t.skyHorizon);
				image.setPixel(x, y + 1, t.skyHorizon);
				image.setPixel(x - 1, y, t.skyHorizon);
				image.setPixel(x + 1, y, t.skyHorizon);
			}
		}
		for (int i = 0; i < 32; i++) {
			int x = random.nextInt(W), y = random.nextInt(33, 72);
			int length = random.nextInt(6, 43);
			for (int j = x; j < Math.min(W, x + length); j++)
				image.setPixel(j, y, Draw.lerpColor(image.getPixel(j, y), t.skyHorizon, .32f));
		}
		// Layered ridgelines open into a valley in front of the sun.
		for (int layer = 0; layer < 3; layer++) {
			int ridge = Draw.lerpColor(ink, t.skyMid, .85f - layer * .37f);
			for (int x = 0; x < W; x++) {
				double slope = Math.abs(x - 105) / 105.0;
				double peaks = Math.sin(.104 * x + layer * 3) * 7 + Math.sin(.27 * x + layer) * 3;
				int top = (int) (73 + layer * 5 - (30 - layer * 5 + peaks) * slope + random.nextInt(2));
				for (int y = top; y < WATER; y++) image.setPixel(x, y, ridge);
				if (layer > 0 && x % 3 == 0) pine(image, x, top + 1, (int) (slope * random.nextInt(5, 17)), ridge);
			}
		}
		for (int y = WATER; y < H; y++) {
			int shift = random.nextInt(-5, 6);
			for (int x = 0; x < W; x++) {
				int reflected = image.getPixel(Math.clamp(x + shift, 0, W - 1), WATER - 1 - (y - WATER));
				int water = Draw.lerpColor(reflected, ink, .24f + (y - WATER) * .014f);
				if (Math.abs(x - 109 + shift) < random.nextInt(5, 15) && y % 3 == 0)
					water = Draw.lerpColor(water, sun, .68f - (y - WATER) * .012f);
				image.setPixel(x, y, water);
			}
		}
		for (int x = 0; x < W; x++) {
			double edge = Math.max(0, (Math.abs(x - 96) - 48) / 48.0);
			int top = (int) (124 - edge * 35 + Math.sin(x * .13) * 4);
			for (int y = top; y < H; y++) image.setPixel(x, y, ink);
			if (x % 6 == 0) pine(image, x, top + 2, (int) (edge * random.nextInt(35, 83)), ink);
		}
		Identifier id = SkyVisualsClient.id("dynamic/landscape_" + t.name().toLowerCase(Locale.ROOT));
		Minecraft.getInstance().getTextureManager().register(id, new GpuImage("Sky Visuals landscape", image));
		return id;
	}

	private static void pine(NativeImage image, int x, int base, int height, int color) {
		for (int i = 0; i < height; i++) {
			int y = base - height + i;
			if (y < 0 || y >= H) continue;
			int r = i > height * .88 ? 0 : (int) (i * .12 + i % (height / 5 + 1) * .44);
			for (int j = Math.max(0, x - r); j <= Math.min(W - 1, x + r); j++) image.setPixel(j, y, color);
		}
	}
}
