package dev.skyvisuals;

import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.HexColorAdapter;
import dev.skyvisuals.config.SkyVisualsConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {
	@TempDir
	Path dir;

	private ConfigManager manager() {
		return new ConfigManager(dir.resolve("skyvisuals.json"), dir.resolve("skyvisuals"));
	}

	@Test
	void missingFileWritesDefaults() {
		ConfigManager m = manager();
		SkyVisualsConfig c = m.load();
		assertTrue(Files.exists(m.file()));
		assertTrue(Files.isDirectory(m.assetDir()));
		assertTrue(c.itemAnimation.isVanilla());
		assertFalse(c.skybox.enabled);
		assertFalse(c.motionBlur.enabled);
		assertEquals(SkyVisualsConfig.HotbarStyle.VANILLA, c.hud.hotbarStyle);
	}

	@Test
	void saveThenLoadRoundTrips() {
		ConfigManager m = manager();
		m.load();
		m.get().itemAnimation.itemScale = 1.5F;
		m.get().chat.backgroundColor = 0x801E1F24;
		m.get().skybox.mode = SkyVisualsConfig.SkyboxMode.SCROLL;
		SkyVisualsConfig.SkyboxSettings end = new SkyVisualsConfig.SkyboxSettings();
		end.mode = SkyVisualsConfig.SkyboxMode.FRAME_SEQUENCE;
		m.get().skybox.dimensionOverrides.put("minecraft:the_end", end);
		m.save();

		SkyVisualsConfig c = manager().load();
		assertEquals(1.5F, c.itemAnimation.itemScale);
		assertEquals(0x801E1F24, c.chat.backgroundColor);
		assertEquals(SkyVisualsConfig.SkyboxMode.SCROLL, c.skybox.mode);
		assertEquals(SkyVisualsConfig.SkyboxMode.FRAME_SEQUENCE, c.skybox.dimensionOverrides.get("minecraft:the_end").mode);
	}

	@Test
	void colorsAreWrittenAsHex() throws Exception {
		ConfigManager m = manager();
		m.load();
		String json = Files.readString(m.file());
		assertTrue(json.contains("\"#FF1E1F24\""), json);
	}

	@Test
	void outOfRangeValuesAreClamped() throws Exception {
		ConfigManager m = manager();
		Files.writeString(m.file(), """
			{ "itemAnimation": { "itemScale": 99, "swingSpeedMultiplier": -4 },
			  "motionBlur": { "samples": 100, "strength": 7 },
			  "chat": { "fontFamily": "comic sans", "backgroundOpacity": 3 } }
			""");
		SkyVisualsConfig c = m.load();
		assertEquals(3.0F, c.itemAnimation.itemScale);
		assertEquals(0.1F, c.itemAnimation.swingSpeedMultiplier);
		assertEquals(16, c.motionBlur.samples);
		assertEquals(1.0F, c.motionBlur.strength);
		assertEquals("default", c.chat.fontFamily);
		assertEquals(1.0F, c.chat.backgroundOpacity);
		assertTrue(c.itemAnimation.bobbing, "fields absent from the file keep their defaults");
	}

	@Test
	void brokenFileIsBackedUpAndReplaced() throws Exception {
		ConfigManager m = manager();
		Files.writeString(m.file(), "{ this is not json");
		SkyVisualsConfig c = m.load();
		assertNotNull(c);
		assertTrue(Files.exists(dir.resolve("skyvisuals.json.bak")));
		assertEquals(1.0F, c.itemAnimation.itemScale);
	}

	@Test
	void hexParsing() {
		assertEquals(0xFF112233, HexColorAdapter.parse("#112233"));
		assertEquals(0x80112233, HexColorAdapter.parse("80112233"));
		assertNull(HexColorAdapter.parse("#12345"));
		assertNull(HexColorAdapter.parse("zzzzzz"));
	}

	@Test
	void copyIsDeepAndComparable() {
		SkyVisualsConfig a = new SkyVisualsConfig();
		SkyVisualsConfig b = ConfigManager.copy(a);
		assertTrue(ConfigManager.sameContent(a, b));
		b.hud.hotbarOpacity = 0.123F;
		assertNotEquals(0.123F, a.hud.hotbarOpacity);
		assertFalse(ConfigManager.sameContent(a, b));
	}
}
