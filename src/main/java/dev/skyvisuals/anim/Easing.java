package dev.skyvisuals.anim;

/** Easing curves and the item-name popup timeline. Pure Java (unit-tested). */
public final class Easing {
	private Easing() {}

	public static float clamp01(float t) {
		return Math.max(0.0F, Math.min(1.0F, t));
	}

	/** Cubic ease-out: fast start, gentle stop. */
	public static float outCubic(float t) {
		float u = 1.0F - clamp01(t);
		return 1.0F - u * u * u;
	}

	/** Alpha (0..1) and vertical offset (GUI px, positive = lower) of the name popup at {@code age} seconds. */
	public record Popup(float alpha, float offsetY, boolean done) {}

	public static Popup namePopup(float age, float fadeIn, float hold, float fadeOut, float slidePx) {
		if (age < 0) return new Popup(0, slidePx, false);
		if (age < fadeIn) {
			float e = outCubic(age / Math.max(1e-4F, fadeIn));
			return new Popup(e, slidePx * (1 - e), false);
		}
		if (age < fadeIn + hold) return new Popup(1, 0, false);
		float t = (age - fadeIn - hold) / Math.max(1e-4F, fadeOut);
		if (t >= 1) return new Popup(0, -slidePx * 0.5F, true);
		float e = outCubic(t);
		return new Popup(1 - e, -slidePx * 0.5F * e, false);
	}

	/** Position along a slide from {@code from} to {@code to} after {@code age} of {@code duration} seconds. */
	public static float slide(float from, float to, float age, float duration) {
		return from + (to - from) * outCubic(age / Math.max(1e-4F, duration));
	}
}
