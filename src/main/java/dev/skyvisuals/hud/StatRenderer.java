package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Numeric and bar styles for health and hunger, drawn where the vanilla rows are. Reads values only. */
public final class StatRenderer {
	private static final int BAR_W = 81;
	private static final int HEALTH = 0xFFE5534B;
	private static final int ABSORB = 0xFFE8C547;
	private static final int POISON = 0xFF7FA34A;
	private static final int FOOD = 0xFFD9A04A;
	private static final int HUNGER = 0xFF8A9A4A;

	private StatRenderer() {}

	public static void health(GuiGraphicsExtractor g) {
		Player p = player();
		if (p == null) return;
		SkyVisualsConfig.Hud cfg = SkyVisualsClient.cfg().hud;
		float hp = p.getHealth();
		float max = Math.max((float) p.getAttributeValue(Attributes.MAX_HEALTH), hp);
		float absorb = p.getAbsorptionAmount();
		int x = g.guiWidth() / 2 - 91;
		int y = g.guiHeight() - 39;
		int color = p.hasEffect(MobEffects.POISON) ? POISON : HEALTH;
		String label = Mth.ceil(hp) + " / " + Mth.ceil(max) + (absorb > 0 ? " +" + Mth.ceil(absorb) : "");
		if (cfg.healthStyle == SkyVisualsConfig.StatStyle.NUMERIC) {
			numeric(g, "❤ " + label, x, y, color, false, cfg.hudFontFamily);
		} else {
			bar(g, x, y, hp / max, absorb > 0 ? Math.min(1f, absorb / max) : 0, color, label, cfg);
		}
	}

	public static void food(GuiGraphicsExtractor g) {
		Player p = player();
		if (p == null) return;
		SkyVisualsConfig.Hud cfg = SkyVisualsClient.cfg().hud;
		int food = p.getFoodData().getFoodLevel();
		int xRight = g.guiWidth() / 2 + 91;
		int y = g.guiHeight() - 39;
		int color = p.hasEffect(MobEffects.HUNGER) ? HUNGER : FOOD;
		String label = food + " / 20";
		if (cfg.hungerStyle == SkyVisualsConfig.StatStyle.NUMERIC) {
			numeric(g, label + " ☕", xRight, y, color, true, cfg.hudFontFamily);
		} else {
			bar(g, xRight - BAR_W, y, food / 20f, 0, color, label, cfg);
		}
	}

	/** Representative values at preview-local coordinates, using the live HUD's colors, shapes and font. */
	public static void preview(GuiGraphicsExtractor g, SkyVisualsConfig.Hud cfg) {
		switch (cfg.healthStyle) {
			case NUMERIC -> numeric(g, "❤ 16 / 20", 0, 0, HEALTH, false, cfg.hudFontFamily);
			case BAR -> bar(g, 0, 0, .8f, 0, HEALTH, "16 / 20", cfg);
			default -> { }
		}
		switch (cfg.hungerStyle) {
			case NUMERIC -> numeric(g, "18 / 20 ☕", 182, 0, FOOD, true, cfg.hudFontFamily);
			case BAR -> bar(g, 182 - BAR_W, 0, .9f, 0, FOOD, "18 / 20", cfg);
			default -> { }
		}
	}

	private static void numeric(GuiGraphicsExtractor g, String text, int x, int y, int color, boolean alignRight, String family) {
		Font font = Minecraft.getInstance().font;
		Component c = Fonts.literal(text, family);
		int w = font.width(c);
		g.text(font, c, alignRight ? x - w : x, y + 1, color, true);
	}

	private static void bar(GuiGraphicsExtractor g, int x, int y, float fraction, float extra, int color, String label, SkyVisualsConfig.Hud cfg) {
		float r = Math.min(cfg.cornerRadius, 4.5f);
		Draw.panel(g, x, y, BAR_W, 9, r, Draw.withOpacity(cfg.hotbarBackgroundColor | 0xFF000000, 0.85f), cfg.borderColor);
		float f = Math.max(0, Math.min(1, fraction));
		if (f > 0) Draw.roundedRect(g, x + 1, y + 1, (BAR_W - 2) * f, 7, Math.min(r, 3.5f), color);
		if (extra > 0) Draw.roundedRect(g, x + 1, y + 1, (BAR_W - 2) * extra, 3, 1.5f, ABSORB);
		Font font = Minecraft.getInstance().font;
		g.pose().pushMatrix();
		Component c = Fonts.literal(label, cfg.hudFontFamily);
		float scale = 0.75f;
		g.pose().translate(x + BAR_W / 2f - font.width(c) * scale / 2f, y + 1.5f);
		g.pose().scale(scale, scale);
		g.text(font, c, 0, 0, 0xFFFFFFFF, true);
		g.pose().popMatrix();
	}

	private static Player player() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return null;
		return mc.getCameraEntity() instanceof Player p ? p : null;
	}
}
