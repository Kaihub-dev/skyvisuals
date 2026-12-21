package dev.skyvisuals.settings;

/** A section of settings. Sections are grouped into the settings screen's tabs ({@link Tab}). */
public enum Category {
	THEME("Theme", "Colors of every Sky Visuals screen and HUD"),
	ANIMATIONS("Animations", "Smooth motion for the hotbar, popups and menus"),
	MAIN_MENU("Main Menu", "The animated Sky Visuals title screen"),
	HUD("HUD", "Hotbar, health, hunger and your own sprites"),
	CHAT("Chat", "Look, tabs, filters and emotes for chat"),
	NOW_PLAYING("Now Playing", "The song playing in Spotify, on your HUD"),
	COMBAT("Combat", "Hit colors, particles, damage numbers and sounds"),
	ITEM_ANIMATION("Item Animation", "How your held item looks and swings"),
	SKYBOX("Sky", "Generated skies or your own images"),
	WORLD("World", "Block outline, fog and weather"),
	CAMERA("Camera", "Zoom, freelook, fullbright and screen overlays"),
	MOTION_BLUR("Motion Blur", "Smooth trails when you turn"),
	SKYBLOCK("SkyBlock", "Helpers for Hypixel SkyBlock"),
	SLAYERS("Slayers", "Boss size, health, phase cues and fight tracker"),
	SLOT_LOCKING("Slot Locking", "Lock slots against dropping, bind slots to the hotbar"),
	DUNGEONS("Dungeons", "Floor helpers: F6 terracottas, F7 dragons and more"),
	COMMANDS("Party Commands", "Party chat commands, replies and auto requeue"),
	COSMETICS("Cosmetics", "Capes, wings, hats, buddies and more, only you see"),
	PERFORMANCE("Performance", "Draw less of what you do not need"),
	DISCORD("Discord", "Rich Presence on your Discord profile"),
	ABOUT("About", "Version, updates and screenshots");

	public final String title;
	/** One line shown under the section title. */
	public final String description;

	Category(String title, String description) {
		this.title = title;
		this.description = description;
	}

	/** The tab this section is shown in. */
	public Tab tab() {
		for (Tab t : Tab.values()) for (Category c : t.sections) if (c == this) return t;
		throw new IllegalStateException(this + " is in no tab");
	}
}
