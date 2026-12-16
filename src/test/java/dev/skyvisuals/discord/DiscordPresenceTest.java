package dev.skyvisuals.discord;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DiscordPresenceTest {
	private static DiscordPresence.Activity at(String ip, String... sidebar) {
		return DiscordPresence.describe(true, false, ip, List.of(sidebar), "1.0");
	}

	@Test
	void showsWhereYouAreOnHypixelOnly() {
		assertEquals(new DiscordPresence.Activity("In the menus", "Sky Visuals 1.0"), DiscordPresence.describe(false, false, null, List.of(), "1.0"));
		assertEquals("Singleplayer", DiscordPresence.describe(true, true, null, List.of(), "1.0").details());
		assertEquals(new DiscordPresence.Activity("Dungeons: Master Mode 7", "Hypixel SkyBlock"), at("mc.hypixel.net", " ⏣ The Catacombs (M7)"));
		assertEquals(new DiscordPresence.Activity("SkyBlock: Hub", "Hypixel SkyBlock"), at("Hypixel.net", "Purse: 5", " ⏣ Hub🎂"));
		assertEquals("SkyBlock: Wizard Tower", at("hypixel.net", " ф Wizard Tower").details());
		assertEquals("Hypixel", at("hypixel.net", "Lobby: 1").details());
		assertEquals("Multiplayer", at("play.example.org", " ⏣ Hub").details(), "other servers are never named");
	}

	@Test
	void theActivityMessageIsWhatDiscordExpects() {
		var msg = DiscordPresence.setActivity(new DiscordPresence.Activity("a", "b"));
		assertEquals("SET_ACTIVITY", msg.get("cmd").getAsString());
		assertEquals("a", msg.getAsJsonObject("args").getAsJsonObject("activity").get("details").getAsString());
		assertTrue(msg.getAsJsonObject("args").has("pid"));
	}
}
