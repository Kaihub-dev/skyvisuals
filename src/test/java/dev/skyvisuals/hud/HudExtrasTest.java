package dev.skyvisuals.hud;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HudExtrasTest {
	@Test
	void notificationsPickOutFriendsAuctionsAndMentions() {
		assertEquals("Friend Bob joined", Notifications.classify("Friend > Bob joined.", "Me", true));
		assertNull(Notifications.classify("Friend > Bob joined.", "Me", false));
		assertEquals("Sold Hyperion to Bob (1,000,000)", Notifications.classify("[Auction] Bob bought Hyperion for 1,000,000 coins CLICK", "Me", false));
		assertEquals("Party: Bob mentioned you", Notifications.classify("Party > [MVP+] Bob: me go left", "Me", false));
		assertEquals("Guild: Bob mentioned you", Notifications.classify("Guild > Bob [Elite]: hi Me", "Me", false));
		assertNull(Notifications.classify("Party > Me: me", "Me", false));
		assertNull(Notifications.classify("Bob: me", "Me", false));
	}

	@Test
	void petIsReadFromTheTabWidget() {
		PetHud.Pet p = PetHud.parse(List.of("Area: Hub", "Pet:", " [Lvl 87] Ender Dragon", " 12.5k/50k XP (25.0%)"));
		assertEquals(new PetHud.Pet(87, "Ender Dragon", "12.5k/50k", 0.25F), p);
		assertEquals("MAX LEVEL", PetHud.parse(List.of("Pet:", "[Lvl 100] Golden Dragon", "MAX LEVEL")).xp());
		assertNull(PetHud.parse(List.of("Pet:", "No pet")));
	}

	@Test
	void sidebarDropsFiller() {
		List<String> lines = List.of("12/07/26 m77CA", "", "Winter 14th", " 7:20pm", "", "", " ⏣ Hub", "", "Purse: 1,000", "", "www.hypixel.net");
		assertEquals(List.of(2, 3, 4, 6, 7, 8), CompactSidebar.keep(lines));
	}

	@Test
	void tabColumnsAndClasses() {
		assertEquals(1, CleanTabList.columns(20));
		assertEquals(4, CleanTabList.columns(80));
		assertEquals("Mage", CleanTabList.dungeonClass("[71] Bob (Mage XLII)"));
		assertEquals("", CleanTabList.dungeonClass("Bob"));
	}
}
