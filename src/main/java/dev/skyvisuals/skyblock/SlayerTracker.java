package dev.skyvisuals.skyblock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Slayer timing and drops from chat and the sidebar. Pure Java (unit-tested). Times are milliseconds from the
 * caller's clock. Messages matched (plain text, SkyBlock 2026-11): "SLAYER QUEST STARTED!",
 * "NICE! SLAYER BOSS SLAIN!", "SLAYER QUEST FAILED!", "RNG Meter - 1,234 Stored XP", "... DROP! (Item)".
 */
public final class SlayerTracker {
	public enum State { IDLE, GRINDING, BOSS }

	private static final Pattern RNG = Pattern.compile("RNG Meter - ([\\d,]+) Stored XP");
	private static final Pattern DROP = Pattern.compile("^(RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS|RNGESUS INCARNATE)?\\s*DROP!\\s+\\(?([^()]+?)\\)?(?:\\s*\\(\\+.*Magic Find\\))?$");

	public State state = State.IDLE;
	public long questStart = -1;
	public long bossSpawn = -1;
	public long sessionStart = -1;
	public int kills;
	public int fails;
	public long lastBossMs = -1;
	public long lastQuestMs = -1;
	public final List<Long> bossTimes = new ArrayList<>();
	public long rngXp = -1;
	public final Map<String, Integer> drops = new LinkedHashMap<>();
	public String lastDrop;

	/** @return true when the line was a slayer line. */
	public boolean onChat(String plain, long now) {
		String t = plain.strip();
		if (t.equals("SLAYER QUEST STARTED!")) {
			state = State.GRINDING;
			questStart = now;
			bossSpawn = -1;
			if (sessionStart < 0) sessionStart = now;
			return true;
		}
		if (t.equals("NICE! SLAYER BOSS SLAIN!")) {
			kills++;
			if (bossSpawn >= 0) {
				lastBossMs = now - bossSpawn;
				bossTimes.add(lastBossMs);
				if (bossTimes.size() > 50) bossTimes.removeFirst();
			}
			if (questStart >= 0) lastQuestMs = now - questStart;
			state = State.IDLE;
			return true;
		}
		if (t.equals("SLAYER QUEST FAILED!")) {
			fails++;
			state = State.IDLE;
			return true;
		}
		Matcher rng = RNG.matcher(t);
		if (rng.find()) {
			rngXp = Long.parseLong(rng.group(1).replace(",", ""));
			return true;
		}
		Matcher drop = DROP.matcher(t);
		// Drops count once a slayer quest was started this session (other rare drops are ignored before that).
		if (drop.matches() && sessionStart >= 0) {
			String item = drop.group(2).strip();
			drops.merge(item, 1, Integer::sum);
			lastDrop = item;
			return true;
		}
		return false;
	}

	/** Called with the sidebar lines; "Slay the boss!" marks the spawn. */
	public void onSidebar(List<String> lines, long now) {
		if (state != State.GRINDING) return;
		for (String l : lines) {
			if (l.contains("Slay the boss!")) {
				state = State.BOSS;
				bossSpawn = now;
				return;
			}
		}
	}

	public long averageBossMs() {
		if (bossTimes.isEmpty()) return -1;
		long sum = 0;
		for (long t : bossTimes) sum += t;
		return sum / bossTimes.size();
	}

	public double bossesPerHour(long now) {
		if (sessionStart < 0 || kills == 0) return 0;
		double hours = Math.max(1, now - sessionStart) / 3_600_000.0;
		return kills / hours;
	}

	public void reset() {
		state = State.IDLE;
		questStart = bossSpawn = sessionStart = -1;
		kills = fails = 0;
		lastBossMs = lastQuestMs = rngXp = -1;
		bossTimes.clear();
		drops.clear();
		lastDrop = null;
	}

	public static String time(long ms) {
		if (ms < 0) return "-";
		long s = ms / 1000;
		return s >= 60 ? (s / 60) + ":" + String.format(java.util.Locale.ROOT, "%02d", s % 60) : String.format(java.util.Locale.ROOT, "%.1fs", ms / 1000.0);
	}
}
