package dev.skyvisuals;

import dev.skyvisuals.chat.ChatTabs;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.commands.PartyCommandParser;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.FontQuality;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Hypixel sends party chat with legacy color codes inside the text; matching must ignore them. */
class HypixelFormattingTest {
	private static final String LINE = "§9Party §8> §a[VIP] 1Vanjkee§f: !tps";

	@Test
	void stripsLegacyCodes() {
		assertEquals("Party > [VIP] 1Vanjkee: !tps", ChatText.plain(LINE));
		assertEquals("Party > [MVP+] soul_fire_: hi", ChatText.plain("§9Party §8> §b[MVP§c+§b] soul_fire_§f: hi"));
		assertEquals("plain", ChatText.plain("  plain  "));
		assertEquals("", ChatText.plain(null));
	}

	@Test
	void codedPartyLineReachesTheParser() {
		String pattern = new SkyVisualsConfig.Commands().partyMessagePattern;
		assertNull(PartyCommandParser.parseLine(LINE, pattern), "raw text with codes does not match (the old bug)");
		PartyCommandParser.PartyLine l = PartyCommandParser.parseLine(ChatText.plain(LINE), pattern);
		assertEquals("1Vanjkee", l.sender());
		assertEquals(PartyCommandParser.Type.TPS, PartyCommandParser.parseCommand(l.sender(), l.message()).type());
		PartyCommandParser.PartyLine stats = PartyCommandParser.parseLine(ChatText.plain("§9Party §8> §a[VIP] 1Vanjkee§f: !stats 1Vanjkee"), pattern);
		assertEquals("1Vanjkee", PartyCommandParser.parseCommand(stats.sender(), stats.message()).argument());
	}

	@Test
	void codedPartyLineLandsInPartyTab() {
		SkyVisualsConfig.Chat c = new SkyVisualsConfig().chat;
		assertTrue(ChatTabs.accepts(ChatTabs.Tab.PARTY, ChatText.plain(LINE), c));
		assertFalse(ChatTabs.accepts(ChatTabs.Tab.PUBLIC, ChatText.plain(LINE), c));
	}

	@Test
	void shiftSnapsToWholePixels() {
		assertEquals(1.0F, FontQuality.snap(0.5F, 2) * 2, 1e-6);
		assertEquals(2.0F, FontQuality.snap(0.5F, 3) * 3, 1e-6);
		assertEquals(0.0F, FontQuality.snap(0.1F, 4), 1e-6);
	}
}
