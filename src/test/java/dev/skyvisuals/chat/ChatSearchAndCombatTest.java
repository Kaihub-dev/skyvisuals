package dev.skyvisuals.chat;

import dev.skyvisuals.combat.CustomSounds;
import dev.skyvisuals.combat.NameTags;
import dev.skyvisuals.commands.PartyCommands;
import dev.skyvisuals.config.SkyVisualsConfig.DamageStyle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatSearchAndCombatTest {
	@Test
	void searchMatchesAnyCase() {
		assertTrue(ChatSearch.matches("Party > Bob: RNG drop!", "rng"));
		assertFalse(ChatSearch.matches("Party > Bob: hello", "rng"));
		assertTrue(ChatSearch.accepts("anything")); // not searching
	}

	@Test
	void downtimeMessage() {
		assertEquals("/pc Down time needed by Bob : Arrows", PartyCommands.downtimeMessage("Bob", "Arrows"));
		assertEquals("/pc Down time needed by Bob", PartyCommands.downtimeMessage("Bob", " "));
	}

	@Test
	void killMessagesFillInTheMob() {
		assertEquals("Zombie forgot to block", CustomSounds.killMessage("{mob} was here; {mob} forgot to block", "Zombie", 1));
		assertEquals("", CustomSounds.killMessage(" ; ", "Zombie", 0));
	}

	@Test
	void skyBlockDamageIsRestyled() {
		assertNull(NameTags.damage("12,345", DamageStyle.CLASSIC));
		assertNull(NameTags.damage("Zombie 100/100❤", DamageStyle.SIZE_COLORS));
		assertEquals("12.3k", NameTags.damage("12,345", DamageStyle.SIZE_COLORS).getString());
		assertEquals("1.5M!", NameTags.damage("✧1,500,000✧", DamageStyle.SIZE_COLORS).getString());
		assertEquals("✧ 1.5M ✧", NameTags.damage("✧1,500,000✧", DamageStyle.CRIT_STARS).getString());
		assertEquals(0xFF55FF, NameTags.sizeColor(2_000_000));
	}
}
