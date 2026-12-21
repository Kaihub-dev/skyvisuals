package dev.skyvisuals.settings;

import java.util.List;

/** The settings screen's tabs, each a few related sections shown one under the other. */
public enum Tab {
	INTERFACE("Interface", 0xFFB388FF, Category.THEME, Category.ANIMATIONS, Category.MAIN_MENU),
	HUD_CHAT("HUD & Chat", 0xFFFFC94D, Category.HUD, Category.CHAT, Category.NOW_PLAYING),
	COMBAT("Combat", 0xFFFF6B6B, Category.COMBAT, Category.ITEM_ANIMATION),
	WORLD("World & Sky", 0xFF7FA7FF, Category.SKYBOX, Category.WORLD, Category.CAMERA, Category.MOTION_BLUR),
	SKYBLOCK("SkyBlock", 0xFFFFA94D, Category.SKYBLOCK, Category.SLAYERS, Category.SLOT_LOCKING, Category.DUNGEONS, Category.COMMANDS),
	COSMETICS("Cosmetics", 0xFFF48FB1, Category.COSMETICS),
	SYSTEM("System", 0xFF66BB6A, Category.PERFORMANCE, Category.DISCORD, Category.ABOUT);

	public final String title;
	public final int color;
	public final List<Category> sections;

	Tab(String title, int color, Category... sections) {
		this.title = title;
		this.color = color;
		this.sections = List.of(sections);
	}
}
