package dev.skyvisuals.skyblock;

import dev.skyvisuals.commands.PartyLeader;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only explicit messages establish readiness. Class selection alone is not a ready signal. */
public final class PartyDashboard {
	private static final Pattern TAB_READY = Pattern.compile("\\b(not ready|unready|ready)\\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern READY = Pattern.compile(
		"^(?:\\[[^]]+\\] )?(\\w{1,16}) (?:is|are) (now |not |no longer )?ready[!.]?(?: \\(\\d/\\d\\))?$",
		Pattern.CASE_INSENSITIVE);
	private final Map<String, Boolean> ready = new LinkedHashMap<>();
	private final Map<String, DungeonParty.Member> roster = new LinkedHashMap<>();
	private boolean started;

	public void clear() {
		ready.clear();
		roster.clear();
		started = false;
	}

	public void onLine(String line, String self) {
		if (line.startsWith("You left the party") || line.startsWith("You have been kicked from the party")
				|| line.contains(" has disbanded the party!") || line.startsWith("The party was disbanded")) {
			clear();
			return;
		}
		String left = PartyLeader.left(line);
		if (left != null) {
			roster.remove(key(left));
			ready.remove(key(left));
			return;
		}
		String[] join = PartyFinderStats.parseJoin(line);
		if (join != null && join[2].length() <= 3) {
			put(new DungeonParty.Member(join[0], join[1], Integer.parseInt(join[2])));
			ready.remove(key(join[0]));
		}
		Matcher m = READY.matcher(line);
		if (m.matches()) {
			String name = m.group(1).equalsIgnoreCase("you") ? self : m.group(1);
			boolean yes = m.group(2) == null || m.group(2).equalsIgnoreCase("now ");
			if (ready.size() < DungeonParty.SIZE || ready.containsKey(key(name))) ready.put(key(name), yes);
			put(new DungeonParty.Member(name, "?", 0));
		}
		if (line.startsWith("[NPC] Mort: Here, I found this map") || line.startsWith("Dungeon starts in 1 second")) started = true;
	}

	private static String key(String name) { return name.toLowerCase(Locale.ROOT); }

	private void put(DungeonParty.Member member) {
		if (roster.size() < DungeonParty.SIZE) roster.putIfAbsent(key(member.name()), member);
	}

	public void tab(List<String> lines) {
		for (String line : lines) {
			Matcher m = DungeonParty.MEMBER.matcher(DungeonFloor.ascii(line));
			if (!m.find()) continue;
			Matcher state = TAB_READY.matcher(DungeonFloor.ascii(line).substring(m.end()));
			if (state.find()) ready.put(key(m.group(1)), state.group().equalsIgnoreCase("ready"));
		}
	}

	public void update(List<DungeonParty.Member> members) {
		if (members.isEmpty()) return;
		roster.clear();
		for (var member : members) put(member);
	}

	public List<DungeonParty.Member> members() { return List.copyOf(roster.values()); }

	public String status(DungeonParty.Member member) {
		if (member.cls().equals("DEAD")) return "Dead";
		if (started) return "In run";
		Boolean value = ready.get(key(member.name()));
		return value == null ? "?" : value ? "Ready" : "Waiting";
	}
}
