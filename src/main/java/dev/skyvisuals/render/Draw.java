package dev.skyvisuals.render;

import dev.skyvisuals.config.ThemePalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

import java.util.HashMap;
import java.util.Map;

/**
 * GUI drawing helpers in the Sky Visuals style. Rounded shapes are drawn at physical-pixel resolution as a few fills
 * plus four corner quads from a cached disc or ring texture. Every GUI element is checked against the ones before it,
 * so a shape must stay a handful of elements: rasterizing corners into one fill per pixel row made menus crawl.
 */
public final class Draw {
	// UI colors, taken from the active theme (see applyTheme).
	public static int PANEL = 0xE61E1F24;
	public static int PANEL_SOLID = 0xFF1E1F24;
	public static int BORDER = 0x33FFFFFF;
	public static int TEXT = 0xFFE6E6EA;
	public static int TEXT_DIM = 0xFF9A9AA6;
	public static int ACCENT = 0xFF5B5470;
	public static int ACCENT_BRIGHT = 0xFF8E84B0;
	public static final int ERROR = 0xFFE5534B;

	private Draw() {}

	public static void applyTheme(dev.skyvisuals.config.SkyVisualsConfig.Theme theme) {
		ThemePalette t = ThemePalette.byName(theme.name);
		PANEL = withOpacity(t.panel | 0xFF000000, 0.9f);
		PANEL_SOLID = t.panel | 0xFF000000;
		BORDER = t.border;
		TEXT = t.text;
		TEXT_DIM = t.textDim;
		ACCENT = t.accent;
		ACCENT_BRIGHT = t.accentBright;
		if (theme.custom) {
			var p = theme.palette();
			ACCENT_BRIGHT = p.accent | 0xFF000000;
			ACCENT = lerpColor(ACCENT_BRIGHT, 0xFF080C18, .52f);
			PANEL_SOLID = lerpColor(p.bottom | 0xFF000000, 0xFF090B17, .45f);
			PANEL = withOpacity(PANEL_SOLID, p.opacity);
			BORDER = withOpacity(ACCENT_BRIGHT, .45f);
		}
	}

	/** Physical pixels per GUI unit at the current pose (GUI scale times any pose scaling). */
	public static float pixelDensity(Matrix3x2f pose) {
		float sx = (float) Math.hypot(pose.m00(), pose.m01());
		float k = Minecraft.getInstance().getWindow().getGuiScale() * sx;
		return k > 0 ? k : 1;
	}

	public static void roundedRect(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int argb) {
		if ((argb >>> 24) == 0) return;
		float k = pixelDensity(g.pose());
		int x0 = Math.round(x * k), y0 = Math.round(y * k), x1 = Math.round((x + w) * k), y1 = Math.round((y + h) * k);
		if (x1 <= x0 || y1 <= y0) return;
		int rr = Math.min(Math.round(r * k), Math.min(x1 - x0, y1 - y0) / 2);
		g.pose().pushMatrix();
		g.pose().scale(1 / k, 1 / k);
		if (rr <= 0) {
			g.fill(x0, y0, x1, y1, argb);
		} else {
			fill(g, x0 + rr, y0, x1 - rr, y1, argb);
			fill(g, x0, y0 + rr, x0 + rr, y1 - rr, argb);
			fill(g, x1 - rr, y0 + rr, x1, y1 - rr, argb);
			int t = rr <= EXACT_MAX ? rr : LARGE;
			corners(g, disc(t), t, rr, x0, y0, x1, y1, argb);
		}
		g.pose().popMatrix();
	}

	/** Thin outline: one physical pixel, or two on very high densities. */
	public static void roundedOutline(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int argb) {
		if ((argb >>> 24) == 0) return;
		float k = pixelDensity(g.pose());
		int th = k >= 4 ? 2 : 1;
		int x0 = Math.round(x * k), y0 = Math.round(y * k), x1 = Math.round((x + w) * k), y1 = Math.round((y + h) * k);
		if (x1 <= x0 || y1 <= y0) return;
		int rr = Math.min(Math.round(r * k), Math.min(x1 - x0, y1 - y0) / 2);
		g.pose().pushMatrix();
		g.pose().scale(1 / k, 1 / k);
		if (rr > EXACT_MAX) {
			RoundedRects.outline(g::fill, x0, y0, x1 - x0, y1 - y0, rr, th, argb); // huge corners are rare: rasterize
		} else {
			int c = rr <= 0 ? 0 : Math.max(rr, th);
			fill(g, x0 + c, y0, x1 - c, y0 + th, argb);
			fill(g, x0 + c, y1 - th, x1 - c, y1, argb);
			fill(g, x0, y0 + Math.max(c, th), x0 + th, y1 - Math.max(c, th), argb);
			fill(g, x1 - th, y0 + Math.max(c, th), x1, y1 - Math.max(c, th), argb);
			if (c > 0) corners(g, ring(c, th), c, c, x0, y0, x1, y1, argb);
		}
		g.pose().popMatrix();
	}

	private static void fill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb) {
		if (x1 > x0 && y1 > y0) g.fill(x0, y0, x1, y1, argb);
	}

	/** The four r-by-r corners of a box from the quadrants of a texture holding a shape of radius t. */
	private static void corners(GuiGraphicsExtractor g, Identifier tex, int t, int r, int x0, int y0, int x1, int y1, int argb) {
		int s = t * 2;
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x0, y0, 0, 0, r, r, t, t, s, s, argb);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x1 - r, y0, t, 0, r, r, t, t, s, s, argb);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x0, y1 - r, 0, t, r, r, t, t, s, s, argb);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x1 - r, y1 - r, t, t, r, r, t, t, s, s, argb);
	}

	public static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int bg, int border) {
		roundedRect(g, x, y, w, h, r, bg);
		roundedOutline(g, x, y, w, h, r, border);
	}

	/**
	 * Filled anti-aliased circle. Drawn as one textured quad from a white disc made once per radius in physical pixels
	 * (rasterizing it into fills costs one fill per pixel row, which is far too slow for many or large circles).
	 */
	public static void circle(GuiGraphicsExtractor g, float cx, float cy, float radius, int argb) {
		if ((argb >>> 24) == 0 || radius <= 0) return;
		float k = pixelDensity(g.pose());
		int r = Math.round(radius * k);
		if (r <= 2) {
			roundedRect(g, cx - radius, cy - radius, radius * 2, radius * 2, radius, argb);
			return;
		}
		// small circles use an exact texture; big ones scale one large smooth disc (linear filtering)
		int t = r <= EXACT_MAX ? r : LARGE;
		int d = r * 2;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(1 / k, 1 / k);
		g.blit(RenderPipelines.GUI_TEXTURED, disc(t), -r, -r, 0, 0, d, d, t * 2, t * 2, t * 2, t * 2, argb);
		g.pose().popMatrix();
	}

	/** Radii up to this get their own texture; the set is bounded, so textures are never freed while in use. */
	private static final int EXACT_MAX = 96;
	private static final int LARGE = 384;
	private static final Map<Integer, Identifier> DISCS = new HashMap<>();

	private static final Map<Integer, Identifier> RINGS = new HashMap<>();

	/** A white ring texture: outer radius r, {@code thickness} pixels wide, alpha = coverage of each pixel. */
	private static Identifier ring(int r, int thickness) {
		return RINGS.computeIfAbsent(r * 8 + thickness, key -> {
			int d = r * 2;
			NativeImage img = new NativeImage(d, d, false);
			for (int y = 0; y < d; y++) {
				for (int x = 0; x < d; x++) {
					float dist = (float) Math.hypot(x + 0.5 - r, y + 0.5 - r);
					float a = Math.clamp(r - dist + 0.5F, 0, 1) - Math.clamp(r - thickness - dist + 0.5F, 0, 1);
					img.setPixel(x, y, Math.round(Math.max(0, a) * 255) << 24 | 0xFFFFFF);
				}
			}
			Identifier id = Identifier.fromNamespaceAndPath("skyvisuals", "dynamic/ring_" + r + "_" + thickness);
			Minecraft.getInstance().getTextureManager().register(id, new GpuImage("Sky Visuals ring " + r, img));
			return id;
		});
	}

	/** A white disc texture of radius r physical pixels, alpha = coverage of each pixel. */
	private static Identifier disc(int r) {
		Identifier id = DISCS.get(r);
		if (id != null) return id;
		var textures = Minecraft.getInstance().getTextureManager();
		int d = r * 2;
		NativeImage img = new NativeImage(d, d, false);
		for (int y = 0; y < d; y++) {
			for (int x = 0; x < d; x++) {
				float dist = (float) Math.hypot(x + 0.5 - r, y + 0.5 - r);
				int a = Math.round(Math.clamp(r - dist + 0.5F, 0, 1) * 255);
				img.setPixel(x, y, a << 24 | 0xFFFFFF);
			}
		}
		id = Identifier.fromNamespaceAndPath("skyvisuals", "dynamic/disc_" + r);
		textures.register(id, new GpuImage("Sky Visuals disc " + r, img));
		DISCS.put(r, id);
		return id;
	}

	/** Replace the alpha channel with {@code opacity} (0..1) times the color's own alpha. */
	public static int withOpacity(int argb, float opacity) {
		return RoundedRects.withAlpha(argb, opacity);
	}

	public static int lerpColor(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
		int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
		return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16
			| Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
	}
}
