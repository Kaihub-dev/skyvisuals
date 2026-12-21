package dev.skyvisuals.skyblock;

import dev.skyvisuals.chat.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Your dungeon party from the tab list, where each member shows as "[SkyBlock level] Name (Class level)", for example
 * "[312] Steve (Mage XLV)" or "(DEAD)". Catacombs levels are not in the tab list; they come from Party Finder stats
 * lookups made this session. The tab list is read at most once a second.
 */
public final class DungeonParty {
	public static final int SIZE = 5;
	static final Pattern MEMBER = Pattern.compile(
		"\\[\\d+\\]\\s+(?:\\[[A-Z+]+\\]\\s+)?([A-Za-z0-9_]{1,16})\\b[^(]*\\((Archer|Berserk|Healer|Mage|Tank|DEAD)(?:\\s+([IVXLCDM]+|\\d+))?\\)");
	private static final Map<String, Double> CATACOMBS = new HashMap<>();
	private static List<Member> members = List.of();
	private static long readAt = Long.MIN_VALUE;
	private static int worldId;

	/** {@code level} is the class level, 0 when not shown; {@code cls} is "DEAD" for a dead member. */
	public record Member(String name, String cls, int level) {}

	private DungeonParty() {}

	public static List<Member> members(Minecraft mc) {
		if (mc.level == null || mc.getConnection() == null) return List.of();
		long now = mc.level.getGameTime();
		if (worldId != System.identityHashCode(mc.level) || Math.abs(now - readAt) >= 20) {
			worldId = System.identityHashCode(mc.level);
			readAt = now;
			List<String> lines = new ArrayList<>();
			for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
				lines.add(ChatText.plain(mc.gui.hud.getTabList().getNameForDisplay(info).getString()));
			}
			members = parse(lines);
			if (dev.skyvisuals.SkyVisualsClient.cfg().dungeons.partyDashboard) SkySession.PARTY.tab(lines);
		}
		return members;
	}

	/** Party members in tab list order, at most {@link #SIZE}, each name once. Pure (unit-tested). */
	public static List<Member> parse(List<String> tabLines) {
		List<Member> out = new ArrayList<>();
		for (String line : tabLines) {
			Matcher m = MEMBER.matcher(DungeonFloor.ascii(line));
			if (!m.find()) continue;
			String name = m.group(1);
			if (out.stream().anyMatch(o -> o.name().equalsIgnoreCase(name))) continue;
			out.add(new Member(name, m.group(2), level(m.group(3))));
			if (out.size() == SIZE) break;
		}
		return out;
	}

	/** A class level written in Roman numerals (as Hypixel does) or digits; 0 when missing. Pure (unit-tested). */
	public static int level(String s) {
		if (s == null || s.isEmpty()) return 0;
		if (Character.isDigit(s.charAt(0))) return s.length() > 3 ? 0 : Integer.parseInt(s);
		int total = 0, prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int v = switch (s.charAt(i)) {
				case 'I' -> 1; case 'V' -> 5; case 'X' -> 10; case 'L' -> 50; case 'C' -> 100; case 'D' -> 500; case 'M' -> 1000;
				default -> 0;
			};
			total += v < prev ? -v : v;
			prev = Math.max(prev, v);
		}
		return total;
	}

	/** Remembers a Catacombs level found by a stats lookup. */
	public static void rememberCatacombs(String name, double level) {
		CATACOMBS.put(name.toLowerCase(Locale.ROOT), level);
	}

	/** The Catacombs level a lookup found this session, or -1. */
	public static double catacombs(String name) {
		return CATACOMBS.getOrDefault(name.toLowerCase(Locale.ROOT), -1.0);
	}
}
