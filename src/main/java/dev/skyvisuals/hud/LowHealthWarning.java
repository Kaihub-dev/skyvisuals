package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;

/** A pulsing red glow at the screen edges while your health is at or below the set fraction. */
public final class LowHealthWarning {
	private LowHealthWarning() {}

	/** Edge alpha 0..1 for a health fraction at a time; 0 above the threshold. Stronger the lower the health. Pure (unit-tested). */
	public static float strength(float healthFraction, float threshold, long millis) {
		if (threshold <= 0 || healthFraction > threshold || healthFraction <= 0) return 0.0F;
		float danger = 1.0F - healthFraction / threshold;
		float pulse = 0.5F + 0.5F * (float) Math.sin(millis / 1000.0 * Math.PI * 2 * (1.0 + danger));
		return Math.min(1.0F, 0.35F + 0.4F * danger) * (0.55F + 0.45F * pulse);
	}

	public static void render(GuiGraphicsExtractor g) {
		SkyVisualsConfig.Camera c = SkyVisualsClient.cfg().camera;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (!c.lowHealthWarning || p == null || p.isCreative() || p.isSpectator()) return;
		float a = strength(p.getHealth() / Math.max(1.0F, p.getMaxHealth()), c.lowHealthThreshold, Util.getMillis());
		if (a <= 0) return;
		int w = g.guiWidth();
		int h = g.guiHeight();
		int edge = Math.max(12, Math.min(w, h) / 6);
		int red = (Math.round(a * 0xB0) << 24) | 0xE01010;
		int clear = 0x00E01010;
		g.fillGradient(0, 0, w, edge, red, clear);
		g.fillGradient(0, h - edge, w, h, clear, red);
		// Side edges: fillGradient is vertical only, so build them from thin columns.
		int steps = 12;
		for (int i = 0; i < steps; i++) {
			float f = 1.0F - i / (float) steps;
			int col = (Math.round(a * 0xB0 * f * f) << 24) | 0xE01010;
			int x0 = i * edge / steps;
			int x1 = (i + 1) * edge / steps;
			g.fill(x0, 0, x1, h, col);
			g.fill(w - x1, 0, w - x0, h, col);
		}
	}
}
