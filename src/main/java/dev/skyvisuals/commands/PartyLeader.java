package dev.skyvisuals.commands;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Who leads your Hypixel party, read from the server's party messages, so leader-only commands (warp, joining an
 * instance, requeue) are only sent by the leader's client. Pure Java (unit-tested).
 */
public final class PartyLeader {
	public enum Lead { YES, NO, UNKNOWN }

	private static final String RANK = "(?:\\[[^\\]]+\\] )?";
	private static final String NAME = "([A-Za-z0-9_]{1,16})";
	/** Server lines naming the leader in group 1. */
	private static final List<Pattern> LEADER = Stream.of(
		"^Party Leader: " + RANK + NAME + "\\b",
		"^You have joined " + RANK + NAME + "'s party!",
		"^Party Leader, " + RANK + NAME + ", summoned you",
		"^The party was transferred to " + RANK + NAME + " (?:by|because) ",
		"^" + RANK + "[A-Za-z0-9_]{1,16} has promoted " + RANK + NAME + " to Party Leader")
		.map(Pattern::compile).toList();
	private static final Pattern NO_PARTY = Pattern.compile("^(?:You left the party\\.|You have been kicked from the party"
		+ "|You are not (?:currently )?in a party|The party was disbanded|" + RANK + "[A-Za-z0-9_]{1,16} has disbanded the party)");
	/** Someone joined: when you had no party, it is yours (they accepted your invite or joined your Party Finder group). */
	private static final Pattern JOINED = Pattern.compile("^(?:" + RANK + NAME + " joined the party\\."
		+ "|Party Finder > " + NAME + " joined the dungeon group!)");
	/** Someone else left or was removed (kicked, kicked as offline, or dropped after disconnecting). */
	private static final Pattern LEFT = Pattern.compile("^(?:" + RANK + NAME + " has left the party\\."
		+ "|" + RANK + NAME + " has been removed from the party\\."
		+ "|Kicked " + RANK + NAME + " because they were offline\\."
		+ "|" + RANK + NAME + " was removed from your party because they disconnected\\.)");

	/** null: not known; "": in no party; otherwise the leader's name. */
	private static String leader;

	private PartyLeader() {}

	/** Every received line, colour codes removed; {@code me} is your username. */
	public static void onLine(String plain, String me) {
		if (plain == null) return;
		String s = plain.strip();
		for (Pattern p : LEADER) {
			Matcher m = p.matcher(s);
			if (m.find()) {
				leader = m.group(1);
				return;
			}
		}
		if (NO_PARTY.matcher(s).find()) {
			leader = "";
			return;
		}
		String who = joined(s);
		if (who != null) {
			if (who.equalsIgnoreCase(me)) leader = null;
			else if ("".equals(leader)) leader = me;
			return;
		}
		if ("".equals(leader) && s.startsWith("Party > ")) leader = null;
	}

	/** The player who joined the party in this line, else null. Pure (unit-tested). */
	public static String joined(String plain) {
		return firstName(JOINED, plain);
	}

	/** The player who left the party or was removed from it in this line, else null. Pure (unit-tested). */
	public static String left(String plain) {
		return firstName(LEFT, plain);
	}

	private static String firstName(Pattern p, String plain) {
		if (plain == null) return null;
		Matcher m = p.matcher(plain.strip());
		if (!m.find()) return null;
		for (int i = 1; i <= m.groupCount(); i++) if (m.group(i) != null) return m.group(i);
		return null;
	}

	/** Whether you may run leader-only commands: you lead the party, or you are in none (solo). */
	public static Lead lead(String me) {
		if (leader == null) return Lead.UNKNOWN;
		return leader.isEmpty() || leader.equalsIgnoreCase(me) ? Lead.YES : Lead.NO;
	}

	/** For tests: back to not knowing. */
	public static void forget() {
		leader = null;
	}
}
