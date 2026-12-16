package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.Fonts;
import dev.skyvisuals.render.RoundedRects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Chat look: message restyling, panel geometry and drawing, fade timing. All state is render-thread only. */
public final class ChatStyler {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	/** Set at the start of ChatComponent's render so the per-line alpha hook knows the mode and clock. */
	public static boolean renderingForeground;
	public static int renderTicks;
	/** Chat history size with "unlimited history" on (vanilla keeps 100). */
	public static final int HISTORY_LIMIT = 20_000;

	private ChatStyler() {}

	public static SkyVisualsConfig.Chat cfg() {
		return SkyVisualsClient.cfg().chat;
	}

	/** A copy of the message with font, shadow and timestamp applied, used only for line wrapping and display. */
	public static GuiMessage restyle(GuiMessage message) {
		SkyVisualsConfig.Chat c = cfg();
		FontDescription font = Fonts.description(c.fontFamily);
		if (font == FontDescription.DEFAULT && c.textShadow && !c.timestamps) return message;
		Style base = Style.EMPTY;
		if (font != FontDescription.DEFAULT) base = base.withFont(font);
		if (!c.textShadow) base = base.withoutShadow();
		MutableComponent out = Component.empty().withStyle(base);
		if (c.timestamps && !message.content().getString().isBlank()) {
			int ageTicks = Math.max(0, Minecraft.getInstance().gui.hud.getGuiTicks() - message.addedTime());
			LocalTime at = LocalTime.now().minusSeconds(ageTicks / 20);
			out.append(Component.literal("[" + TIME.format(at) + "] ").withStyle(ChatFormatting.GRAY));
		}
		out.append(message.content());
		return new GuiMessage(message.addedTime(), out, message.signature(), message.source(), message.tag());
	}

	/** Same curve as vanilla (quadratic fade over the last 10% of the lifetime), with a configurable lifetime. */
	public static float backgroundAlpha(int ticks, int addedTime) {
		double lifetime = cfg().fadeOutSeconds * 20.0;
		double t = (ticks - addedTime) / lifetime;
		t = (1.0 - t) * 10.0;
		t = Math.max(0.0, Math.min(1.0, t));
		return (float) (t * t);
	}

	public static boolean customFade() {
		return cfg().fadeOutSeconds != 10.0F;
	}

	public static int extraSpacing() {
		return cfg().messageSpacing;
	}

	/**
	 * Draws the rounded panel behind the chat lines through ChatComponent's own graphics access, so it shares the
	 * chat's pose (chat scale) and draws beneath the text.
	 */
	public static void drawPanel(ChatComponent.ChatGraphicsAccess graphics, float pixelDensity,
			int left, int top, int right, int bottom, float alpha) {
		SkyVisualsConfig.Chat c = cfg();
		if (!c.backgroundEnabled || alpha <= 0.001F || bottom <= top) return;
		int bg = RoundedRects.withAlpha(c.backgroundColor | 0xFF000000, c.backgroundOpacity * alpha);
		int border = RoundedRects.withAlpha(c.borderColor, alpha);
		float k = pixelDensity;
		graphics.updatePose(p -> p.scale(1 / k, 1 / k));
		RoundedRects.fill(graphics::fill, left * k, top * k, (right - left) * k, (bottom - top) * k, c.cornerRadius * k, bg);
		RoundedRects.outline(graphics::fill, left * k, top * k, (right - left) * k, (bottom - top) * k, c.cornerRadius * k, 1, border);
		graphics.updatePose(p -> p.scale(k, k));
	}

	/** Right edge of the chat panel in GUI coordinates (same geometry ChatComponent uses for its lines). */
	public static int panelRight() {
		Minecraft mc = Minecraft.getInstance();
		double scale = mc.options.chatScale().get();
		int widthPx = cfg().chatWidth > 0 ? cfg().chatWidth : ChatComponent.getWidth(mc.options.chatWidth().get());
		int maxWidth = (int) Math.ceil(widthPx / scale);
		int right = (int) Math.ceil((maxWidth + 4 + 8) * scale);
		return Math.min(mc.getWindow().getGuiScaledWidth() - 2, Math.max(60, right));
	}

	public static float chatPixelDensity() {
		Minecraft mc = Minecraft.getInstance();
		return (float) (mc.getWindow().getGuiScale() * mc.options.chatScale().get());
	}

	public static int panelColor() {
		return RoundedRects.withAlpha(cfg().backgroundColor | 0xFF000000, cfg().backgroundOpacity);
	}

	public static int accent() {
		return cfg().accentColor;
	}

	public static int borderColor() {
		return cfg().borderColor;
	}
}
