package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.commands.HypixelApi;
import dev.skyvisuals.commands.PartyCommands;
import dev.skyvisuals.commands.SkyblockStats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Party finder auto-stats: when someone joins your Party Finder group, their stats are looked up with your own
 * Hypixel API key and shown as a chat line only you see. Nothing is sent to the server or to party chat. At most one
 * lookup every 1.5 s; the same player is not looked up again for 10 minutes.
 */
public final class PartyFinderStats {
	static final Pattern JOIN = Pattern.compile("^Party Finder > ([A-Za-z0-9_]{1,16}) joined the dungeon group! \\((\\w+) Level (\\d+)\\)");
	private static final long SPACING_MS = 1_500L;
	private static final long REPEAT_MS = 10 * 60_000L;
	private static final Deque<String[]> PENDING = new ArrayDeque<>();
	private static final Map<String, Long> LOOKED_UP = new HashMap<>();
	private static long nextLookup;
	private static boolean hintShown;
	/** Joins seen this session (read by the client game test). */
	public static int joinsSeen;

	private PartyFinderStats() {}

	/** {name, class, level} from a Party Finder join line, or null. Pure (unit-tested). */
	public static String[] parseJoin(String plain) {
		Matcher m = JOIN.matcher(plain.strip());
		return m.find() ? new String[] {m.group(1), m.group(2), m.group(3)} : null;
	}

	public static void onChat(Component message) {
		if (!SkyVisualsClient.cfg().skyblock.partyFinderStats) return;
		String[] join = parseJoin(ChatText.plain(message.getString()));
		if (join == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.getUser() != null && join[0].equalsIgnoreCase(mc.getUser().getName())) return;
		joinsSeen++;
		if (SkyVisualsClient.cfg().commands.hypixelApiKey.isBlank()) {
			if (!hintShown) {
				hintShown = true;
				PartyCommands.local("Party finder stats need your Hypixel API key (Sky Visuals > Commands).", ChatFormatting.GRAY);
			}
			return;
		}
		Long last = LOOKED_UP.get(join[0].toLowerCase(Locale.ROOT));
		if (last != null && Util.getMillis() - last < REPEAT_MS) return;
		PENDING.addLast(join);
	}

	public static void tick(Minecraft mc) {
		if (PENDING.isEmpty()) return;
		long now = Util.getMillis();
		if (now < nextLookup) return;
		nextLookup = now + SPACING_MS;
		String[] join = PENDING.pollFirst();
		LOOKED_UP.put(join[0].toLowerCase(Locale.ROOT), now);
		HypixelApi.lookup(join[0], SkyVisualsClient.cfg().commands.hypixelApiKey).whenComplete((res, err) -> mc.execute(() -> {
			String who = join[0] + " (" + join[1] + " " + join[2] + ")";
			if (err != null) {
				Throwable t = err;
				while (t.getCause() != null) t = t.getCause();
				PartyCommands.local(who + ": lookup failed (" + t.getMessage() + ")", ChatFormatting.RED);
				return;
			}
			SkyblockStats.Result r = res.stats();
			DungeonParty.rememberCatacombs(join[0], r.catacombs());
			StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%s: Catacombs %.1f, skill avg %.1f", who, r.catacombs(), r.skillAverage()));
			if (!res.armor().isEmpty()) sb.append(" | ").append(String.join(", ", res.armor()));
			if (r.note() != null) sb.append(" | ").append(r.note());
			PartyCommands.local(sb.toString(), ChatFormatting.AQUA);
		}));
	}
}
