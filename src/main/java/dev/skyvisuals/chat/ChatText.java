package dev.skyvisuals.chat;

/**
 * Plain text for matching. Servers such as Hypixel put legacy color codes ({@code §9Party §8> ...}) inside the text
 * itself, so {@code Component.getString()} still contains them and patterns like {@code ^Party > } would never match.
 * Pure Java (unit-tested).
 */
public final class ChatText {
	private ChatText() {}

	public static String plain(String s) {
		if (s == null) return "";
		return s.replaceAll("§[0-9A-FK-ORa-fk-orxX#]", "").replace("§", "").strip();
	}
}
