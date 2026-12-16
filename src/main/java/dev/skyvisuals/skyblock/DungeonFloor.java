package dev.skyvisuals.skyblock;

import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which dungeon floor you are on, from the sidebar ("The Catacombs (F6)", "(M7)" ...), and whether you are down in
 * the Floor 7 Wither King room (under the earlier boss phases). The sidebar is read at most once a second.
 */
public final class DungeonFloor {
	/** The Wither King room is the bottom of the Floor 7 boss area; the earlier phases are far above it. */
	public static final double WITHER_KING_ROOM_TOP = 50;
	static final Pattern FLOOR = Pattern.compile("The Catacombs \\(([FM])([1-7])\\)");
	private static Floor floor;
	private static boolean catacombs;
	private static long checkedAt = Long.MIN_VALUE;

	/** A floor: its number 1..7 and whether it is Master Mode. */
	public record Floor(int number, boolean master) {}

	private DungeonFloor() {}

	/** The floor you are on, or null outside a numbered dungeon floor. */
	public static Floor floor(Minecraft mc) {
		if (mc.level == null) return null;
		long now = mc.level.getGameTime();
		if (Math.abs(now - checkedAt) >= 20) {
			checkedAt = now;
			List<String> lines = Sidebar.lines(mc);
			floor = parse(lines);
			catacombs = floor != null || lines.stream().anyMatch(l -> ascii(l).contains("The Catacombs"));
		}
		return floor;
	}

	/** In any Catacombs run (Entrance too). Read with the floor, at most once a second. */
	public static boolean inDungeon(Minecraft mc) {
		floor(mc);
		return mc.level != null && catacombs;
	}

	public static boolean floorSeven(Minecraft mc) {
		Floor f = floor(mc);
		return f != null && f.number() == 7;
	}

	public static boolean inWitherKingRoom(Minecraft mc) {
		return mc.player != null && mc.player.getY() <= WITHER_KING_ROOM_TOP && floorSeven(mc);
	}

	/**
	 * The floor named in the sidebar. Hypixel scatters invisible filler characters through sidebar lines, so only
	 * plain ASCII is compared. Pure (unit-tested).
	 */
	public static Floor parse(List<String> sidebar) {
		for (String line : sidebar) {
			Matcher m = FLOOR.matcher(ascii(line));
			if (m.find()) return new Floor(Integer.parseInt(m.group(2)), m.group(1).equals("M"));
		}
		return null;
	}

	public static boolean onFloorSeven(List<String> sidebar) {
		Floor f = parse(sidebar);
		return f != null && f.number() == 7;
	}

	/** {@code s} with everything but printable ASCII removed. */
	public static String ascii(String s) {
		return s.replaceAll("[^\\x20-\\x7E]", "");
	}
}
