package dev.skyvisuals.chat;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EmotesTest {
	private static final Map<String, String> ALL = Emotes.table(true, "");

	@Test
	void wholeWordShortcutsAreReplaced() {
		assertEquals("( ﾟ◡ﾟ)/", Emotes.convert("o/", ALL));
		assertEquals("hi ( ﾟ◡ﾟ)/ ¯\\_(ツ)_/¯", Emotes.convert("hi o/ :shrug:", ALL));
		assertEquals("gg ❤", Emotes.convert("gg <3", ALL));
		assertEquals("(╯°□°）╯︵ ┻━┻", Emotes.convert(":tableflip:", ALL));
	}

	@Test
	void shortcutsInsideWordsAndLinksStay() {
		assertEquals("https://imgur.com/photo/abc", Emotes.convert("https://imgur.com/photo/abc", ALL));
		assertEquals("disco/ and <33", Emotes.convert("disco/ and <33", ALL));
		assertEquals("no emotes here", Emotes.convert("no emotes here", ALL));
	}

	@Test
	void spacingIsKept() {
		assertEquals("a  ✔  b", Emotes.convert("a  :yes:  b", ALL));
	}

	@Test
	void customEmotes() {
		Map<String, String> t = Emotes.table(true, ":gg:=GG WP!; o/=hey ;broken; =x; :sp ace:=y");
		assertEquals("GG WP! hey", Emotes.convert(":gg: o/", t), "custom ones override built-ins");
		assertFalse(t.containsKey("broken"));
		assertFalse(t.containsKey(":sp ace:"));
		assertEquals(Map.of(":a:", "b"), Emotes.table(false, ":a:=b"));
	}

	@Test
	void tooLongStaysOriginal() {
		String msg = ":tableflip: ".repeat(20).trim();
		assertTrue(msg.length() <= Emotes.MAX_LENGTH);
		assertEquals(msg, Emotes.convert(msg, ALL), "would exceed the chat limit");
	}

	@Test
	void onlyChatCommandsAreConverted() {
		assertEquals("pc ( ﾟ◡ﾟ)/", Emotes.convertCommand("pc o/", ALL));
		assertEquals("msg Steve ❤", Emotes.convertCommand("msg Steve <3", ALL));
		assertEquals("msg <3 hi", Emotes.convertCommand("msg <3 hi", ALL), "the player name is never changed");
		assertEquals("warp o/", Emotes.convertCommand("warp o/", ALL));
		assertEquals("pc", Emotes.convertCommand("pc", ALL));
	}
}
