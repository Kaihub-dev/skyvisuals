package dev.skyvisuals.sky;

import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxSettings;

/** Picks which sky settings apply in a dimension, and the time-based blend values. Pure Java (unit-tested). */
public final class SkyboxSelector {
	private SkyboxSelector() {}

	/**
	 * @return the settings to draw, or null for the vanilla sky.
	 * Global {@code enabled} is the master switch. A dimension override replaces the global settings for that
	 * dimension; an override with {@code enabled = false} keeps the vanilla sky there.
	 */
	public static SkyboxSettings select(SkyVisualsConfig.Skybox sky, String dimensionId) {
		if (sky == null || !sky.enabled) return null;
		SkyboxSettings override = dimensionId == null ? null : sky.dimensionOverrides.get(dimensionId);
		if (override != null) return override.enabled ? override : null;
		return sky;
	}

	/**
	 * Day factor 1 at noon, 0 at midnight, using the same curve vanilla uses for sky brightness:
	 * {@code clamp(cos(angle) * 2 + 0.5, 0, 1)} where angle is the sun angle in radians (0 = noon).
	 */
	public static float dayFactor(float sunAngleRadians) {
		float f = (float) Math.cos(sunAngleRadians) * 2.0F + 0.5F;
		return Math.max(0.0F, Math.min(1.0F, f));
	}

	/** Index of the frame to show for a looping sequence. */
	public static int frameIndex(double seconds, float frameRate, int frameCount) {
		if (frameCount <= 0) return 0;
		long frame = (long) Math.floor(seconds * frameRate);
		return (int) Math.floorMod(frame, (long) frameCount);
	}

	/** Horizontal UV offset (0..1, wraps) from scrolling plus rotation in degrees per second. */
	public static float uOffset(SkyboxSettings s, double seconds) {
		double u = seconds * s.scrollSpeedX + seconds * s.rotationSpeed / 360.0;
		return (float) (u - Math.floor(u));
	}

	public static float vOffset(SkyboxSettings s, double seconds) {
		double v = seconds * s.scrollSpeedY;
		return (float) (v - Math.floor(v));
	}

	/**
	 * True when an image should be read as the resource-pack 3x2 face grid (bottom, top, south / west, north, east)
	 * instead of a 2:1 panorama. AUTO decides by aspect ratio (3:2 within 2%).
	 */
	public static boolean isGrid(SkyVisualsConfig.ImageLayout layout, int width, int height) {
		return switch (layout) {
			case GRID_3X2 -> true;
			case PANORAMA -> false;
			case AUTO -> height > 0 && Math.abs(width / (double) height - 1.5) < 0.03;
		};
	}

	/** Which images a mode needs, used for loading and for validation messages. */
	public static boolean needsStatic(SkyVisualsConfig.SkyboxMode m) {
		return m == SkyVisualsConfig.SkyboxMode.STATIC || m == SkyVisualsConfig.SkyboxMode.SCROLL;
	}
}
