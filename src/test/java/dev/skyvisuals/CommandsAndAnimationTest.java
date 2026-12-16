package dev.skyvisuals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyvisuals.anim.Easing;
import dev.skyvisuals.anim.SwingStateMachine;
import dev.skyvisuals.commands.PartyCommandParser;
import dev.skyvisuals.commands.PartyCommandParser.Type;
import dev.skyvisuals.commands.PartyLeader;
import dev.skyvisuals.commands.RequestGate;
import dev.skyvisuals.commands.SkyblockStats;
import dev.skyvisuals.commands.StatsCard;
import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.ThemePalette;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CommandsAndAnimationTest {
	private static final String PARTY = new SkyVisualsConfig.Commands().partyMessagePattern;

	// ---- swing state machine ------------------------------------------------------------------------------

	@Test
	void partyLeavesAndJoinsAreRecognized() {
		assertEquals("Bob", PartyLeader.left("[VIP] Bob has left the party."));
		assertEquals("Bob", PartyLeader.left("[MVP+] Bob has been removed from the party."));
		assertEquals("Bob", PartyLeader.left("Kicked [MVP++] Bob because they were offline."));
		assertEquals("Bob_2", PartyLeader.left("Bob_2 was removed from your party because they disconnected."));
		assertNull(PartyLeader.left("[VIP] Bob has disconnected, they have 5 minutes to rejoin before they are removed from the party."),
			"a disconnect alone is not a leave: they can rejoin");
		assertNull(PartyLeader.left("Party > [VIP] Eve: Bob has left the party."), "players typing it don't count");
		assertNull(PartyLeader.left("You left the party."));
		assertEquals("Dan", PartyLeader.joined("[VIP] Dan joined the party."));
		assertEquals("Dan", PartyLeader.joined("Party Finder > Dan joined the dungeon group! (Mage Level 30)"));
		assertNull(PartyLeader.joined("Party > Eve: Dan joined the party."));
	}

	@Test
	void onlyThePartyLeaderRunsLeaderCommands() {
		PartyLeader.forget();
		assertEquals(PartyLeader.Lead.UNKNOWN, PartyLeader.lead("Me"), "nothing seen yet");
		PartyLeader.onLine("You have joined [MVP+] Bob's party!", "Me");
		assertEquals(PartyLeader.Lead.NO, PartyLeader.lead("Me"));
		PartyLeader.onLine("Party > [MVP+] Bob: Party Leader: Me", "Me");
		assertEquals(PartyLeader.Lead.NO, PartyLeader.lead("Me"), "players typing it don't count");
		PartyLeader.onLine("The party was transferred to [VIP] me by [MVP+] Bob", "Me");
		assertEquals(PartyLeader.Lead.YES, PartyLeader.lead("Me"), "names compare case-insensitively");
		PartyLeader.onLine("[VIP] Me has promoted [MVP++] Carl to Party Leader", "Me");
		assertEquals(PartyLeader.Lead.NO, PartyLeader.lead("Me"));
		PartyLeader.onLine("Party Leader: Me ●", "Me");
		assertEquals(PartyLeader.Lead.YES, PartyLeader.lead("Me"), "/pl answer");
		PartyLeader.onLine("Party Leader, [VIP] Dan, summoned you to their server.", "Me");
		assertEquals(PartyLeader.Lead.NO, PartyLeader.lead("Me"));
		PartyLeader.onLine("The party was disbanded because all invites expired and the party was empty.", "Me");
		assertEquals(PartyLeader.Lead.YES, PartyLeader.lead("Me"), "solo counts as leader (requeue works alone)");
		PartyLeader.onLine("Party Finder > Eve joined the dungeon group! (Mage Level 30)", "Me");
		assertEquals(PartyLeader.Lead.YES, PartyLeader.lead("Me"), "someone joining your own group makes it yours");
		PartyLeader.onLine("You left the party.", "Me");
		PartyLeader.onLine("Party Finder > Me joined the dungeon group! (Mage Level 30)", "Me");
		assertEquals(PartyLeader.Lead.UNKNOWN, PartyLeader.lead("Me"), "joining someone else's group: leader unknown until /pl");
		PartyLeader.onLine("You left the party.", "Me");
		PartyLeader.onLine("Party > [VIP] Fay: !f7", "Me");
		assertEquals(PartyLeader.Lead.UNKNOWN, PartyLeader.lead("Me"), "party chat means you are in a party again");
		PartyLeader.forget();
	}

	@Test
	void theEndOfARunIsRecognised() {
		assertTrue(dev.skyvisuals.commands.PartyCommands.isRunEnd("                             > EXTRA STATS <"));
		assertTrue(dev.skyvisuals.commands.PartyCommands.isRunEnd("                               KUUDRA DOWN!"));
		assertTrue(dev.skyvisuals.commands.PartyCommands.isRunEnd("   DEFEAT "));
		assertFalse(dev.skyvisuals.commands.PartyCommands.isRunEnd("Party > Eve: > EXTRA STATS <"), "players typing it don't count");
		assertFalse(dev.skyvisuals.commands.PartyCommands.isRunEnd("Team Score: 317 (S+)"));
		assertFalse(dev.skyvisuals.commands.PartyCommands.isRunEnd(null));
		assertTrue(new SkyVisualsConfig().commands.autoRequeue, "on by default");
	}

	@Test
	void clickInSecondHalfRestartsTheSwing() {
		SwingStateMachine m = new SwingStateMachine();
		m.trigger(6, 1);
		for (int i = 0; i < 3; i++) m.tick(1);
		assertEquals(0.5F, m.progress(0, 1), 1e-6);
		m.trigger(6, 1); // click again half way through
		assertEquals(0.0F, m.progress(0, 1), 1e-6, "the swing starts over");
		for (int i = 0; i < 6; i++) m.tick(1);
		assertFalse(m.playing(), "nothing plays after the last swing");
	}

	@Test
	void clickEarlyInSwingIsAbsorbed() {
		SwingStateMachine m = new SwingStateMachine();
		m.trigger(6, 1);
		m.tick(1);
		m.trigger(6, 1); // early in the swing
		assertEquals(1F / 6, m.progress(0, 1), 1e-6, "not restarted");
		for (int i = 0; i < 5; i++) m.tick(1);
		assertFalse(m.playing(), "no extra swing after the clicking stopped");
	}

	@Test
	void slowSwingSpeedUsesVisualProgress() {
		SwingStateMachine m = new SwingStateMachine();
		m.trigger(6, 0.5F); // visual swing lasts 12 ticks
		for (int i = 0; i < 4; i++) m.tick(0.5F);
		m.trigger(6, 0.5F); // progress 1/3: absorbed
		assertEquals(1F / 3, m.progress(0, 0.5F), 1e-6);
		for (int i = 0; i < 3; i++) m.tick(0.5F);
		m.trigger(6, 0.5F); // progress 7/12: restarts
		assertEquals(0.0F, m.progress(0, 0.5F), 1e-6);
	}

	@Test
	void idleSwingStartsImmediately() {
		SwingStateMachine m = new SwingStateMachine();
		assertEquals(0, m.progress(0.5F, 1));
		m.trigger(6, 1);
		assertEquals(0.5F / 6, m.progress(0.5F, 1), 1e-6);
	}

	// ---- easing / popup -----------------------------------------------------------------------------------

	@Test
	void popupTimeline() {
		Easing.Popup start = Easing.namePopup(0, 0.3F, 0.5F, 0.3F, 6);
		assertEquals(0, start.alpha(), 1e-6);
		assertEquals(6, start.offsetY(), 1e-6, "starts lower and slides up");
		Easing.Popup hold = Easing.namePopup(0.5F, 0.3F, 0.5F, 0.3F, 6);
		assertEquals(1, hold.alpha(), 1e-6);
		assertEquals(0, hold.offsetY(), 1e-6);
		assertTrue(Easing.namePopup(0.95F, 0.3F, 0.5F, 0.3F, 6).alpha() < 1);
		assertTrue(Easing.namePopup(1.2F, 0.3F, 0.5F, 0.3F, 6).done());
		assertTrue(Easing.outCubic(0.5F) > 0.5F, "ease-out moves fast first");
		assertEquals(3.0F, Easing.slide(1, 3, 1, 0.15F), 1e-6);
	}

	// ---- parser -------------------------------------------------------------------------------------------

	@Test
	void partyLinesAndCommands() {
		PartyCommandParser.PartyLine l = PartyCommandParser.parseLine("Party > [MVP+] Alex: !f7", PARTY);
		assertEquals("Alex", l.sender());
		assertEquals("!f7", l.message());
		assertNotNull(PartyCommandParser.parseLine("Party > Bob: hi", PARTY));
		assertNull(PartyCommandParser.parseLine("Guild > Bob: !f7", PARTY), "only party lines");
		assertNull(PartyCommandParser.parseLine("<Bob> Party > Alex: !f7", PARTY));

		assertEquals(Type.FLOOR, PartyCommandParser.parseCommand("A", "!f7").type());
		assertEquals("m3", PartyCommandParser.parseCommand("A", "!M3").key());
		assertEquals(Type.KUUDRA, PartyCommandParser.parseCommand("A", "!k5").type());
		assertNull(PartyCommandParser.parseCommand("A", "!f8"));
		assertNull(PartyCommandParser.parseCommand("A", "!k6"));
		assertEquals(Type.WARP, PartyCommandParser.parseCommand("A", "!w").type());
		assertEquals(Type.TPS, PartyCommandParser.parseCommand("A", "!tps").type());
		assertEquals("brb food", PartyCommandParser.parseCommand("A", "!dt brb food").argument());
		assertEquals("Notch", PartyCommandParser.parseCommand("A", "!stats Notch").argument());
		assertEquals("A", PartyCommandParser.parseCommand("A", "!stats").argument(), "defaults to the sender");
		assertNull(PartyCommandParser.parseCommand("A", "!stats ../../etc"), "usernames are validated");
		assertNull(PartyCommandParser.parseCommand("A", "f7"));
		assertNull(PartyCommandParser.parseLine("Party > Bob: hi", "(no groups)"));
	}

	// ---- rate limiting ------------------------------------------------------------------------------------

	@Test
	void gateLimitsSpam() {
		RequestGate g = new RequestGate();
		Set<String> none = Set.of();
		assertEquals(RequestGate.Verdict.ALLOW, g.check("Alex", 0, false, 3000, 10000, false, none));
		assertEquals(RequestGate.Verdict.CARD_ACTIVE, g.check("Bob", 100, true, 3000, 10000, false, none), "one card at a time");
		g.cardClosed(1000);
		assertEquals(RequestGate.Verdict.COOLDOWN, g.check("Bob", 2000, false, 3000, 10000, false, none));
		assertEquals(RequestGate.Verdict.PLAYER_RATE_LIMIT, g.check("alex", 5000, false, 3000, 10000, false, none));
		assertEquals(RequestGate.Verdict.ALLOW, g.check("Bob", 5000, false, 3000, 10000, false, none));
		assertEquals(RequestGate.Verdict.ALLOW, g.check("Alex", 11000, false, 3000, 10000, false, none));
		Set<String> wl = RequestGate.parseWhitelist(" Alex , bob,,");
		assertEquals(Set.of("alex", "bob"), wl);
		assertEquals(RequestGate.Verdict.NOT_WHITELISTED, g.check("Eve", 99999, false, 0, 0, true, wl));
	}

	// ---- stats --------------------------------------------------------------------------------------------

	@Test
	void catacombsLevelMatchesWikiTable() {
		assertEquals(0, SkyblockStats.catacombsLevel(0), 1e-9);
		assertEquals(1, SkyblockStats.catacombsLevel(50), 1e-9);
		assertEquals(7, SkyblockStats.catacombsLevel(1425), 1e-9);
		assertEquals(50, SkyblockStats.catacombsLevel(569_809_640), 1e-9);
		assertEquals(50, SkyblockStats.catacombsLevel(9e9), 1e-9);
	}

	@Test
	void parsesSelectedProfile() {
		String uuid = "069a79f444e94726a5befca90e38aaf5";
		JsonObject profiles = JsonParser.parseString("""
			{"success":true,"profiles":[
			 {"cute_name":"Apple","selected":false,"members":{"%1$s":{}}},
			 {"cute_name":"Banana","selected":true,"members":{"%1$s":{
			   "player_data":{"experience":{"SKILL_COMBAT":175,"SKILL_MINING":50}},
			   "dungeons":{"dungeon_types":{"catacombs":{"experience":1425}}},
			   "inventory":{"inv_armor":{"data":"abc"}}}}}]}
			""".formatted(uuid)).getAsJsonObject();
		Map<String, double[]> tables = Map.of("COMBAT", new double[] {50, 175, 375}, "MINING", new double[] {50, 175, 375});
		SkyblockStats.Result r = SkyblockStats.parse("Notch", uuid, profiles, tables);
		assertEquals("Banana", r.profile());
		assertEquals(7, r.catacombs(), 1e-9);
		assertEquals(2, r.skills().get("COMBAT"));
		assertEquals(1, r.skills().get("MINING"));
		assertEquals(3.0 / SkyblockStats.AVERAGE_SKILLS.size(), r.skillAverage(), 1e-9);
		assertEquals("abc", r.armorData());
		assertEquals("Notch: Catacombs 7.0 | Skill avg 0.3", SkyblockStats.format("{name}: Catacombs {cata} | Skill avg {skillAvg}", r));
		assertEquals("No SkyBlock profiles", SkyblockStats.parse("x", uuid, JsonParser.parseString("{\"profiles\":null}").getAsJsonObject(), tables).note());
		assertTrue(StatsCard.skillLine(r.skills()).startsWith("Far 0 · Min 1 · Com 2"), StatsCard.skillLine(r.skills()));
		String card = StatsCard.of(r, List.of("Necron's Chestplate"), List.of()).getString();
		assertTrue(card.contains("Notch") && card.contains("Banana") && card.contains("Catacombs 7.0") && card.contains("Necron's Chestplate"), card);
		assertFalse(card.contains("Equipment"), "empty sections are left out");
		assertEquals(net.minecraft.ChatFormatting.RED, StatsCard.cataColor(50));
		assertEquals(net.minecraft.ChatFormatting.GREEN, StatsCard.cataColor(7));
	}

	@Test
	void parsesSkillResource() {
		JsonObject res = JsonParser.parseString("""
			{"skills":{"COMBAT":{"levels":[{"level":1,"totalExpRequired":50.0},{"level":2,"totalExpRequired":175.0}]}}}
			""").getAsJsonObject();
		assertArrayEquals(new double[] {50, 175}, SkyblockStats.parseSkillTables(res).get("COMBAT"));
		assertEquals("Diamond Sword", SkyblockStats.stripFormatting("§bDiamond §lSword"));
	}

	// ---- config migration and themes ----------------------------------------------------------------------

	@Test
	void version1SunsetModeMigratesToPreset(@TempDir Path dir) throws Exception {
		Files.writeString(dir.resolve("skyvisuals.json"), "{\"version\":1,\"skybox\":{\"enabled\":true,\"mode\":\"SUNSET_CLOUDS\"}}");
		SkyVisualsConfig c = new ConfigManager(dir.resolve("skyvisuals.json"), dir.resolve("sv")).load();
		assertEquals(SkyVisualsConfig.SkyboxMode.PRESET, c.skybox.mode);
		assertEquals(SkyVisualsConfig.SkyPreset.SUNSET_CLOUDS, c.skybox.preset);
		assertEquals(19, c.commands.instanceCommands.size(), "instance commands are filled in for old configs");
		assertFalse(c.commands.enabled, "the command system is off by default");
	}

	@Test
	void instanceCommandDefaults() {
		Map<String, String> m = SkyVisualsConfig.Commands.defaultInstanceCommands();
		assertEquals("/joininstance CATACOMBS_FLOOR_ONE", m.get("f1"));
		assertEquals("/joininstance MASTER_CATACOMBS_FLOOR_SIX", m.get("m6"));
		assertEquals("/joininstance KUUDRA_INFERNAL", m.get("k5"));
	}

	@Test
	void themeAppliesColorsAndPreset() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		ThemePalette.NIGHT.applyTo(c);
		assertEquals("NIGHT", c.theme.name);
		assertEquals(ThemePalette.NIGHT.accent, c.chat.accentColor);
		assertEquals(ThemePalette.NIGHT.panel, c.hud.hotbarBackgroundColor);
		assertEquals(SkyVisualsConfig.SkyPreset.NIGHT_STARFIELD, c.skybox.preset);
		assertFalse(c.skybox.enabled, "choosing a theme does not turn the custom sky on");
		c.chat.accentColor = 0xFF123456; // user override stays until the theme is chosen again
		assertEquals(0xFF123456, c.chat.accentColor);
		assertEquals(ThemePalette.SUNSET, ThemePalette.byName("nope"));
		// Sunset theme colors equal the defaults, so the default config already matches the default theme.
		SkyVisualsConfig d = new SkyVisualsConfig();
		ThemePalette.SUNSET.applyTo(d);
		assertTrue(ConfigManager.sameContent(d, new SkyVisualsConfig()));
	}
}
