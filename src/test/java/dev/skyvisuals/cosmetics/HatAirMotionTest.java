package dev.skyvisuals.cosmetics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HatAirMotionTest {
	@Test
	void onTheGroundAHatOnlyIdles() {
		for (String id : new String[] {"PROPELLER_CAP", "JESTER_HAT", "STAR_CIRCLET", "BUNNY_EARS", "CLOCKWORK_TOP_HAT"}) {
			DesignModels.Model m = DesignModels.get(id);
			assertNotNull(m, id);
			assertFalse(m.bones().isEmpty(), id + " has bones");
			float[][] idle = DesignModels.pose(m, 1.3, 0), ground = DesignModels.airPose(m, 1.3, 0, 0);
			for (int i = 0; i < idle.length; i++) assertArrayEquals(idle[i], ground[i], 1e-6F, id + " bone " + i);
		}
	}

	@Test
	void thePropellerSpinsOnItsOwnClockAndKeepsItsPlace() {
		DesignModels.Model m = DesignModels.get("PROPELLER_CAP");
		float[] idle = DesignModels.pose(m, 1.3, 0)[0];
		// half a fast turn (0.15 s of its 0.3 s) later on the air clock the blades point the other way, in the air or landed
		for (float air : new float[] {1, 0}) {
			float[] half = DesignModels.airPose(m, 1.3, 0.15, air)[0];
			assertEquals(-idle[0], half[0], 1e-4, "cos");
			assertEquals(-idle[2], half[2], 1e-4, "sin");
		}
	}

	@Test
	void otherMotionFadesInWithTheAirShare() {
		DesignModels.Model m = DesignModels.get("CLOCKWORK_TOP_HAT");
		// the lid (bone 0) opens 80 degrees about x in the air; t = 1 is clear of its idle rattle
		assertEquals(1, DesignModels.airPose(m, 1, 0, 0)[0][4], 1e-4);
		assertEquals(Math.cos(Math.toRadians(40)), DesignModels.airPose(m, 1, 0, 0.5F)[0][4], 1e-4);
		assertEquals(Math.cos(Math.toRadians(80)), DesignModels.airPose(m, 1, 0, 1)[0][4], 1e-4);
	}

	@Test
	void theAirShareRisesFastAndWindsDown() {
		float share = 0;
		for (int i = 0; i < 6; i++) share = CosmeticRender.airShare(share, true, 0.05F);
		assertTrue(share > 0.9F, "in the air after 0.3 s: " + share);
		float before = share;
		share = CosmeticRender.airShare(share, false, 0.05F);
		assertTrue(share < before && share > 0.8F, "still spinning just after landing: " + share);
		for (int i = 0; i < 40; i++) share = CosmeticRender.airShare(share, false, 0.05F);
		assertTrue(share < 0.05F, "stopped two seconds after landing: " + share);
	}
}
