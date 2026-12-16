package dev.skyvisuals.account;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MicrosoftLoginTest {
	@Test
	void mojangIdsWithAndWithoutDashes() {
		UUID id = UUID.fromString("853c80ef-3c37-49fd-aa49-938b674adae6");
		assertEquals(id, MicrosoftLogin.parseUuid("853c80ef3c3749fdaa49938b674adae6"));
		assertEquals(id, MicrosoftLogin.parseUuid("853c80ef-3c37-49fd-aa49-938b674adae6"));
	}

	@Test
	void xboxErrorsAreExplained() {
		assertTrue(MicrosoftLogin.xstsError(2148916233L).contains("no Xbox profile"));
		assertTrue(MicrosoftLogin.xstsError(2148916238L).contains("child account"));
		assertTrue(MicrosoftLogin.xstsError(42).contains("(42)"));
		assertEquals("Xbox Live refused the sign-in", MicrosoftLogin.xstsError(0));
	}
}
