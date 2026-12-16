package dev.skyvisuals.cosmetics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WingFoldAndBuddySeatTest {
	/** {widest |x|, lowest y, deepest z} of a model's boxes in a pose (board pixels). */
	private static float[] extent(DesignModels.Model m, float[][] pose) {
		float[] out = {0, Float.MAX_VALUE, 0};
		float[] c = new float[3];
		for (DesignModels.Box b : m.boxes()) {
			float[] bone = b.bone() >= 0 ? pose[b.bone()] : null;
			for (float[][] face : DesignModels.CORNERS) for (float[] corner : face) {
				DesignModels.place(b, bone, corner, c);
				out[0] = Math.max(out[0], Math.abs(c[0]));
				out[1] = Math.min(out[1], c[1]);
				out[2] = Math.max(out[2], c[2]);
			}
		}
		return out;
	}

	@Test
	void restingWingsFoldAlongTheBack() {
		for (String id : DesignModels.ids(DesignModels.Slot.WINGS)) {
			DesignModels.Model m = DesignModels.get(id);
			for (double t : new double[] {0, 0.7, 2.3}) {
				float[] spread = extent(m, DesignModels.pose(m, t, 0, 0));
				float[] folded = extent(m, DesignModels.pose(m, t, 0, 1));
				float k = CosmeticRender.DESIGN_WING_SCALE;
				assertTrue(folded[0] < spread[0], id + " folds narrower");
				assertTrue(folded[0] * k < 16, id + " folded width " + folded[0] * k + " (spread " + spread[0] * k + ")");
				assertTrue(22 + (folded[1] - 22) * k > 3, id + " stays off the ground: " + folded[1]);
				assertTrue((folded[2] - 2) * k < 30, id + " not sticking out far behind: " + (folded[2] - 2) * k);
			}
			float[][] flying = DesignModels.pose(m, 0.3, 1, 0);
			assertArrayEquals(flying[0], DesignModels.pose(m, 0.3, 1)[0], id + " flies as designed");
		}
	}

	@Test
	void buddiesSitOnTheShoulderClearOfTheHead() {
		for (String id : DesignModels.ids(DesignModels.Slot.SHOULDER)) {
			float reach = DesignModels.get(id).reach();
			assertTrue(reach > 1 && reach < 6, id + " reach " + reach);
			for (boolean armor : new boolean[] {false, true}) {
				float[] seat = CosmeticRender.shoulderSeat(reach, armor);
				float inner = 6 + seat[0] - reach;
				assertTrue(inner >= (armor ? 5 : 4.5F), id + " clears the head: inner edge at " + inner);
				assertTrue(inner < (armor ? 5.6F : 5.1F), id + " still sits on the shoulder: inner edge at " + inner);
				assertEquals(armor ? -1 : -0.25F, seat[1], 1e-6, "stands on the " + (armor ? "chestplate" : "sleeve"));
			}
		}
	}
}
