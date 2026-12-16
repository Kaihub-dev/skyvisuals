package dev.skyvisuals;

import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.ItemKind;
import dev.skyvisuals.hud.LowHealthWarning;
import dev.skyvisuals.perf.Culling;
import dev.skyvisuals.view.Zoom;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CameraAndPerformanceTest {
	@Test
	void smoothZoomEasesAndSnaps() {
		assertEquals(2.5F, Zoom.next(1, 4), 1e-6, "half way per tick");
		assertEquals(4.0F, Zoom.next(3.995F, 4), 1e-6, "snaps when close");
		assertEquals(1.0F, Zoom.next(1.005F, 1), 1e-6);
	}

	@Test
	void scrollZoomStaysInRange() {
		assertTrue(Zoom.scrolled(4, 1) > 4);
		assertTrue(Zoom.scrolled(4, -1) < 4);
		assertEquals(Zoom.MAX, Zoom.scrolled(Zoom.MAX, 1), 1e-6);
		assertEquals(Zoom.MIN, Zoom.scrolled(Zoom.MIN, -1), 1e-6);
	}

	@Test
	void distanceLimits() {
		assertFalse(Culling.beyond(1e9, 0), "0 means no limit");
		assertTrue(Culling.beyond(49 * 49, 48));
		assertFalse(Culling.beyond(48 * 48, 48));
	}

	@Test
	void lowHealthWarningStrength() {
		assertEquals(0, LowHealthWarning.strength(0.5F, 0.3F, 0));
		assertEquals(0, LowHealthWarning.strength(0.0F, 0.3F, 0), "dead: nothing");
		assertTrue(LowHealthWarning.strength(0.25F, 0.3F, 250) > 0);
		float low = LowHealthWarning.strength(0.05F, 0.3F, 250);
		float high = LowHealthWarning.strength(0.28F, 0.3F, 250);
		assertTrue(low > high, "stronger the lower the health");
		for (long t = 0; t < 3000; t += 37) assertTrue(LowHealthWarning.strength(0.1F, 0.3F, t) <= 1);
	}

	@Test
	void perItemProfiles() {
		SkyVisualsConfig.ItemAnimation a = new SkyVisualsConfig().itemAnimation;
		a.itemScale = 0.8F;
		a.sword.scale = 1.4F;
		assertEquals(0.8F, a.profile(ItemKind.SWORD).scale, 1e-6, "global values while per-item is off");
		a.perItem = true;
		assertEquals(1.4F, a.profile(ItemKind.SWORD).scale, 1e-6);
		assertEquals(1.0F, a.profile(ItemKind.BOW).scale, 1e-6);
		assertEquals(0.8F, a.profile(ItemKind.OTHER).scale, 1e-6, "other items keep the global values");
		assertFalse(a.isVanilla());
	}

	@Test
	void newOptionsDefaultToVanilla() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		assertTrue(c.itemAnimation.isVanilla());
		assertEquals(1.0F, c.camera.fireHeight);
		assertFalse(c.camera.fullbright || c.camera.hideNausea || c.camera.hideBlindness || c.camera.lowHealthWarning);
		SkyVisualsConfig.Performance p = c.performance;
		assertEquals(0, p.armorStandDistance + p.entityDistance + p.nameTagDistance + p.blockEntityDistance + p.backgroundFps);
		assertEquals(0, c.hud.inventoryScale);
	}

	@Test
	void recommendedPerformance() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		dev.skyvisuals.settings.SettingsRegistry.applyRecommendedPerformance(c);
		assertTrue(c.performance.armorStandDistance > 0 && c.performance.blockEntityDistance > 0);
		assertTrue(c.combat.particleLimiter);
	}
}
