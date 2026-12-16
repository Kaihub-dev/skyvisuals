package dev.skyvisuals.cosmetics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NeckFoxTest {
	/** Fox pixels to player pixels. */
	private static float px(float fox) {
		return fox * NeckFox.SCALE;
	}

	@Test
	void foxLiesAroundTheNeckWithoutEnteringTheHead() {
		for (float age = 0; age < 400; age += 7) {
			float[] p = NeckFox.pose(age, 0, false);
			// the head box spans x -3..5 around its pivot: its inner side stays outside your head and hat (4.5 px)
			assertTrue(px(p[3] - 3) >= 4.5F, "fox head clears your head at " + age);
			// it sits on top of the shoulder (head box bottom is 4 below its pivot)
			assertEquals(0, px(p[4] + 4), 0.25F, "fox head rests on the shoulder at " + age);
			// the tail box spans x 2..6 around its pivot: on the right shoulder, outside your head
			assertTrue(px(p[12] + 6) <= -4.5F, "tail clears your head at " + age);
			// the body (6 deep, 3.5 in front of its pivot) lies behind your head and hat (4.5 px), at collar height
			assertTrue(px(p[2] - 3.5F) >= 4.5F, "body clears the back of your head at " + age);
			assertTrue(px(p[1] - 3) < 0 && px(p[1] + 3) > 0, "body sits across the shoulder line at " + age);
			// the head touches the body: they meet behind the shoulder
			assertTrue(px(p[5] + 1) >= px(p[2] - 3.5F), "fox head reaches back to its body at " + age);
		}
		for (boolean armor : new boolean[] {false, true}) {
			float[] p = NeckFox.pose(0, 0, armor);
			// the stretched body (local length 4..15 from its pivot, along -x) is centred and reaches past the inner
			// sides of head and tail, so there is no gap between them seen from behind
			float near = p[0] - 4 * p[17], far = p[0] - 15 * p[17];
			assertEquals(0, near + far, 0.01F, "body is centred behind your neck (armor " + armor + ")");
			assertTrue(near > p[3] - 3 && far < p[12] + 6, "body overlaps head and tail (armor " + armor + ")");
		}
	}

	@Test
	void armorLiftsItAndTheTailFluttersInTheAir() {
		float[] bare = NeckFox.pose(100, 0, false);
		float[] armored = NeckFox.pose(100, 0, true);
		assertTrue(armored[4] < bare[4] && armored[13] < bare[13], "on a chestplate the head and tail sit higher");
		assertTrue(armored[2] > bare[2], "and the body further back, behind the helmet");
		float spread = 0;
		for (float age = 0; age < 40; age++) spread = Math.max(spread, Math.abs(NeckFox.pose(age, 1, false)[15] - NeckFox.pose(age, 0, false)[15]));
		assertTrue(spread > 0.15F, "the tail flutters in the air");
	}
}
