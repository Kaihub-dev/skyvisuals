package dev.skyvisuals;

import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.settings.DungeonPresets;
import dev.skyvisuals.skyblock.DungeonParty;
import dev.skyvisuals.skyblock.PartyDashboard;
import dev.skyvisuals.skyblock.SessionStats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PersonalizationTest {
	@Test void customSlotsSurviveSwitchingAndCopy() {
		var c = new SkyVisualsConfig();
		c.theme.custom = true;
		c.theme.palette().accent = 0xFFAABBCC;
		c.theme.slot = SkyVisualsConfig.PaletteSlot.EMBER;
		assertNotEquals(0xFFAABBCC, c.theme.palette().accent);
		var copy = ConfigManager.copy(c);
		assertTrue(copy.theme.custom);
		ThemePalette.MONO.applyTo(copy);
		assertFalse(copy.theme.custom);
		copy.theme.slot = SkyVisualsConfig.PaletteSlot.LAGOON;
		assertEquals(0xFFAABBCC, copy.theme.palette().accent);
	}

	@Test void resetUsesActivePaletteAndClearsOnlyDungeonOffsets(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
		var registry = new dev.skyvisuals.settings.SettingsRegistry(dir);
		var c = new SkyVisualsConfig();
		c.theme.slot = SkyVisualsConfig.PaletteSlot.ORCHID;
		int accent = c.theme.orchid.accent;
		c.theme.orchid.accent = 0xFF112233;
		registry.byId("theme.accent").reset(c);
		assertEquals(accent, c.theme.orchid.accent);
		assertTrue(registry.byId("theme.accent").isDefault(c));
		c.hud.layout.put("party", new SkyVisualsConfig.Offset(10, 4));
		c.hud.layout.put("hotbar", new SkyVisualsConfig.Offset(17, 0));
		DungeonPresets.store(c);
		registry.resetCategory(c, dev.skyvisuals.settings.Category.DUNGEONS);
		assertTrue(c.dungeons.layouts.isEmpty());
		assertFalse(c.hud.layout.containsKey("party"));
		assertTrue(c.hud.layout.containsKey("hotbar"));
	}

	@Test void visualBounds() {
		var c = new SkyVisualsConfig();
		c.world.selfScale = -1;
		c.world.playerScale = 3;
		c.world.endermanBossScale = 7;
		c.theme.palette().opacity = -1;
		c.animations.menuSeconds = -1;
		c.sanitize();
		assertEquals(.25F, c.world.selfScale);
		assertEquals(1, c.world.playerScale);
		assertEquals(2, c.world.endermanBossScale);
		assertEquals(.5F, c.theme.palette().opacity);
		assertEquals(0, c.animations.menuSeconds);
	}

	@Test void presetKeepsIndependentOffsetsAndDoesNotTouchCommands() {
		var c = new SkyVisualsConfig();
		c.dungeons.preset = SkyVisualsConfig.DungeonPreset.FLOOR_7;
		DungeonPresets.load(c);
		assertTrue(c.dungeons.terminalTracker && c.dungeons.dragonHud && c.dungeons.partyDashboard);
		assertFalse(c.dungeons.scoreCallouts);
		c.hud.layout.put("party", new SkyVisualsConfig.Offset(10, 4));
		c.hud.layout.put("hotbar", new SkyVisualsConfig.Offset(17, 0));
		c.dungeons.hudScale = .9F;
		DungeonPresets.store(c);
		c.hud.layout.get("party").x = 99;
		c.dungeons.preset = SkyVisualsConfig.DungeonPreset.MINIMAL;
		DungeonPresets.load(c);
		assertFalse(c.hud.layout.containsKey("party"));
		assertFalse(c.dungeons.partyDashboard);
		c = ConfigManager.copy(c);
		c.dungeons.preset = SkyVisualsConfig.DungeonPreset.FLOOR_7;
		DungeonPresets.load(c);
		assertEquals(10, c.hud.layout.get("party").x);
		assertEquals(17, c.hud.layout.get("hotbar").x);
		assertEquals(.9F, c.dungeons.hudScale);
	}

	@Test void explicitReadinessOnly() {
		var p = new PartyDashboard();
		var lines = List.of("[312] Steve (Mage XLV)", "[13] Alex (Tank 12) [READY]");
		p.update(DungeonParty.parse(lines));
		p.tab(lines);
		var steve = p.members().getFirst();
		assertEquals("?", p.status(steve));
		assertEquals("Ready", p.status(p.members().getLast()));
		p.onLine("You are now ready! (2/5)", "Steve");
		assertEquals("Ready", p.status(steve));
		p.onLine("[MVP+] Steve is no longer ready!", "Steve");
		assertEquals("Waiting", p.status(steve));
		p.onLine("Party > Alex: Steve is ready!", "Steve");
		assertEquals("Waiting", p.status(steve));
		p.onLine("Steve has left the party.", "Steve");
		assertEquals(1, p.members().size());
		p.clear();
		assertEquals("?", p.status(steve));
	}

	@Test void manualCorrectionsPreserveLaterTransactions() {
		var s = new SessionStats();
		s.sample(50000, 0);
		s.sample(40000, 1000);
		s.sample(40500, 60000);
		assertTrue(s.correct("+1000"));
		assertEquals("3,000", s.hourly());
		assertTrue(s.correct("-20.5"));
		assertEquals(295, s.net());
		assertEquals("50", s.earned());
		assertEquals("1,000", s.spent());
		for (String bad : List.of("0", "-", "1.01", "++5", "1e2", "9999999999999999999")) assertFalse(s.correct(bad));
		assertEquals(9795, s.corrections());
		s.excludeLast();
		assertEquals(-205, s.net());
	}

	@Test void temporarySidebarLossRetainsBalanceButPausesClock() {
		var s = new SessionStats();
		s.sample(15000, 0);
		s.sample(15000, 500);
		s.hide();
		s.sample(16500, 9000);
		assertEquals(1500, s.net());
		assertEquals(500, s.elapsed());
	}

	@Test void purseTracksObservedDeltasOnly() {
		var s = new SessionStats();
		assertEquals(-1, SessionStats.purse(List.of("Bank: 17", "Purse: 2.5M")));
		s.sample(SessionStats.purse(List.of("⏣ Purse: 1,000.5 (+5)")), 1);
		s.sample(SessionStats.purse(List.of("Piggy: 1,200.5")), 2001);
		s.sample(11005, 60001);
		assertEquals(1000, s.net());
		assertEquals("6,000", s.hourly());
		s.sample(1005, 60010);
		s.excludeLast();
		s.excludeLast();
		assertEquals(1000, s.net());
		s.pause();
		s.sample(99999, 90000);
		assertEquals(1000, s.net());
		assertEquals(60009, s.elapsed());
		s.message("> EXTRA STATS <");
		s.message("> EXTRA STATS <");
		s.newWorld();
		s.message("KUUDRA DOWN!");
		s.message("NICE! SLAYER BOSS SLAIN!");
		assertEquals(2, s.runs());
		assertEquals(1, s.kills());
	}
}
