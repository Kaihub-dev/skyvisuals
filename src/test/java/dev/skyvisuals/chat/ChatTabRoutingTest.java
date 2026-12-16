package dev.skyvisuals.chat;

import dev.skyvisuals.chat.ChatTabs.Tab;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatTabRoutingTest {
	@Test
	void typedLinesGoToTheTabsChat() {
		assertEquals("/pc hi", ChatTabs.route(Tab.PARTY, "hi", null));
		assertEquals("/gc gm all", ChatTabs.route(Tab.GUILD, "gm all", null));
		assertEquals("/msg Bob yes", ChatTabs.route(Tab.MESSAGES, "yes", "Bob"), "last private conversation");
		assertEquals("/r yes", ChatTabs.route(Tab.MESSAGES, "yes", null), "no conversation yet: reply");
		assertEquals("hi", ChatTabs.route(Tab.ALL, "hi", "Bob"));
		assertEquals("hi", ChatTabs.route(Tab.PUBLIC, "hi", "Bob"), "public chat is sent as typed, not with /ac");
	}

	@Test
	void commandsAreNeverChanged() {
		assertEquals("/warp hub", ChatTabs.route(Tab.PARTY, "/warp hub", null));
		assertEquals("/ac hi", ChatTabs.route(Tab.GUILD, "/ac hi", null));
	}

	@Test
	void routedLinesStayWithinTheChatLimit() {
		String routed = ChatTabs.route(Tab.PARTY, "x".repeat(256), null);
		assertEquals(256, routed.length());
		assertTrue(routed.startsWith("/pc x"));
	}

	@Test
	void conversationPartnerFromPrivateMessages() {
		assertEquals("Bob", ChatTabs.conversationPartner("From [MVP+] Bob: you there?"));
		assertEquals("Alex_2", ChatTabs.conversationPartner("To [VIP] Alex_2: yes"));
		assertEquals("Jeb", ChatTabs.conversationPartner("To Jeb: hi"));
		assertNull(ChatTabs.conversationPartner("Party > [MVP+] Steve: hi"));
		assertNull(ChatTabs.conversationPartner("Guild > Bob: From now on"));
		assertNull(ChatTabs.conversationPartner(null));
	}
}
