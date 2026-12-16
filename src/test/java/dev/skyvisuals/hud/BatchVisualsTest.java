package dev.skyvisuals.hud;

import dev.skyvisuals.blur.ColorGradeRenderer;
import dev.skyvisuals.config.SkyVisualsConfig.ColorGrade;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BatchVisualsTest {
	@Test
	void graphScaleRoundsUp() {
		assertEquals(60, PerfGraph.scaleTop(0, 60));
		assertEquals(180, PerfGraph.scaleTop(144, 60));
		assertEquals(120, PerfGraph.scaleTop(120, 60));
	}

	@Test
	void coverColourPicksTheColourfulPart() {
		int[] px = new int[100];
		java.util.Arrays.fill(px, 0xFF202020);
		for (int i = 0; i < 10; i++) px[i] = 0xFFE01010;
		int c = CoverArt.mainColor(px);
		assertTrue((c >> 16 & 255) > 2 * (c >> 8 & 255), Integer.toHexString(c));
		assertEquals(0, CoverArt.mainColor(new int[] {0x00FFFFFF}));
	}

	@Test
	void everyFilterHasItsParameters() {
		for (ColorGrade g : ColorGrade.values()) assertEquals(11, ColorGradeRenderer.params(g).length);
		assertEquals(0, ColorGradeRenderer.params(ColorGrade.NOIR)[3]);
	}
}
