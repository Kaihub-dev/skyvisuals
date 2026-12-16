package dev.skyvisuals.cosmetics;

/** Test access to the animated capes' pure helpers. */
public final class AnimatedCapesTestAccess {
	private AnimatedCapesTestAccess() {}

	public static int frames() {
		return AnimatedCapes.FRAMES;
	}

	public static int frameAt(long millis, int frames) {
		return AnimatedCapes.frameAt(millis, frames);
	}

	public static int pixel(String id, int x, int y, float phase) {
		return AnimatedCapes.pixel(id, x, y, phase);
	}
}
