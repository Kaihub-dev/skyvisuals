package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.commands.PartyCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Live dungeon score estimate, read once a second from what Hypixel shows: the tab list (secrets found, crypts,
 * deaths, puzzles) and the sidebar (rooms cleared). Score = skill + exploration + speed + bonus, each part the way
 * Hypixel counts it; speed is taken as full (100) and the Mimic and Paul bonuses are left out, so it is an estimate.
 */
public final class DungeonScore {
	static final Pattern SECRETS = Pattern.compile("Secrets Found: ([\\d.]+)%");
	static final Pattern CRYPTS = Pattern.compile("Crypts: (\\d+)");
	static final Pattern DEATHS = Pattern.compile("(?:Team )?Deaths: \\(?(\\d+)\\)?");
	static final Pattern PUZZLES = Pattern.compile("Puzzles: \\((\\d+)\\)");
	static final Pattern PUZZLE_LINE = Pattern.compile(".+: \\[([✔✖✦])\\]");
	static final Pattern CLEARED = Pattern.compile("Cleared: (\\d+)%");
	static final Pattern ROOM_SECRETS = Pattern.compile("(\\d+)/(\\d+) Secrets");

	/** What the tab list and sidebar say; -1 where a line was not found. */
	public record Stats(double secretsPct, int crypts, int deaths, int puzzles, int puzzlesDone, int clearedPct) {}

	/** The estimate and its parts. */
	public record Score(int skill, int exploration, int speed, int bonus) {
		public int total() {
			return skill + exploration + speed + bonus;
		}

		public String grade() {
			int t = total();
			return t >= 300 ? "S+" : t >= 270 ? "S" : t >= 230 ? "A" : t >= 160 ? "B" : t >= 100 ? "C" : "D";
		}
	}

	private static Stats stats;
	private static Score score;
	private static long readAt = Long.MIN_VALUE;
	private static int called;
	/** The room's secrets from the action bar ("3/7 Secrets"), {found, total}, or null. */
	private static int[] roomSecrets;

	private DungeonScore() {}

	public static Score score() {
		return score;
	}

	public static Stats stats() {
		return stats;
	}

	public static int[] roomSecrets() {
		return roomSecrets;
	}

	/** Called every client tick. */
	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.getConnection() == null || !SkyVisualsClient.cfg().dungeons.scoreTracker) {
			score = null;
			return;
		}
		long now = mc.level.getGameTime();
		if (Math.abs(now - readAt) < 20) return;
		readAt = now;
		DungeonFloor.Floor floor = DungeonFloor.floor(mc);
		List<String> sidebar = Sidebar.lines(mc);
		boolean inDungeon = floor != null || sidebar.stream().anyMatch(l -> DungeonFloor.ascii(l).contains("The Catacombs"));
		if (!inDungeon) {
			score = null;
			stats = null;
			called = 0;
			roomSecrets = null;
			return;
		}
		List<String> tab = new ArrayList<>();
		for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
			tab.add(ChatText.plain(mc.gui.hud.getTabList().getNameForDisplay(info).getString()));
		}
		tab.addAll(sidebar.stream().map(ChatText::plain).toList());
		stats = parse(tab);
		score = estimate(stats, floor);
		callouts(score.total());
	}

	private static void callouts(int total) {
		if (!SkyVisualsClient.cfg().dungeons.scoreCallouts) return;
		if (total >= 270 && called < 270) PartyCommands.sendShortcut("/pc Sky Visuals: 270 score reached (S)");
		if (total >= 300 && called < 300) PartyCommands.sendShortcut("/pc Sky Visuals: 300 score reached (S+)");
		called = Math.max(called, total >= 300 ? 300 : total >= 270 ? 270 : 0);
	}

	/** Every action bar message: the current room's secrets. */
	public static void onActionBar(String plain) {
		Matcher m = ROOM_SECRETS.matcher(plain);
		if (m.find()) roomSecrets = new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))};
	}

	/** The numbers in tab list and sidebar lines (plain text). Pure (unit-tested). */
	public static Stats parse(List<String> lines) {
		double secrets = -1;
		int crypts = -1, deaths = -1, puzzles = -1, done = 0, cleared = -1;
		for (String raw : lines) {
			String l = raw.strip();
			Matcher m;
			if ((m = SECRETS.matcher(l)).find()) secrets = Double.parseDouble(m.group(1));
			else if ((m = CRYPTS.matcher(l)).find()) crypts = Integer.parseInt(m.group(1));
			else if ((m = PUZZLES.matcher(l)).find()) puzzles = Integer.parseInt(m.group(1));
			else if ((m = DEATHS.matcher(l)).find()) deaths = Integer.parseInt(m.group(1));
			else if ((m = CLEARED.matcher(l)).find()) cleared = Integer.parseInt(m.group(1));
			else if ((m = PUZZLE_LINE.matcher(l)).find() && m.group(1).equals("✔")) done++;
		}
		return new Stats(secrets, crypts, deaths, puzzles, done, cleared);
	}

	/** Share of secrets needed for full exploration points on a floor (null: Entrance). */
	static double secretsNeeded(DungeonFloor.Floor floor) {
		if (floor == null) return 0.3;
		if (floor.master()) return 1.0;
		return switch (floor.number()) {
			case 1 -> 0.3; case 2 -> 0.4; case 3 -> 0.5; case 4 -> 0.6; case 5 -> 0.7; case 6 -> 0.85; default -> 1.0;
		};
	}

	/** The estimate from the numbers. Pure (unit-tested). */
	public static Score estimate(Stats s, DungeonFloor.Floor floor) {
		double rooms = Math.clamp(Math.max(0, s.clearedPct()) / 100.0, 0, 1);
		int missedPuzzles = Math.max(0, s.puzzles() - s.puzzlesDone());
		int skill = Math.clamp(20 + (int) Math.floor(80 * rooms) - 10 * missedPuzzles - 2 * Math.max(0, s.deaths()), 20, 100);
		double secretShare = Math.max(0, s.secretsPct()) / 100.0 / secretsNeeded(floor);
		int exploration = Math.clamp((int) Math.floor(60 * rooms) + (int) Math.floor(40 * Math.min(1, secretShare)), 0, 100);
		int bonus = Math.clamp(Math.max(0, s.crypts()), 0, 5);
		return new Score(skill, exploration, 100, bonus);
	}
}
