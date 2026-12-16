package dev.skyvisuals.settings;

/**
 * What the game must refresh after a setting changes so the edit shows immediately. Most settings are read every
 * frame and need nothing; these are the exceptions.
 */
public enum LiveEffect {
	NONE,
	/** Chat lines are re-wrapped (font, spacing, width, timestamps, tabs). */
	CHAT_REFLOW,
	/** Custom font file changed: fonts reload (resource reload). Applied on demand, not on every keystroke. */
	FONT_RELOAD,
	/** Sky image paths or modes changed: sky textures reload. */
	SKY_RELOAD,
	/** Theme changed: settings-screen colors follow it. */
	THEME
}
