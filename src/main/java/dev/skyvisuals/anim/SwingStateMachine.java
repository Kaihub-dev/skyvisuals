package dev.skyvisuals.anim;

/**
 * Visual swing: IDLE or PLAYING. A new click in the first half of the playing swing is absorbed; a click in its second
 * half restarts the swing from the start (like vanilla, but on the visual timing). Nothing is ever queued, so no swing
 * plays after the clicking stops. Purely visual: the game's real swing and attack timing are not involved. Pure Java
 * (unit-tested).
 */
public final class SwingStateMachine {
	/** Fraction of the playing swing after which a new click restarts it. */
	static final float RESTART_WINDOW = 0.5F;

	private float elapsed = -1;
	private int duration = 6;

	public boolean playing() {
		return elapsed >= 0;
	}

	/** A new swing was requested (the game started or restarted its swing). */
	public void trigger(int durationTicks, float speed) {
		if (elapsed < 0 || SwingMath.progress(elapsed, duration, speed) >= RESTART_WINDOW) {
			elapsed = 0;
			duration = Math.max(1, durationTicks);
		}
	}

	/** Advance one game tick. */
	public void tick(float speed) {
		if (elapsed < 0) return;
		elapsed += 1;
		if (SwingMath.progress(elapsed, duration, speed) < 0) elapsed = -1;
	}

	/** Swing progress 0..1 for rendering, 0 when idle. */
	public float progress(float partialTick, float speed) {
		if (elapsed < 0) return 0.0F;
		float p = SwingMath.progress(elapsed + partialTick, duration, speed);
		return p < 0 ? 0.999F : p;
	}

	public void reset() {
		elapsed = -1;
	}
}
