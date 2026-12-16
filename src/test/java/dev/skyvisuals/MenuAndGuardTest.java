package dev.skyvisuals;

import dev.skyvisuals.ui.MainMenuScreenTestAccess;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MenuAndGuardTest {
	@Test
	void guardSkipsErrorsInsteadOfThrowing() {
		assertDoesNotThrow(() -> Guard.run("test feature", () -> {
			throw new IllegalStateException("boom");
		}));
		assertEquals("fallback", Guard.call("test feature", () -> {
			throw new NumberFormatException("1,200");
		}, "fallback"));
		assertEquals(5, Guard.call("test feature", () -> 5, 0));
	}

	@Test
	void armorPopsOnPieceByPiece() {
		float[] before = MainMenuScreenTestAccess.armorSizes(0, 0.1F);
		for (float s : before) assertEquals(0, s, 1e-6, "no armor right after the reveal");
		float[] helmetOnly = MainMenuScreenTestAccess.armorSizes(0, MainMenuScreenTestAccess.armorStart(0) + 0.5F);
		assertTrue(helmetOnly[0] > 0.9F && helmetOnly[3] < 1e-4, "the helmet comes first, the boots last");
		float[] all = MainMenuScreenTestAccess.armorSizes(0, 5);
		for (float s : all) assertEquals(1, s, 1e-4, "every piece settles at full size");
		boolean overshoots = false;
		for (float age = 0; age < 3; age += 0.01F) if (MainMenuScreenTestAccess.armorSizes(0, age)[1] > 1.02F) overshoots = true;
		assertTrue(overshoots, "pieces pop slightly past full size");
	}

	@Test
	void charactersRevealOneByOne() {
		float t = MainMenuScreenTestAccess.revealStart() + 0.1F;
		assertTrue(MainMenuScreenTestAccess.revealAge(0, t) >= 0 && MainMenuScreenTestAccess.revealAge(1, t) < 0);
	}
}
