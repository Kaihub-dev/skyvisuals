package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;

import java.util.Locale;

/**
 * Chat search: Ctrl+F with chat open turns the input into a search box; only lines containing the text (any case)
 * are shown until Ctrl+F again or the chat closes. Nothing is sent while searching; your draft comes back after.
 */
public final class ChatSearch {
	private static boolean active;
	private static String query = "";
	private static String draft = "";

	private ChatSearch() {}

	public static boolean active() {
		return active;
	}

	public static String query() {
		return query;
	}

	public static void toggle(EditBox input) {
		if (!active) {
			draft = input.getValue();
			input.setValue("");
			active = true;
			query = "";
		} else {
			stop();
			input.setValue(draft);
		}
		refresh();
	}

	/** The chat screen closed (or search was turned off): show every line again. */
	public static void stop() {
		if (!active) return;
		active = false;
		query = "";
		refresh();
	}

	/** Called every frame while chat is open with the input's text. */
	public static void update(String value) {
		if (!active || value.equals(query)) return;
		query = value;
		refresh();
	}

	/** Whether a line (plain text) is shown by the search. Pure apart from the search state (unit-tested). */
	public static boolean accepts(String text) {
		return !active || query.isBlank() || matches(text, query);
	}

	static boolean matches(String text, String q) {
		return text.toLowerCase(Locale.ROOT).contains(q.strip().toLowerCase(Locale.ROOT));
	}

	private static void refresh() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui != null) mc.gui.hud.getChat().rescaleChat();
	}

	public static boolean enabled() {
		return SkyVisualsClient.cfg().chat.chatSearch;
	}
}
