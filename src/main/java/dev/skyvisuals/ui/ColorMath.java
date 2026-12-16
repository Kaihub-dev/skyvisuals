package dev.skyvisuals.ui;

/** HSV/ARGB conversions for the color picker. Pure Java (unit-tested). */
public final class ColorMath {
	private ColorMath() {}

	/** @return {hue 0..1, saturation 0..1, value 0..1, alpha 0..1} */
	public static float[] toHsva(int argb) {
		float a = (argb >>> 24) / 255f;
		float r = (argb >> 16 & 255) / 255f;
		float g = (argb >> 8 & 255) / 255f;
		float b = (argb & 255) / 255f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		float h;
		if (d == 0) h = 0;
		else if (max == r) h = ((g - b) / d) % 6f;
		else if (max == g) h = (b - r) / d + 2f;
		else h = (r - g) / d + 4f;
		h /= 6f;
		if (h < 0) h += 1f;
		float s = max == 0 ? 0 : d / max;
		return new float[] {h, s, max, a};
	}

	public static int fromHsva(float h, float s, float v, float a) {
		h = ((h % 1f) + 1f) % 1f;
		s = clamp01(s);
		v = clamp01(v);
		float c = v * s;
		float x = c * (1 - Math.abs((h * 6f) % 2f - 1));
		float m = v - c;
		float r, g, b;
		int sector = (int) (h * 6f) % 6;
		switch (sector) {
			case 0 -> { r = c; g = x; b = 0; }
			case 1 -> { r = x; g = c; b = 0; }
			case 2 -> { r = 0; g = c; b = x; }
			case 3 -> { r = 0; g = x; b = c; }
			case 4 -> { r = x; g = 0; b = c; }
			default -> { r = c; g = 0; b = x; }
		}
		int ai = Math.round(clamp01(a) * 255f);
		int ri = Math.round((r + m) * 255f);
		int gi = Math.round((g + m) * 255f);
		int bi = Math.round((b + m) * 255f);
		return ai << 24 | ri << 16 | gi << 8 | bi;
	}

	private static float clamp01(float f) {
		return Math.max(0, Math.min(1, f));
	}
}
