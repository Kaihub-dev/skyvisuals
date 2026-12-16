package dev.skyvisuals.sky;

import com.mojang.blaze3d.platform.NativeImage;

import java.util.Random;

/** Generates a tileable fractal value-noise texture (greyscale in RGB, opaque) for the cloud layer. */
final class CloudNoise {
	private CloudNoise() {}

	static NativeImage generate(int size, long seed) {
		float[] field = new float[size * size];
		Random random = new Random(seed);
		float amplitude = 1f;
		float total = 0f;
		for (int cells = 4; cells <= 64; cells *= 2) {
			float[] lattice = new float[cells * cells];
			for (int i = 0; i < lattice.length; i++) lattice[i] = random.nextFloat();
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					float fx = x * cells / (float) size;
					float fy = y * cells / (float) size;
					int x0 = (int) fx, y0 = (int) fy;
					float tx = smooth(fx - x0), ty = smooth(fy - y0);
					int x1 = (x0 + 1) % cells, y1 = (y0 + 1) % cells;
					float a = lattice[y0 * cells + x0], b = lattice[y0 * cells + x1];
					float c = lattice[y1 * cells + x0], d = lattice[y1 * cells + x1];
					float v = lerp(lerp(a, b, tx), lerp(c, d, tx), ty);
					field[y * size + x] += v * amplitude;
				}
			}
			total += amplitude;
			amplitude *= 0.5f;
		}
		NativeImage image = new NativeImage(size, size, false);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int g = Math.max(0, Math.min(255, Math.round(field[y * size + x] / total * 255f)));
				image.setPixel(x, y, 0xFF000000 | g << 16 | g << 8 | g);
			}
		}
		return image;
	}

	private static float smooth(float t) {
		return t * t * (3 - 2 * t);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}
}
