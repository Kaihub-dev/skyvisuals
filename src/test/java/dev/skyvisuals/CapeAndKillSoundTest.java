package dev.skyvisuals;

import dev.skyvisuals.combat.CustomSounds;
import dev.skyvisuals.cosmetics.CapePhysics;
import dev.skyvisuals.cosmetics.CosmeticsLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CapeAndKillSoundTest {
	private static double[] tip(CapePhysics cape, float yaw) {
		double[] p = new double[3];
		cape.local(CapePhysics.SEGMENTS, 1, yaw, p);
		return p;
	}

	@Test
	void standingStillTheCapeHangsDown() {
		CapePhysics cape = new CapePhysics();
		Vec3 anchor = new Vec3(10, 70, 10);
		for (int i = 0; i < 200; i++) cape.tick(anchor, 0, 0.5);
		double[] t = tip(cape, 0);
		assertEquals(CapePhysics.LENGTH, t[1], 0.05, "hangs its full length down");
		assertTrue(t[2] > 0.1 && t[2] < 0.2, "leans out a little, like the vanilla cape: " + t[2]);
		assertEquals(0, t[0], 1e-6, "no sideways drift");
	}

	@Test
	void walkingForwardTheCapeTrailsBehind() {
		for (float yaw : new float[] {0, 90, -135}) {
			CapePhysics cape = new CapePhysics();
			double r = Math.toRadians(yaw);
			double fx = -Math.sin(r), fz = Math.cos(r);
			for (int i = 0; i < 200; i++) cape.tick(new Vec3(fx * 0.25 * i, 70, fz * 0.25 * i), yaw, 0.5);
			double[] t = tip(cape, yaw);
			assertTrue(t[2] > 0.4, "trails backwards at yaw " + yaw + ": " + t[2]);
			assertTrue(t[1] > 0.2, "still hangs below the shoulders: " + t[1]);
			assertEquals(0, t[0], 0.02, "stays centered at yaw " + yaw);
		}
	}

	@Test
	void walkingBackwardsTheCapeNeverEntersTheBody() {
		CapePhysics cape = new CapePhysics();
		for (int i = 0; i < 200; i++) cape.tick(new Vec3(0, 70, -0.2 * i), 0, 0.5);
		double[] p = new double[3];
		for (int i = 1; i <= CapePhysics.SEGMENTS; i++) {
			cape.local(i, 1, 0, p);
			assertTrue(p[2] >= -1e-6, "point " + i + " in front of the back: " + p[2]);
		}
	}

	@Test
	void everyPointStaysClearOfACrouchingBackAndSwingingLegs() {
		CapePhysics cape = new CapePhysics();
		double lean = CapePhysics.REST_FLARE + CapePhysics.CROUCH_LEAN, legs = 0.8;
		for (int i = 0; i < 200; i++) cape.tick(new Vec3(0, 70, 0), 0, 0.5, lean, legs);
		double[] p = new double[3];
		for (int i = 1; i <= CapePhysics.SEGMENTS; i++) {
			cape.local(i, 1, 0, p);
			assertTrue(p[2] >= CapePhysics.behind(p[1], lean, legs) - 1e-6, "point " + i + " behind the body: " + p[2] + " at depth " + p[1]);
		}
		// turned since the last tick: still drawn behind the body
		for (int i = 1; i <= CapePhysics.SEGMENTS; i++) {
			cape.local(i, 0.5F, 40, p);
			assertTrue(p[2] >= CapePhysics.behind(p[1], lean, legs) - 1e-6, "turned point " + i + ": " + p[2]);
		}
	}

	@Test
	void theBodyProfileFollowsTheBackThenTheLegs() {
		assertEquals(0.03 + 0.1 * 0.5, CapePhysics.behind(0.5, 0.1, 0.8), 1e-9, "the back's lean above the hips");
		assertEquals(0.03 + 0.1 * 0.75 + 0.8 * 0.25, CapePhysics.behind(1.0, 0.1, 0.8), 1e-9, "the legs' swing below them");
	}

	@Test
	void restingOnTheBodyItSettlesWithoutJitter() {
		CapePhysics cape = new CapePhysics();
		double lean = CapePhysics.REST_FLARE + CapePhysics.CROUCH_LEAN;
		for (int i = 0; i < 100; i++) cape.tick(new Vec3(0, 70, 0), 0, 0.5, lean, 0.3);
		double[] a = tip(cape, 0);
		cape.tick(new Vec3(0, 70, 0), 0, 0.5, lean, 0.3);
		double[] b = tip(cape, 0);
		assertEquals(a[1], b[1], 1e-3, "no bobbing");
		assertEquals(a[2], b[2], 1e-3, "no bouncing off the back");
	}

	@Test
	void fallingNeverFlipsTheCapeOverTheShoulders() {
		CapePhysics cape = new CapePhysics();
		for (int i = 0; i < 100; i++) cape.tick(new Vec3(0, 70, 0), 0, 0.5);
		double[] p = new double[3];
		for (int i = 0; i < 40; i++) {
			cape.tick(new Vec3(0, 70 - 0.03 * i * i, 0), 0, 0.5);
			for (int k = 1; k <= CapePhysics.SEGMENTS; k++) {
				cape.local(k, 1, 0, p);
				assertTrue(p[1] >= -1e-6, "point " + k + " above the shoulders after " + i + " ticks: " + p[1]);
			}
		}
	}

	@Test
	void fallingLiftsTheCape() {
		CapePhysics cape = new CapePhysics();
		for (int i = 0; i < 100; i++) cape.tick(new Vec3(0, 70, 0), 0, 0.5);
		for (int i = 0; i < 12; i++) cape.tick(new Vec3(0, 70 - 0.06 * i * i, 0), 0, 0.5);
		assertTrue(tip(cape, 0)[1] < 0.9, "the bottom rises while falling");
	}

	@Test
	void teleportResetsInsteadOfStretching() {
		CapePhysics cape = new CapePhysics();
		cape.tick(new Vec3(0, 70, 0), 0, 0.5);
		cape.tick(new Vec3(500, 90, 500), 0, 0.5);
		assertEquals(CapePhysics.LENGTH, tip(cape, 0)[1], 0.05);
	}

	@Test
	void wingPoses() {
		float idle = dev.skyvisuals.cosmetics.CosmeticRender.wingFold(false, false, false, false);
		float run = dev.skyvisuals.cosmetics.CosmeticRender.wingFold(false, false, true, true);
		float fly = dev.skyvisuals.cosmetics.CosmeticRender.wingFold(true, false, false, true);
		assertTrue(idle > 0.2F && idle < 0.6F, "standing: wings rest half open, not clamped shut");
		assertTrue(run > idle && fly == 0, "running tucks them back, flying spreads them");
	}

	@Test
	void killSounds() {
		assertTrue(CustomSounds.isDeathSound(Identifier.withDefaultNamespace("entity.zombie.death")));
		assertFalse(CustomSounds.isDeathSound(Identifier.withDefaultNamespace("entity.zombie.hurt")));
		assertFalse(CustomSounds.isDeathSound(Identifier.withDefaultNamespace("block.glass.break")));
		for (String rune : new String[] {"BLOOD_RUNE", "SNOW_RUNE", "LIGHTNING_RUNE", "MUSIC_RUNE", "HEARTS_RUNE", "SPIRIT_RUNE",
				"SOULTWIST_RUNE", "JERRY_RUNE", "PESTILENCE_RUNE", "BARK_TUNES_RUNE", "MEOW_MUSIC_RUNE", "HEARTSPLOSION_RUNE", "EXPLOSIFALL_RUNE"}) {
			assertFalse(CustomSounds.KILL_SOUNDS.get(rune).isEmpty(), rune);
		}
		assertTrue(CustomSounds.KILL_SOUNDS.containsKey("DING"), "simple sounds work as kill sounds too");
		assertEquals("NONE", new dev.skyvisuals.config.SkyVisualsConfig().combat.killSound);
	}

}
