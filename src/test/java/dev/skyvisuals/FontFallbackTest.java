package dev.skyvisuals;

import dev.skyvisuals.config.FontPresets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FontFallbackTest {
	@TempDir
	Path dir;

	@Test
	void presetsMapToBundledFonts() {
		assertTrue(FontPresets.resolve("default", dir, "").isVanilla());
		assertEquals("sans", FontPresets.resolve("sans", dir, "").fontId());
		assertEquals("mono", FontPresets.resolve("MONOSPACE", dir, "").fontId());
		assertEquals("serif", FontPresets.resolve("serif", dir, "").fontId());
		assertTrue(FontPresets.resolve("unknown", dir, "").isVanilla());
	}

	@Test
	void missingCustomFontFallsBackWithWarning() {
		FontPresets.Resolution r = FontPresets.resolve("custom", dir, "fonts/nope.ttf");
		assertTrue(r.isVanilla());
		assertNotNull(r.warning());
		assertTrue(r.warning().contains("not found"));
	}

	@Test
	void emptyPathFallsBack() {
		assertEquals(FontPresets.CustomFontStatus.EMPTY_PATH, FontPresets.checkCustomFont(dir, " "));
		assertTrue(FontPresets.resolve("custom", dir, "").isVanilla());
	}

	@Test
	void openTypeCffIsRejected() throws Exception {
		Files.write(dir.resolve("cff.otf"), new byte[] {'O', 'T', 'T', 'O', 0, 0});
		assertEquals(FontPresets.CustomFontStatus.NOT_TRUETYPE, FontPresets.checkCustomFont(dir, "cff.otf"));
		assertTrue(FontPresets.resolve("custom", dir, "cff.otf").isVanilla());
	}

	@Test
	void garbageIsRejected() throws Exception {
		Files.writeString(dir.resolve("x.ttf"), "hello");
		assertEquals(FontPresets.CustomFontStatus.NOT_TRUETYPE, FontPresets.checkCustomFont(dir, "x.ttf"));
	}

	@Test
	void validTrueTypeHeaderIsAccepted() throws Exception {
		Files.createDirectories(dir.resolve("fonts"));
		Files.write(dir.resolve("fonts/ok.ttf"), new byte[] {0, 1, 0, 0, 0, 12});
		FontPresets.Resolution r = FontPresets.resolve("custom", dir, "fonts/ok.ttf");
		assertEquals("custom", r.fontId());
		assertNull(r.warning());
	}
}
