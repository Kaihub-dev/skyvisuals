package dev.skyvisuals.render;

/**
 * Rasterizes rounded rectangles into axis-aligned fills on an integer pixel grid, with one anti-aliased pixel on
 * each curved edge. Pure math: the caller supplies the fill sink and the pixel grid (usually physical pixels).
 */
public final class RoundedRects {
	@FunctionalInterface
	public interface FillSink {
		void fill(int x0, int y0, int x1, int y1, int argb);
	}

	private RoundedRects() {}

	public static void fill(FillSink sink, float x, float y, float w, float h, float radius, int argb) {
		int x0 = Math.round(x);
		int y0 = Math.round(y);
		int x1 = Math.round(x + w);
		int y1 = Math.round(y + h);
		if (x1 <= x0 || y1 <= y0 || (argb >>> 24) == 0) return;
		float r = Math.max(0, Math.min(radius, Math.min(x1 - x0, y1 - y0) / 2.0F));
		int rows = (int) Math.ceil(r);
		if (rows == 0) {
			sink.fill(x0, y0, x1, y1, argb);
			return;
		}
		sink.fill(x0, y0 + rows, x1, y1 - rows, argb);
		for (int i = 0; i < rows; i++) {
			float inset = inset(r, i);
			int full = (int) Math.ceil(inset);
			float coverage = full - inset;
			for (int row : new int[] {y0 + i, y1 - 1 - i}) {
				if (x1 - full > x0 + full) sink.fill(x0 + full, row, x1 - full, row + 1, argb);
				if (coverage > 0.02F && full > 0) {
					int aa = withAlpha(argb, coverage);
					sink.fill(x0 + full - 1, row, x0 + full, row + 1, aa);
					sink.fill(x1 - full, row, x1 - full + 1, row + 1, aa);
				}
			}
		}
	}

	/** A rounded outline of the given thickness, drawn as a ring so translucent fills inside are not tinted. */
	public static void outline(FillSink sink, float x, float y, float w, float h, float radius, int thickness, int argb) {
		int x0 = Math.round(x);
		int y0 = Math.round(y);
		int x1 = Math.round(x + w);
		int y1 = Math.round(y + h);
		if (x1 <= x0 || y1 <= y0 || thickness <= 0 || (argb >>> 24) == 0) return;
		float r = Math.max(0, Math.min(radius, Math.min(x1 - x0, y1 - y0) / 2.0F));
		int rows = Math.max((int) Math.ceil(r), thickness);
		float ri = Math.max(0, r - thickness);
		// straight edges
		sink.fill(x0, y0 + rows, x0 + thickness, y1 - rows, argb);
		sink.fill(x1 - thickness, y0 + rows, x1, y1 - rows, argb);
		for (int i = 0; i < rows; i++) {
			float outer = inset(r, i);
			int outerFull = (int) Math.ceil(outer);
			int innerStart;
			if (i < thickness) {
				innerStart = -1; // whole row is border
			} else {
				float inner = thickness + inset(ri, i - thickness);
				innerStart = (int) Math.ceil(inner);
			}
			for (int row : new int[] {y0 + i, y1 - 1 - i}) {
				if (innerStart < 0) {
					if (x1 - outerFull > x0 + outerFull) sink.fill(x0 + outerFull, row, x1 - outerFull, row + 1, argb);
				} else {
					int left = Math.max(innerStart, outerFull + 1);
					sink.fill(x0 + outerFull, row, x0 + left, row + 1, argb);
					sink.fill(x1 - left, row, x1 - outerFull, row + 1, argb);
				}
				float coverage = outerFull - outer;
				if (coverage > 0.02F && outerFull > 0) {
					int aa = withAlpha(argb, coverage);
					sink.fill(x0 + outerFull - 1, row, x0 + outerFull, row + 1, aa);
					sink.fill(x1 - outerFull, row, x1 - outerFull + 1, row + 1, aa);
				}
			}
		}
	}

	/** Horizontal inset of a circle of radius r at pixel row i (row centers at i + 0.5). */
	static float inset(float r, int i) {
		if (r <= 0) return 0;
		float dy = r - (i + 0.5F);
		if (dy <= 0) return 0;
		float dx = (float) Math.sqrt(Math.max(0, r * r - dy * dy));
		return r - dx;
	}

	public static int withAlpha(int argb, float alphaScale) {
		int a = Math.round((argb >>> 24) * Math.max(0, Math.min(1, alphaScale)));
		return (a << 24) | (argb & 0xFFFFFF);
	}
}
