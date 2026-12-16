package dev.skyvisuals.ui;

/** Test access to the main menu's pure timing helpers. */
public final class MainMenuScreenTestAccess {
	private MainMenuScreenTestAccess() {}

	public static float[] armorSizes(int character, float age) {
		return MainMenuScreen.armor(character, age).size();
	}

	public static float armorStart(int piece) {
		return MainMenuScreen.armorStart(piece);
	}

	public static float revealStart() {
		return MainMenuScreen.REVEAL_START;
	}

	public static float revealAge(int i, float t) {
		return MainMenuScreen.revealAge(i, t);
	}
}
