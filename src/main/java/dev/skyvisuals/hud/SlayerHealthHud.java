package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.skyblock.SlayerBoss;
import dev.skyvisuals.skyblock.SlayerEncounter;
import dev.skyvisuals.skyblock.SlayerEncounter.Fight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.Locale;

public final class SlayerHealthHud {
	private SlayerHealthHud() {}

	private static int width(SkyVisualsConfig.SkyBlock cfg) { return cfg.slayerCompact ? 150 : 176; }
	private static int height(SkyVisualsConfig.SkyBlock cfg) {
		return cfg.slayerCompact ? 35 : cfg.slayerDistance || cfg.slayerDps ? 60 : 48;
	}

	public static int[] bounds(int w, int h) {
		var cfg = SkyVisualsClient.cfg().skyblock;
		int bw = Math.round(width(cfg) * cfg.slayerScale), bh = Math.round(height(cfg) * cfg.slayerScale);
		int x = w / 2 + 15;
		if (x + bw + 3 > w) return new int[]{(w - bw) / 2, h / 2 + 16, bw, bh};
		return new int[]{x, (h - bh) / 2, bw, bh};
	}

	public static void render(GuiGraphicsExtractor g) {
		var mc = Minecraft.getInstance();
		var cfg = SkyVisualsClient.cfg().skyblock;
		Fight fight = SlayerEncounter.current();
		if (!cfg.slayerHealth || fight == null || mc.player == null || mc.getDebugOverlay().showDebugScreen()) return;
		int[] b = bounds(g.guiWidth(), g.guiHeight());
		draw(g, mc.font, cfg, fight, b[0], b[1]);
	}

	public static void preview(GuiGraphicsExtractor g, Font f, SkyVisualsConfig.SkyBlock cfg, int cx, int cy, int w, int h, float time) {
		Fight fight = SlayerEncounter.current();
		if (fight == null) {
			String phase = time % 6 < 4 ? "" : "Shield • 42 hits";
			var reading = new SlayerBoss.Reading(SlayerBoss.ENDERMAN, "Voidgloom Seraph", "IV", 68300000, 210000000, phase);
			fight = new Fight(reading, "03:30", 5.2, 3650000);
		}
		float k = Math.min(cfg.slayerScale, Math.min((w - 4f) / width(cfg), (h - 4f) / height(cfg)));
		g.pose().pushMatrix();
		g.pose().translate(cx - width(cfg) * k / 2, cy - height(cfg) * k / 2);
		g.pose().scale(k, k);
		draw(g, f, cfg, fight, 0, 0);
		g.pose().popMatrix();
	}

	private static String amount(double hp) {
		if (hp >= 1e9) return String.format(Locale.ROOT, "%.2fB", hp / 1e9);
		if (hp >= 1e6) return String.format(Locale.ROOT, "%.1fM", hp / 1e6);
		if (hp >= 1e4) return String.format(Locale.ROOT, "%.1fk", hp / 1e3);
		return String.format(Locale.ROOT, "%,.0f", hp);
	}

	private static void row(GuiGraphicsExtractor g, Font f, int x, int y, int w, String left, String right, int color, int rightColor) {
		int rw = f.width(right);
		g.text(f, f.plainSubstrByWidth(left, w - rw - 15), x + 6, y, color, false);
		g.text(f, right, x + w - rw - 6, y, rightColor, false);
	}

	private static void draw(GuiGraphicsExtractor g, Font f, SkyVisualsConfig.SkyBlock cfg, Fight fight, int x, int y) {
		var r = fight.reading();
		int w = width(cfg);
		double hp = r.fraction();
		double shieldProgress = r.shieldFraction();
		double progress = shieldProgress >= 0 ? shieldProgress : hp;
		boolean shield = r.phase().startsWith("Shield") || r.phase().equals("Hit shield");
		int accent = shield ? 0xFF86CCFF : hp < 0 ? Draw.ACCENT_BRIGHT : hp <= .2 ? 0xFFFF777F : hp <= .5 ? 0xFFFFC45B : 0xFF65E8B4;
		Draw.panel(g, x, y, w, height(cfg), 6, Draw.withOpacity(Draw.PANEL_SOLID, cfg.slayerOpacity), Draw.withOpacity(accent, .46F));
		String timer = cfg.slayerTimer ? fight.timer() : "";
		if (!cfg.slayerCompact) {
			row(g, f, x, y + 6, w, r.title(), timer, Draw.TEXT, Draw.TEXT_DIM);
			y += 13;
		}
		String health = r.hp() < 0 ? (cfg.slayerCompact ? r.title() : shield ? "Hit shield" : "HP unavailable")
			: amount(r.hp()) + (r.max() > 0 ? " / " + amount(r.max()) : "") + " HP";
		String pct = hp >= 0 ? String.format(Locale.ROOT, "%.1f%%", hp * 100)
			: shieldProgress >= 0 ? Math.round(shieldProgress * 100) + "%" : "";
		row(g, f, x, y + 5, w, health, pct, Draw.TEXT, accent);
		Draw.roundedRect(g, x + 6, y + 16, w - 12, 3, 1.5F, 0x44FFFFFF);
		if (progress > 0) Draw.roundedRect(g, x + 6, y + 16, (float) progress * (w - 12), 3, 1.5F, accent);
		String phase = r.phase();
		if (phase.isEmpty()) phase = cfg.slayerHints ? r.boss().hint(r) : r.boss().title();
		row(g, f, x, y + 23, w, phase, cfg.slayerCompact ? timer : "",
			r.phase().isEmpty() ? Draw.TEXT_DIM : 0xFFFFDE8A, Draw.TEXT_DIM);
		if (!cfg.slayerCompact && (cfg.slayerDps || cfg.slayerDistance)) {
			String distance = !cfg.slayerDistance ? "" : fight.distance() < 0 ? "" : String.format(Locale.ROOT, "%.1f m", fight.distance());
			String rate = !cfg.slayerDps ? "" : fight.damagePerSecond() < 0 ? "HP/s …" : amount(fight.damagePerSecond()) + " HP/s";
			row(g, f, x, y + 35, w, rate, distance, Draw.TEXT_DIM, Draw.TEXT_DIM);
		}
	}
}
