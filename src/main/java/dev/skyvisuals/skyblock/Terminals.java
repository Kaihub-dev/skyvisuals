package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Floor 7 / Master Mode 7 Goldor phase: who activated which terminals, levers and devices in each section, from the
 * chat lines Hypixel sends ("Steve activated a terminal! (3/7)"). A section ends when its count is full; the next
 * line starts the next one. "The Core entrance is opening!" ends the phase.
 */
public final class Terminals {
	static final Pattern PROGRESS = Pattern.compile("^([A-Za-z0-9_]{1,16}) (activated a terminal|completed a device|activated a lever)! \\((\\d+)/(\\d+)\\)");
	static final String START = "[BOSS] Goldor: Who dares trespass into my domain?";
	static final String CORE = "The Core entrance is opening!";
	public static final int SECTIONS = 4;

	/** One section: done / needed, and per player {terminals, levers, devices}. */
	public static final class Section {
		public int done;
		public int needed;
		public final Map<String, int[]> players = new LinkedHashMap<>();
	}

	private static final List<Section> sections = new ArrayList<>();
	private static boolean coreOpen;

	private Terminals() {}

	public static List<Section> sections() {
		return sections;
	}

	public static boolean coreOpen() {
		return coreOpen;
	}

	public static boolean active() {
		return !sections.isEmpty();
	}

	/** Called every client tick: forgets the run once you are off Floor 7. */
	public static void tick(net.minecraft.client.Minecraft mc) {
		if (active() && (mc.level == null || !DungeonFloor.floorSeven(mc))) reset();
	}

	public static void reset() {
		sections.clear();
		coreOpen = false;
	}

	public static void onChat(Component message) {
		if (!SkyVisualsClient.cfg().dungeons.terminalTracker) return;
		onLine(ChatText.plain(message.getString()));
	}

	/** One chat line. Pure apart from the tracker state (unit-tested). */
	static void onLine(String line) {
		String l = line.strip();
		if (l.startsWith(START)) {
			reset();
			return;
		}
		if (l.equals(CORE)) {
			coreOpen = true;
			return;
		}
		Matcher m = PROGRESS.matcher(l);
		if (!m.find()) return;
		int done = Integer.parseInt(m.group(3));
		int needed = Integer.parseInt(m.group(4));
		Section cur = sections.isEmpty() ? null : sections.getLast();
		if (cur == null || cur.done >= cur.needed || done < cur.done) {
			if (sections.size() >= SECTIONS && cur != null && done >= cur.done) return;
			cur = new Section();
			sections.add(cur);
		}
		cur.done = done;
		cur.needed = needed;
		int kind = switch (m.group(2)) {
			case "activated a terminal" -> 0;
			case "activated a lever" -> 1;
			default -> 2;
		};
		cur.players.computeIfAbsent(m.group(1), k -> new int[3])[kind]++;
	}
}
