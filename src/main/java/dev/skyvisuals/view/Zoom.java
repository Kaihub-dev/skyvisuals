package dev.skyvisuals.view;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Hold-to-zoom: divides the field of view while the key is held. Scrolling while zoomed changes how far. Render only. */
public final class Zoom {
	public static final float MIN = 1.5F;
	public static final float MAX = 50.0F;
	static KeyMapping key;
	private static float factor = 1.0F;
	private static float previous = 1.0F;
	private static float current = 1.0F;
	private static boolean held;

	private Zoom() {}

	private static SkyVisualsConfig.Camera cfg() {
		return SkyVisualsClient.cfg().camera;
	}

	public static void tick(Minecraft mc) {
		boolean down = key.isDown() && mc.gui.screen() == null && mc.player != null;
		if (down && !held) factor = cfg().zoomFactor;
		held = down;
		float goal = held ? factor : 1.0F;
		previous = current;
		current = cfg().smoothZoom ? next(current, goal) : goal;
	}

	/** One tick of the smooth zoom: halfway to the goal, snapping when close. Pure (unit-tested). */
	public static float next(float current, float goal) {
		float v = current + (goal - current) * 0.5F;
		return Math.abs(v - goal) < 0.01F ? goal : v;
	}

	/** New zoom factor after one scroll step. Pure (unit-tested). */
	public static float scrolled(float factor, double amount) {
		return Mth.clamp(factor * (amount > 0 ? 1.15F : 1 / 1.15F), MIN, MAX);
	}

	/** How many times the field of view is divided this frame (1 = no zoom). */
	public static float divisor(float partialTick) {
		return Mth.lerp(partialTick, previous, current);
	}

	public static boolean zooming() {
		return held;
	}

	/** Scroll wheel while zooming; returns true when used (the hotbar does not scroll then). */
	public static boolean scroll(double amount) {
		if (!held || !cfg().zoomScroll || amount == 0) return false;
		factor = scrolled(factor, amount);
		return true;
	}

	/** Mouse look multiplier while zoomed, so aiming stays as steady as unzoomed. */
	public static double sensitivity() {
		return cfg().zoomSensitivity ? 1.0 / Math.max(1.0F, current) : 1.0;
	}
}
