package dev.skyvisuals;

import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.skyblock.SlayerBoss;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SlayerBossTest {
	@Test void parsesScreenshotAndFormats() {
		var r = SlayerBoss.parse("[Lv655] ☠ §5Voidgloom\u00a0Seraph IV §e68.3M§f/§a210M❤");
		assertEquals(SlayerBoss.ENDERMAN, r.boss());
		assertEquals("Voidgloom Seraph IV", r.title());
		assertEquals(68_300_000, r.hp());
		assertEquals(210_000_000, r.max());
		assertEquals(.32524, r.fraction(), .00001);
		assertEquals("Beams at 17%", r.boss().hint(r));
		assertEquals("03:30", SlayerBoss.clock("§c03:30 YOUR SLAYER BOSS"));
		assertEquals(1234, SlayerBoss.parse("Riftstalker Bloodfiend IV 1,234/2,400❤").hp());
		assertEquals(65000, SlayerBoss.parse("Sven Packmaster II 65k❤").hp());
		assertEquals(2_000_000_000d, SlayerBoss.parse("Revenant Horror III 1.5B/2B❤").max());
		assertNull(SlayerBoss.parse("Voidcrazed Maniac 1M/2M❤"));
		assertNull(SlayerBoss.parse("Sven Alpha"));
		assertNull(SlayerBoss.parse("Atoned Champion"));
	}

	@Test void handlesShieldWithoutCallingHitsHealth() {
		var r = SlayerBoss.parse("Voidgloom Seraph IV 42 Hits");
		assertEquals(-1, r.hp());
		assertEquals(-1, r.fraction());
		assertEquals("Shield • 42 hits", r.phase());
		assertEquals(.42, r.shieldFraction());
		var hits = SlayerBoss.parse("Voidgloom Seraph IV 15/100 Hits");
		assertEquals(-1, hits.hp());
		assertEquals(.15, hits.shieldFraction());
		assertEquals(.5, SlayerBoss.parse("Voidgloom Seraph III 30 Hits").shieldFraction());
		var hp = SlayerBoss.parse("Voidgloom Seraph IV 70M/210M❤");
		assertEquals(r.phase(), hp.supplement(r).phase());
		assertEquals("", hp.supplement(SlayerBoss.parse("Voidgloom Seraph III 12 Hits")).phase());
	}

	@Test void handlesBossFamiliesAndSpecialNames() {
		assertEquals("Blast! Move away", SlayerBoss.parse("Atoned Horror BOOM!").phase());
		assertEquals("V", SlayerBoss.parse("Atoned Horror").tier());
		assertEquals(SlayerBoss.SPIDER, SlayerBoss.parse("Primordial Broodfather").boss());
		assertEquals("Conjoined", SlayerBoss.parse("Conjoined Brood").phase());
		assertEquals("Break egg sacs", SlayerBoss.SPIDER.signal("Egg Sac 9❤"));
		assertEquals("Focus pups", SlayerBoss.WOLF.addSignal("Alpha Chief Pup"));
		assertEquals("Demon split", SlayerBoss.BLAZE.addSignal("Quazii"));
		assertEquals("", SlayerBoss.BLAZE.addSignal("Spirit Rune"));
		assertEquals("", SlayerBoss.ZOMBIE.addSignal("Alpha Chief Pup"));
		assertEquals(SlayerBoss.WOLF, SlayerBoss.parse("Packmaster Soul").boss());
		assertEquals("Pups at 50%", SlayerBoss.WOLF.hint(SlayerBoss.parse("Sven Packmaster IV 6M/10M❤")));
		assertEquals("Match ASHEN", SlayerBoss.parse("ASHEN Inferno Demonlord III 1M/10M❤").phase());
		assertEquals("Twinclaws!", SlayerBoss.VAMPIRE.signal("TWINCLAWS 1.2s"));
		assertEquals("Steak Stake!", SlayerBoss.VAMPIRE.hint(SlayerBoss.parse("Riftstalker Bloodfiend V 600/3,000❤")));
	}

	@Test void importsOldSliderAndDropsPetOverlay() {
		var cfg = ConfigManager.GSON.fromJson("""
			{"world":{"endermanBossScale":0.55},"hud":{"petHud":true,"layout":{"pet":{"x":4},"hotbar":{"x":15}}}}
			""", SkyVisualsConfig.class).sanitize();
		assertEquals(.55F, cfg.world.slayerBossScale);
		assertFalse(cfg.hud.layout.containsKey("pet"));
		assertEquals(15, cfg.hud.layout.get("hotbar").x);
		String saved = ConfigManager.GSON.toJson(cfg);
		assertFalse(saved.contains("petHud"));
		assertFalse(saved.contains("endermanBossScale"));
		assertTrue(saved.contains("slayerBossScale"));
	}
}
