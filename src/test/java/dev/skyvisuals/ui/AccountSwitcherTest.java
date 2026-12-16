package dev.skyvisuals.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountSwitcherTest {
	@Test
	void onlyMicrosoftPagesAreOpened() {
		assertEquals("https://www.microsoft.com/link", AccountSwitcher.safeUri("https://www.microsoft.com/link").toString());
		assertEquals("https://login.live.com/oauth20_remoteconnect.srf", AccountSwitcher.safeUri("https://login.live.com/oauth20_remoteconnect.srf").toString());
		assertEquals("https://www.microsoft.com/link", AccountSwitcher.safeUri("https://evil.example/microsoft.com").toString());
		assertEquals("https://www.microsoft.com/link", AccountSwitcher.safeUri("https://notmicrosoft.com/link").toString());
		assertEquals("https://www.microsoft.com/link", AccountSwitcher.safeUri("http://www.microsoft.com/link").toString());
		assertEquals("https://www.microsoft.com/link", AccountSwitcher.safeUri("not a uri").toString());
	}
}
