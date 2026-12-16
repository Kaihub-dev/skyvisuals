package dev.skyvisuals.anim;

/**
 * Visual-only swing timing. Mirrors vanilla {@code LivingEntity.getCurrentSwingDuration()} (26.2):
 * <pre>
 *   haste/conduit: base - (1 + hasteAmplifier)
 *   else fatigue:  base + (1 + fatigueAmplifier) * 2
 *   else:          base
 * </pre>
 * The results feed only the first-person render path. The real swing, attack cooldown and mining speed are
 * computed by vanilla and never touched.
 */
public final class SwingMath {
	private SwingMath() {}

	/**
	 * @param itemSwingTicks  the held item's swing animation duration (vanilla default 6)
	 * @param hasteAmplifier  haste/conduit amplifier, or -1 when absent
	 * @param fatigueAmplifier mining fatigue amplifier, or -1 when absent
	 * @param ignoreHaste     drop haste's speed-up from the visual duration
	 */
	public static int visualDurationTicks(int itemSwingTicks, int hasteAmplifier, int fatigueAmplifier, boolean ignoreHaste) {
		int duration;
		if (hasteAmplifier >= 0 && !ignoreHaste) {
			duration = itemSwingTicks - (1 + hasteAmplifier);
		} else if (fatigueAmplifier >= 0) {
			duration = itemSwingTicks + (1 + fatigueAmplifier) * 2;
		} else {
			duration = itemSwingTicks;
		}
		return Math.max(1, duration);
	}

	/**
	 * Progress 0..1 of a visual swing.
	 *
	 * @param elapsedTicks ticks since the swing started, including the partial tick
	 * @param durationTicks visual duration from {@link #visualDurationTicks}
	 * @param speedMultiplier visual speed multiplier (1 = vanilla)
	 * @return progress, or -1 when the visual swing has finished
	 */
	public static float progress(float elapsedTicks, int durationTicks, float speedMultiplier) {
		float p = elapsedTicks * speedMultiplier / Math.max(1, durationTicks);
		if (p < 0.0F) return 0.0F;
		return p >= 1.0F ? -1.0F : p;
	}
}
