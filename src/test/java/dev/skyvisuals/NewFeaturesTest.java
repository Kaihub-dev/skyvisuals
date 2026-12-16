package dev.skyvisuals;

import dev.skyvisuals.combat.HitEffects;
import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.hud.HudLayout;
import dev.skyvisuals.settings.SwingPresets;
import dev.skyvisuals.skyblock.PartyFinderStats;
import dev.skyvisuals.skyblock.SlayerTracker;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NewFeaturesTest {
	// ---- defaults stay vanilla --------------------------------------------------------------------------------

	@Test
	void newFeaturesAreOffByDefault() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		assertFalse(c.combat.hitColorEnabled || c.combat.hitParticles || c.combat.damageNumbers);
		assertFalse(c.world.customOutline || c.world.customFog);
		assertTrue(c.world.showRain && c.world.rainSound);
		assertFalse(c.skyblock.etherWarp || c.skyblock.beaconHelper || c.skyblock.slayerTracker || c.skyblock.partyFinderStats);
		assertTrue(c.mainMenu.enabled, "the Sky Visuals main menu is the main menu");
		assertFalse(c.hud.themedTitles || c.hud.themedActionBar);
		assertFalse(c.chat.collapseDuplicates || c.chat.highlightKeywords || c.chat.imagePreviews);
		assertTrue(c.hud.layout.isEmpty());
		assertFalse(c.itemAnimation.blockhit);
		assertFalse(c.skybox.dayNightTransition);
		assertEquals(HitEffects.VANILLA_HIT_COLOR, c.combat.hitColor, "default hit color is the vanilla red");
	}

	@Test
	void sanitizeFixesShortcutsAndLayout() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		c.skyblock.shortcuts = new java.util.ArrayList<>(List.of("/a"));
		c.hud.layout.put("hotbar", new SkyVisualsConfig.Offset(99_999, -99_999));
		c.hud.layout.put(null, new SkyVisualsConfig.Offset());
		c.combat.hitParticleCount = 500;
		c.world.fogDistance = Float.NaN;
		c.sanitize();
		assertEquals(SkyVisualsConfig.SHORTCUT_COUNT, c.skyblock.shortcuts.size());
		assertEquals("/a", c.skyblock.shortcuts.getFirst());
		assertEquals("/pets", c.skyblock.shortcuts.get(1), "missing entries are filled from the defaults");
		assertEquals(4000, c.hud.layout.get("hotbar").x);
		assertEquals(-4000, c.hud.layout.get("hotbar").y);
		assertFalse(c.hud.layout.containsKey(null));
		assertEquals(40, c.combat.hitParticleCount);
		assertEquals(0.25F, c.world.fogDistance);
	}

	@Test
	void newSectionsSurviveJsonRoundTrip() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		c.hud.layout.put("health", new SkyVisualsConfig.Offset(5, -7));
		c.combat.hitColor = 0x80123456;
		c.skybox.nightPreset = SkyVisualsConfig.SkyPreset.AURORA;
		SkyVisualsConfig copy = ConfigManager.copy(c);
		assertEquals(5, copy.hud.layout.get("health").x);
		assertEquals(0x80123456, copy.combat.hitColor);
		assertEquals(SkyVisualsConfig.SkyPreset.AURORA, copy.skybox.nightPreset);
		assertTrue(ConfigManager.sameContent(c, copy));
	}

	// ---- swing presets ----------------------------------------------------------------------------------------

	@Test
	void presetsSetValuesAndVanillaRestores() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		SwingPresets.OLD_1_7.applyTo(c);
		assertTrue(c.itemAnimation.blockhit);
		assertEquals("OLD_1_7", c.itemAnimation.preset);
		assertFalse(c.itemAnimation.isVanilla());
		SwingPresets.VANILLA.applyTo(c);
		assertTrue(c.itemAnimation.isVanilla());
		assertEquals(SwingPresets.VANILLA, SwingPresets.byName("nope"));
	}

	// ---- HUD layout snapping ----------------------------------------------------------------------------------

	@Test
	void snapToCenterAndEdges() {
		int[] s = HudLayout.snap(107, 50, 20, 10, 240, 200, 4);
		assertEquals(110, s[0], "center 117 snaps to the screen center 120");
		assertEquals(120, s[2]);
		assertEquals(-1, s[3], "y far from any guide");
		int[] e = HudLayout.snap(2, 188, 20, 10, 240, 200, 4);
		assertEquals(0, e[0]);
		assertEquals(190, e[1], "bottom edge snaps to the screen bottom");
		int[] free = HudLayout.snap(40, 40, 20, 10, 240, 200, 4);
		assertArrayEquals(new int[] {40, 40, -1, -1}, free);
	}

	// ---- slayer tracker ---------------------------------------------------------------------------------------

	@Test
	void slayerQuestTiming() {
		SlayerTracker t = new SlayerTracker();
		assertTrue(t.onChat("  SLAYER QUEST STARTED!", 1_000));
		assertEquals(SlayerTracker.State.GRINDING, t.state);
		t.onSidebar(List.of("Slayer Quest", "Voidgloom Seraph IV", "Slay the boss!"), 61_000);
		assertEquals(SlayerTracker.State.BOSS, t.state);
		assertTrue(t.onChat("  NICE! SLAYER BOSS SLAIN!", 91_000));
		assertEquals(30_000, t.lastBossMs);
		assertEquals(90_000, t.lastQuestMs);
		assertEquals(1, t.kills);
		assertTrue(t.onChat("   RNG Meter - 1,234,567 Stored XP", 92_000));
		assertEquals(1_234_567, t.rngXp);
		assertTrue(t.onChat("RARE DROP! (Summoning Eye) (+123% ✯ Magic Find)", 93_000));
		assertTrue(t.onChat("CRAZY RARE DROP!  (Judgement Core)", 94_000));
		assertEquals(1, t.drops.get("Summoning Eye"));
		assertEquals("Judgement Core", t.lastDrop);
		assertEquals("30.0s", SlayerTracker.time(30_000));
		assertEquals("1:30", SlayerTracker.time(90_000));
		assertFalse(t.onChat("Hello there", 95_000));
	}

	@Test
	void dropsBeforeAnySlayerQuestAreIgnored() {
		SlayerTracker t = new SlayerTracker();
		assertFalse(t.onChat("RARE DROP! (Enchanted Book)", 0));
		assertTrue(t.drops.isEmpty());
	}

	// ---- party tracker ----------------------------------------------------------------------------------------

	@Test
	void partyFinderJoinLine() {
		assertArrayEquals(new String[] {"Bob", "Mage", "32"}, PartyFinderStats.parseJoin("Party Finder > Bob joined the dungeon group! (Mage Level 32)"));
		assertNull(PartyFinderStats.parseJoin("Party > Bob: hi"));
	}

	@Test
	void newRoundDefaultsAreOff() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		assertFalse(c.chat.filterAfk || c.chat.filterLobbyJoins || c.chat.filterAbilityCooldown || c.chat.filterAbilityDamage || c.chat.filterBlocksInWay);
		assertFalse(c.hud.rarityBackgrounds || c.animations.inventoryOpen || c.animations.themedSlotHighlight || c.combat.particleLimiter);
		assertEquals(1.0F, c.combat.hurtTilt);
		assertFalse(c.combat.smoothHurtTilt);
	}

	@Test
	void chatFilterPatterns() {
		SkyVisualsConfig.Chat c = new SkyVisualsConfig.Chat();
		c.filterAfk = c.filterLobbyJoins = c.filterAbilityCooldown = c.filterAbilityDamage = c.filterBlocksInWay = true;
		assertTrue(dev.skyvisuals.chat.ChatFilters.matches(c, "You are now AFK."));
		assertTrue(dev.skyvisuals.chat.ChatFilters.matches(c, "[MVP+] Technoblade joined the lobby!"));
		assertTrue(dev.skyvisuals.chat.ChatFilters.matches(c, "This ability is on cooldown for 1s."));
		assertTrue(dev.skyvisuals.chat.ChatFilters.matches(c, "Your Implosion hit 3 enemies for 1,234,567.8 damage."));
		assertTrue(dev.skyvisuals.chat.ChatFilters.matches(c, "There are blocks in the way!"));
		assertFalse(dev.skyvisuals.chat.ChatFilters.matches(c, "Party > Bob: You are now AFK."));
		c.filterAfk = false;
		assertFalse(dev.skyvisuals.chat.ChatFilters.matches(c, "You are now AFK."), "each filter has its own switch");
		c.customFilter = "^\\[NPC\\]";
		assertTrue(dev.skyvisuals.chat.ChatFilters.matches(c, "[NPC] Elle: hi"));
		c.customFilter = "([";
		assertFalse(dev.skyvisuals.chat.ChatFilters.matches(c, "anything"), "a broken regex filters nothing");
	}

	@Test
	void rarityFromLore() {
		assertEquals(dev.skyvisuals.hud.RarityGlow.Rarity.LEGENDARY,
			dev.skyvisuals.hud.RarityGlow.fromLore(List.of("Damage: +260", "", "LEGENDARY DUNGEON SWORD")));
		assertEquals(dev.skyvisuals.hud.RarityGlow.Rarity.VERY_SPECIAL, dev.skyvisuals.hud.RarityGlow.fromLore(List.of("VERY SPECIAL")));
		assertEquals(dev.skyvisuals.hud.RarityGlow.Rarity.MYTHIC, dev.skyvisuals.hud.RarityGlow.fromLore(List.of("a MYTHIC CHESTPLATE a")), "recombobulated marker");
		assertEquals(dev.skyvisuals.hud.RarityGlow.Rarity.UNCOMMON, dev.skyvisuals.hud.RarityGlow.fromLore(List.of("UNCOMMON")));
		assertNull(dev.skyvisuals.hud.RarityGlow.fromLore(List.of("Just a stick")));
	}

	@Test
	void hiddenParticleList() {
		var ids = dev.skyvisuals.world.ParticleLimiter.parse(" witch, minecraft:crit ,,END_ROD");
		assertEquals(3, ids.size());
		assertTrue(ids.contains(net.minecraft.resources.Identifier.withDefaultNamespace("witch")));
		assertTrue(ids.contains(net.minecraft.resources.Identifier.withDefaultNamespace("end_rod")));
	}

	// ---- misc helpers -----------------------------------------------------------------------------------------

	@Test
	void damageNumberFormatting() {
		assertEquals("4.5", HitEffects.format(4.5F));
		assertEquals("123", HitEffects.format(123.4F));
		assertEquals("12.5k", HitEffects.format(12_500));
		assertEquals("1.2M", HitEffects.format(1_234_567));
	}

	@Test
	void imageLinkDetection() {
		assertTrue(dev.skyvisuals.chat.ImagePreview.isImageLink(URI.create("https://i.imgur.com/abc")));
		assertTrue(dev.skyvisuals.chat.ImagePreview.isImageLink(URI.create("https://example.com/a/b.PNG")));
		assertFalse(dev.skyvisuals.chat.ImagePreview.isImageLink(URI.create("http://example.com/a.png")), "only https");
		assertFalse(dev.skyvisuals.chat.ImagePreview.isImageLink(URI.create("https://example.com/page")));
	}

	@Test
	void etherWarpRange() {
		net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
		assertEquals(-1, dev.skyvisuals.skyblock.EtherWarp.range(tag));
		tag.putByte("ethermerge", (byte) 1);
		assertEquals(57, dev.skyvisuals.skyblock.EtherWarp.range(tag));
		tag.putInt("tuned_transmission", 4);
		assertEquals(61, dev.skyvisuals.skyblock.EtherWarp.range(tag));
		net.minecraft.nbt.CompoundTag conduit = new net.minecraft.nbt.CompoundTag();
		conduit.putString("id", "ETHERWARP_CONDUIT");
		assertEquals(57, dev.skyvisuals.skyblock.EtherWarp.range(conduit));
	}
}
