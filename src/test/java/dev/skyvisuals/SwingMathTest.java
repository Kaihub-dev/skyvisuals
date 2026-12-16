package dev.skyvisuals;

import dev.skyvisuals.anim.SwingMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SwingMathTest {
	@Test
	void vanillaDurationMatchesGame() {
		assertEquals(6, SwingMath.visualDurationTicks(6, -1, -1, false));
		assertEquals(4, SwingMath.visualDurationTicks(6, 1, -1, false), "Haste II: 6 - 2");
		assertEquals(8, SwingMath.visualDurationTicks(6, -1, 0, false), "Mining Fatigue I: 6 + 2");
		assertEquals(5, SwingMath.visualDurationTicks(6, 0, 2, false), "haste wins over fatigue, like vanilla");
	}

	@Test
	void ignoreHasteRestoresBaseDuration() {
		assertEquals(6, SwingMath.visualDurationTicks(6, 1, -1, true));
		assertEquals(6, SwingMath.visualDurationTicks(6, 255, -1, true));
		assertEquals(8, SwingMath.visualDurationTicks(6, 1, 0, true), "ignoring haste does not ignore fatigue");
	}

	@Test
	void durationNeverDropsBelowOneTick() {
		assertEquals(1, SwingMath.visualDurationTicks(6, 50, -1, false));
	}

	@Test
	void ignoreHasteHasNoEffectWithoutHaste() {
		assertEquals(SwingMath.visualDurationTicks(6, -1, -1, false), SwingMath.visualDurationTicks(6, -1, -1, true));
	}

	@Test
	void progressScalesWithSpeed() {
		assertEquals(0.5F, SwingMath.progress(3, 6, 1.0F), 1e-6);
		assertEquals(0.25F, SwingMath.progress(3, 6, 0.5F), 1e-6);
		assertEquals(-1.0F, SwingMath.progress(3, 6, 2.0F), 1e-6);
		assertEquals(-1.0F, SwingMath.progress(6, 6, 1.0F), 1e-6);
	}
}
