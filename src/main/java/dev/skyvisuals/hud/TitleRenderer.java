package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.mixin.HudAccessor;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Titles, subtitles and the action bar in the theme, with vanilla's text and timing. The title sits on a soft dark band
 * with an accent hairline under it; the action bar on a small rounded panel.
 */
public final class TitleRenderer {
	private TitleRenderer() {}

	/** @return false when there is nothing to draw (vanilla then runs and also draws nothing). */
	public static boolean title(GuiGraphicsExtractor g, DeltaTracker delta) {
		HudAccessor gui = (HudAccessor) Minecraft.getInstance().gui.hud;
		Component title = gui.skyvisuals$title();
		int time = gui.skyvisuals$titleTime();
		if (title == null || time <= 0) return false;
		float t = time - delta.getGameTimeDeltaPartialTick(false);
		int in = gui.skyvisuals$titleFadeInTime();
		int stay = gui.skyvisuals$titleStayTime();
		int out = gui.skyvisuals$titleFadeOutTime();
		float alpha = 1;
		if (time > out + stay) alpha = in <= 0 ? 1 : (in + stay + out - t) / in;
		if (time <= out) alpha = out <= 0 ? 0 : t / out;
		alpha = Mth.clamp(alpha, 0, 1);
		if (alpha <= 0.02F) return true;

		Font font = Minecraft.getInstance().font;
		SkyVisualsConfig.Hud hud = SkyVisualsClient.cfg().hud;
		Component subtitle = gui.skyvisuals$subtitle();
		if (subtitle != null && subtitle.getString().isBlank()) subtitle = null;
		int sw = g.guiWidth();
		int titleW = Math.max(1, font.width(title));
		int subW = subtitle == null ? 0 : Math.max(1, font.width(subtitle));
		// vanilla sizes (4x and 2x) are a little loud; long titles shrink to fit the screen instead of running off it
		float titleScale = Math.min(3.0F, (sw - 48F) / titleW);
		float subScale = subtitle == null ? 0 : Math.min(1.5F, (sw - 64F) / subW);
		// while fading in, the title settles from slightly larger
		float in01 = time > out + stay && in > 0 ? Mth.clamp((in + stay + out - t) / in, 0, 1) : 1;
		float settle = 1 + 0.08F * (1 - in01) * (1 - in01);

		int cx = sw / 2;
		int cy = g.guiHeight() / 2;
		float titleH = font.lineHeight * titleScale;
		float titleTop = cy - 12 - titleH;
		float lineY = cy - 6;
		float subTop = cy + 1;
		float bottom = subtitle == null ? lineY + 2 : subTop + font.lineHeight * subScale;
		int contentW = (int) Math.max(titleW * titleScale, subW * subScale);

		g.nextStratum();
		band(g, cx, titleTop - 12, bottom + 10, contentW / 2F + 70, hud.hotbarBackgroundColor, 0.55F * alpha);

		g.pose().pushMatrix();
		g.pose().translate(cx, titleTop + titleH / 2);
		g.pose().scale(titleScale * settle, titleScale * settle);
		g.text(font, title, -titleW / 2, -font.lineHeight / 2 + 1, Draw.withOpacity(0xFFFFFFFF, alpha), true);
		g.pose().popMatrix();

		// a hairline of the theme accent, drawn out from the middle as the title comes in
		int accent = Draw.lerpColor(hud.selectedSlotColor | 0xFF000000, 0xFFFFFFFF, 0.5F);
		float half = Math.max(24, Math.min(contentW * 0.5F, 120)) * (0.35F + 0.65F * in01);
		fadingLine(g, cx, lineY, half, Draw.withOpacity(accent, alpha));

		if (subtitle != null) {
			g.pose().pushMatrix();
			g.pose().translate(cx, subTop);
			g.pose().scale(subScale, subScale);
			g.text(font, subtitle, -subW / 2, 0, Draw.withOpacity(Draw.TEXT, alpha), true);
			g.pose().popMatrix();
		}
		return true;
	}

	/** A dark strip behind the title that fades out at all four edges, so there is no box outline. */
	private static void band(GuiGraphicsExtractor g, int cx, float top, float bottom, float halfW, int rgb, float opacity) {
		int y0 = Math.round(top);
		int y1 = Math.round(bottom);
		int fade = 10;
		int step = 4;
		for (int x = -Math.round(halfW); x < Math.round(halfW); x += step) {
			float d = Math.abs(x + step / 2F) / halfW;
			float a = opacity * (1 - d * d);
			if (a <= 0.01F) continue;
			int solid = Draw.withOpacity(rgb | 0xFF000000, a);
			int clear = solid & 0x00FFFFFF;
			g.fillGradient(cx + x, y0, cx + x + step, y0 + fade, clear, solid);
			g.fill(cx + x, y0 + fade, cx + x + step, y1 - fade, solid);
			g.fillGradient(cx + x, y1 - fade, cx + x + step, y1, solid, clear);
		}
	}

	/** A 1 px horizontal line, solid in the middle and fading toward both ends. */
	private static void fadingLine(GuiGraphicsExtractor g, int cx, float y, float half, int argb) {
		int yi = Math.round(y);
		int segments = 12;
		float seg = half / segments;
		for (int i = 0; i < segments; i++) {
			int c = Draw.withOpacity(argb, 1 - i / (float) segments);
			int a = Math.round(i * seg);
			int b = Math.round((i + 1) * seg);
			g.fill(cx + a, yi, cx + b, yi + 1, c);
			g.fill(cx - b, yi, cx - a, yi + 1, c);
		}
	}

	public static boolean actionBar(GuiGraphicsExtractor g, DeltaTracker delta) {
		HudAccessor gui = (HudAccessor) Minecraft.getInstance().gui.hud;
		Component msg = gui.skyvisuals$overlayMessage();
		int time = gui.skyvisuals$overlayMessageTime();
		if (msg == null || time <= 0) return false;
		if (gui.skyvisuals$animateOverlayMessageColor()) return false; // record-player "now playing" keeps its rainbow
		float t = time - delta.getGameTimeDeltaPartialTick(false);
		float alpha = Mth.clamp(t / 20.0F, 0, 1);
		if (alpha <= 0.02F) return true;
		Font font = Minecraft.getInstance().font;
		SkyVisualsConfig.Hud hud = SkyVisualsClient.cfg().hud;
		int w = font.width(msg) + 16;
		int x = g.guiWidth() / 2 - w / 2;
		int y = g.guiHeight() - 68 - 7;
		g.nextStratum();
		Draw.panel(g, x, y, w, 14, 7, Draw.withOpacity(hud.hotbarBackgroundColor | 0xFF000000, 0.78F * alpha),
			Draw.withOpacity(hud.borderColor, alpha));
		g.text(font, msg, x + 8, y + 3, Draw.withOpacity(0xFFFFFFFF, alpha), true);
		return true;
	}
}
