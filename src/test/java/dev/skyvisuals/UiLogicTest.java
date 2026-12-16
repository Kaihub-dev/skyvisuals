package dev.skyvisuals;

import dev.skyvisuals.chat.ChatTabs;
import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.RoundedRects;
import dev.skyvisuals.settings.StylePreset;
import dev.skyvisuals.ui.ColorMath;
import dev.skyvisuals.ui.TextInput;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pure logic behind the settings UI and chat tabs. */
class UiLogicTest {
	@Test
	void hsvRoundTrip() {
		int[] colors = {0xFF1E1F24, 0xFF5B5470, 0x80FF0000, 0xFF00FF00, 0x000000FF, 0xFFFFFFFF, 0xFF000000};
		for (int c : colors) {
			float[] hsva = ColorMath.toHsva(c);
			int back = ColorMath.fromHsva(hsva[0], hsva[1], hsva[2], hsva[3]);
			for (int shift = 0; shift < 32; shift += 8) {
				int a = c >>> shift & 255, b = back >>> shift & 255;
				assertTrue(Math.abs(a - b) <= 1, String.format("%08X -> %08X", c, back));
			}
		}
	}

	@Test
	void textInputEditing() {
		TextInput t = new TextInput("abc", 5, Character::isLetterOrDigit);
		t.left();
		t.insert("X!");
		assertEquals("abXc", t.text());
		assertEquals(3, t.cursor());
		t.insert("YZW");
		assertEquals("abXYc", t.text(), "max length is enforced");
		t.home();
		t.delete();
		assertEquals("bXYc", t.text());
		t.end();
		t.backspace();
		assertEquals("bXY", t.text());
	}

	@Test
	void chatTabRules() {
		SkyVisualsConfig.Chat c = new SkyVisualsConfig().chat;
		assertTrue(ChatTabs.accepts(ChatTabs.Tab.PARTY, "Party > Alex: hi", c));
		assertFalse(ChatTabs.accepts(ChatTabs.Tab.PUBLIC, "Party > Alex: hi", c));
		assertTrue(ChatTabs.accepts(ChatTabs.Tab.MESSAGES, "From Notch: hi", c));
		assertTrue(ChatTabs.accepts(ChatTabs.Tab.GUILD, "Guild > Bob: gg", c));
		assertTrue(ChatTabs.accepts(ChatTabs.Tab.PUBLIC, "<Steve> hello", c));
		assertTrue(ChatTabs.accepts(ChatTabs.Tab.ALL, "anything", c));
		c.partyPattern = "(broken";
		assertFalse(ChatTabs.accepts(ChatTabs.Tab.PARTY, "Party > Alex: hi", c), "an invalid pattern matches nothing");
	}

	@Test
	void roundedRectCoversAreaWithoutGaps() {
		// Count opaque coverage on a 40x20 rect with radius 6: every row is filled and corners are cut.
		int w = 40, h = 20;
		int[][] alpha = new int[h][w];
		List<int[]> fills = new ArrayList<>();
		RoundedRects.fill((x0, y0, x1, y1, argb) -> {
			fills.add(new int[] {x0, y0, x1, y1});
			for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) alpha[y][x] += argb >>> 24;
		}, 0, 0, w, h, 6, 0xFF000000);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) assertTrue(alpha[y][x] <= 255, "no overdraw at " + x + "," + y);
			assertEquals(255, alpha[y][w / 2], "row " + y + " is filled in the middle");
		}
		assertEquals(0, alpha[0][0], "top-left corner is cut");
		assertEquals(0, alpha[h - 1][w - 1], "bottom-right corner is cut");
		assertEquals(255, alpha[h / 2][0], "straight edge is full");
	}

	@Test
	void stylePresetIsNotVanillaAndResettable() {
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		StylePreset.apply(cfg);
		assertFalse(ConfigManager.sameContent(cfg, new SkyVisualsConfig()));
		assertEquals(SkyVisualsConfig.HotbarStyle.ROUNDED, cfg.hud.hotbarStyle);
		assertEquals(SkyVisualsConfig.SkyboxMode.PRESET, cfg.skybox.mode);
		assertTrue(cfg.skybox.enabled);
	}
}
