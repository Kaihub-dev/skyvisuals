package dev.skyvisuals.commands;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.hud.InfoStats;
import dev.skyvisuals.render.Draw;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Party {@code !commands}, answered automatically when enabled: {@code !tps} posts the TPS, {@code !warp} runs the
 * warp, {@code !f1}-{@code !f7} / {@code !m1}-{@code !m7} / {@code !k1}-{@code !k5} run the instance command,
 * {@code !stats} looks the player up and posts a summary, {@code !dt} shows a banner (nothing sent). Separately, when
 * auto requeue is on, the end of a dungeon or Kuudra run sends the requeue command after a short delay. Warp, instance
 * and requeue commands are only sent when you are the party leader ({@link PartyLeader}).
 * <p>
 * Safeguards: only party chat lines are read, per-player and global rate limits, optional whitelist, and outgoing
 * messages are queued at least {@code minSendIntervalSeconds} apart so the server is never flooded.
 */
public final class PartyCommands {
	private static final RequestGate GATE = new RequestGate();
	private static final Deque<String> QUEUE = new ArrayDeque<>();
	private static final int MAX_QUEUE = 4;
	private static long nextSendAt;
	private static long lastStatsAt = -1_000_000;
	private static String bannerText;
	private static long bannerUntil;
	/** When the pending auto requeue is sent (0: none pending). */
	private static long requeueAt;
	/** Who asked for downtime this run, name to reason (in order). Announced and cleared when the run ends. */
	private static final java.util.Map<String, String> DOWNTIME = new java.util.LinkedHashMap<>();
	/** A leader-only command waiting for /pl to say who leads (null: none), and until when it waits. */
	private static String leaderCommand;
	private static long leaderCommandUntil;
	private static final long LEADER_WAIT_MS = 5_000L;
	/**
	 * Players who left the party since you entered this instance (rejoins taken off), so the run end does not requeue
	 * a short party. Cleared when the world changes, i.e. on entering the next instance: a party that goes in already
	 * short requeues normally.
	 */
	private static final java.util.Set<String> LEFT = new java.util.LinkedHashSet<>();
	/** Auto requeue was already stopped for this instance (the run can send more than one end line). */
	private static boolean requeueStopped;
	/** The world you were in last tick; a new one means a new instance. */
	private static net.minecraft.client.multiplayer.ClientLevel instance;

	private PartyCommands() {}

	private static SkyVisualsConfig.Commands cfg() {
		return SkyVisualsClient.cfg().commands;
	}

	public static void onGameMessage(Component message, boolean overlay) {
		if (overlay) return;
		String raw = message.getString();
		String plain = ChatText.plain(raw);
		// Hypixel frames party notices (joins, leaves, /pl) between separator lines in one message: read line by line
		for (String line : plain.split("\n")) {
			PartyLeader.onLine(line, me());
			partyChanged(line);
		}
		if (isRunEnd(plain)) runEnded();
		onLine(raw);
	}

	private static String me() {
		Minecraft mc = Minecraft.getInstance();
		return mc.getUser() == null ? "" : mc.getUser().getName();
	}

	/**
	 * Sends a command only the party leader can run (warp, joining an instance, requeue), and only when that is you;
	 * other members' clients ignore it. If the leader is not known yet, asks the server with /pl and decides when the
	 * answer arrives.
	 */
	private static void asLeader(String command) {
		if (command == null || command.isBlank()) return;
		switch (PartyLeader.lead(me())) {
			case YES -> queue(command);
			case NO -> SkyVisualsClient.LOGGER.debug("Not party leader, ignored: {}", command);
			case UNKNOWN -> {
				if (leaderCommand == null) queue("/pl");
				leaderCommand = command;
				leaderCommandUntil = Util.getMillis() + LEADER_WAIT_MS;
			}
		}
	}

	/**
	 * True for the server's line that closes an instance: the dungeon summary header (sent for cleared and failed runs)
	 * or Kuudra's result. Pure (unit-tested).
	 */
	public static boolean isRunEnd(String plain) {
		if (plain == null) return false;
		String s = plain.strip();
		return s.equals("> EXTRA STATS <") || s.equals("KUUDRA DOWN!") || s.equals("DEFEAT");
	}

	/** A run just ended: schedules the requeue (once, however many end lines arrive). */
	static void runEnded() {
		SkyVisualsConfig.Commands c = cfg();
		if (!DOWNTIME.isEmpty()) {
			downtimeAtRunEnd();
			return;
		}
		if (!c.autoRequeue || c.requeueCommand.isBlank() || requeueAt != 0 || requeueStopped || PartyLeader.lead(me()) == PartyLeader.Lead.NO) return;
		if (!LEFT.isEmpty()) {
			stopRequeueForLeave();
			return;
		}
		requeueAt = Math.max(1, Util.getMillis() + (long) (c.autoRequeueDelaySeconds * 1000));
		local(String.format(Locale.ROOT, "Run over, requeueing in %.1f s.", c.autoRequeueDelaySeconds), ChatFormatting.GRAY);
	}

	/** Someone left during this instance: the party is short now, so this run end must not requeue (see {@link #LEFT}). */
	private static void partyChanged(String plain) {
		String gone = PartyLeader.left(plain);
		if (gone != null) {
			LEFT.add(gone);
			if (requeueAt != 0) {
				requeueAt = 0;
				stopRequeueForLeave();
			}
			return;
		}
		String back = PartyLeader.joined(plain);
		if (back != null && !LEFT.remove(back) && !LEFT.isEmpty()) LEFT.remove(LEFT.iterator().next());
	}

	private static void stopRequeueForLeave() {
		requeueStopped = true;
		local("Auto requeue stopped: " + String.join(", ", LEFT) + " left the party. Re-enter the floor yourself when ready.",
			ChatFormatting.GOLD);
	}

	/** For tests: players counted as having left during this instance. */
	public static int leftThisInstance() {
		return LEFT.size();
	}

	/** Every received chat/system line. */
	public static void onLine(String raw) {
		SkyVisualsConfig.Commands c = cfg();
		if (!c.enabled || raw == null) return;
		String plain = ChatText.plain(raw);
		PartyCommandParser.PartyLine line = PartyCommandParser.parseLine(plain, c.partyMessagePattern);
		if (line == null) return;
		PartyCommandParser.Request req = PartyCommandParser.parseCommand(line.sender(), line.message());
		if (req == null || !enabled(req.type(), c)) return;
		long now = Util.getMillis();
		RequestGate.Verdict v = GATE.check(req.sender(), now, false, (long) (c.globalCooldownSeconds * 1000),
			(long) (c.perPlayerCooldownSeconds * 1000), c.whitelistEnabled, RequestGate.parseWhitelist(c.whitelist));
		if (v != RequestGate.Verdict.ALLOW) {
			SkyVisualsClient.LOGGER.debug("Ignored party command {} from {}: {}", req.type(), req.sender(), v);
			return;
		}
		GATE.cardClosed(now);
		switch (req.type()) {
			case DOWNTIME -> {
				downtime(req.sender(), req.argument(), now);
			}
			case TPS -> queue(c.tpsMessage.replace("{tps}", String.format(Locale.ROOT, "%.1f", InfoStats.tps)));
			case WARP -> asLeader(c.warpCommand);
			case FLOOR, MASTER, KUUDRA -> asLeader(c.instanceCommands.getOrDefault(req.key(), ""));
			case STATS -> stats(req.argument(), now);
		}
	}

	/**
	 * Someone sent !dt: a big title on screen and a banner; when the run ends their request goes to party chat and
	 * auto requeue is skipped, so the party re-enters by hand. If the run already ended (requeue pending), that
	 * happens now.
	 */
	private static void downtime(String sender, String reason, long now) {
		SkyVisualsConfig.Commands c = cfg();
		DOWNTIME.put(sender, reason);
		if (c.downtimeBanner) {
			bannerText = sender + " needs downtime" + (reason.isEmpty() ? "" : ": " + reason);
			bannerUntil = now + 12_000L;
			Minecraft mc = Minecraft.getInstance();
			if (mc.gui != null) {
				mc.gui.hud.setTimes(5, 70, 20);
				mc.gui.hud.setSubtitle(Component.literal(sender + (reason.isEmpty() ? "" : ": " + reason)).withStyle(ChatFormatting.GOLD));
				mc.gui.hud.setTitle(Component.literal("Down time needed!!!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			}
		}
		dev.skyvisuals.hud.Notifications.push("Downtime: " + sender + (reason.isEmpty() ? "" : " (" + reason + ")"), 0xFFFFB050);
		if (requeueAt != 0) {
			requeueAt = 0;
			downtimeAtRunEnd();
		}
	}

	/** The run is over and someone needs downtime: say who and why in party chat, and do not requeue. */
	private static void downtimeAtRunEnd() {
		SkyVisualsConfig.Commands c = cfg();
		if (c.downtimeAnnounce) DOWNTIME.forEach((name, reason) -> queue(downtimeMessage(name, reason)));
		if (c.autoRequeue) local("Auto requeue stopped: downtime needed. Re-enter the floor yourself when ready.", ChatFormatting.GOLD);
		DOWNTIME.clear();
	}

	/** The party chat line for one downtime request. Pure (unit-tested). */
	public static String downtimeMessage(String name, String reason) {
		return "/pc Down time needed by " + name + (reason == null || reason.isBlank() ? "" : " : " + reason.strip());
	}

	/** For tests: downtime requests waiting for the run to end. */
	public static int downtimeRequests() {
		return DOWNTIME.size();
	}

	private static void stats(String user, long now) {
		SkyVisualsConfig.Commands c = cfg();
		if (c.hypixelApiKey.isBlank()) {
			local("!stats needs your Hypixel API key (Sky Visuals > Commands).", ChatFormatting.RED);
			return;
		}
		if (now - lastStatsAt < 5_000L) return;
		lastStatsAt = now;
		local("Looking up " + user + "...", ChatFormatting.GRAY);
		HypixelApi.lookup(user, c.hypixelApiKey).whenComplete((res, err) -> Minecraft.getInstance().execute(() -> {
			if (err != null) {
				local("Stats lookup for " + user + " failed: " + rootMessage(err), ChatFormatting.RED);
				return;
			}
			SkyblockStats.Result r = res.stats();
			dev.skyvisuals.skyblock.DungeonParty.rememberCatacombs(r.name(), r.catacombs());
			Minecraft mc = Minecraft.getInstance();
			if (mc.gui != null) mc.gui.hud.getChat().addClientSystemMessage(StatsCard.of(r, res.armor(), res.equipment()));
			queue(SkyblockStats.format(cfg().statsMessage, r));
		}));
	}

	private static String rootMessage(Throwable t) {
		while (t.getCause() != null) t = t.getCause();
		return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
	}

	/** A line only you see, prefixed so it is clear it came from the mod. */
	public static void local(String text, ChatFormatting color) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui == null) return;
		mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[Sky Visuals] ").withStyle(ChatFormatting.DARK_PURPLE)
			.append(Component.literal(text).withStyle(color)));
	}

	private static void queue(String text) {
		if (text == null || text.isBlank()) return;
		if (QUEUE.size() >= MAX_QUEUE) return;
		QUEUE.addLast(text);
	}

	/** Called every client tick: sends at most one queued message, spaced by the configured interval. */
	public static void tick(Minecraft mc) {
		long now = Util.getMillis();
		if (mc.level != instance) {
			instance = mc.level;
			LEFT.clear();
			requeueStopped = false;
		}
		if (requeueAt != 0 && now >= requeueAt) {
			requeueAt = 0;
			if (cfg().autoRequeue) asLeader(cfg().requeueCommand);
		}
		if (leaderCommand != null && (PartyLeader.lead(me()) != PartyLeader.Lead.UNKNOWN || now >= leaderCommandUntil)) {
			String command = leaderCommand;
			leaderCommand = null;
			if (PartyLeader.lead(me()) == PartyLeader.Lead.YES) queue(command);
		}
		if (QUEUE.isEmpty()) return;
		if (now < nextSendAt) return;
		if (CommandSender.send(QUEUE.pollFirst())) nextSendAt = now + (long) (cfg().minSendIntervalSeconds * 1000);
	}

	public static void sendInstance(String key) {
		queue(cfg().instanceCommands.getOrDefault(key, ""));
	}

	/** A SkyBlock shortcut key press: sends its command (spaced like every other send). */
	public static void sendShortcut(String command) {
		queue(command);
	}

	public static void requeue() {
		queue(cfg().requeueCommand);
	}

	private static boolean enabled(PartyCommandParser.Type t, SkyVisualsConfig.Commands c) {
		return switch (t) {
			case TPS -> c.cardTps;
			case WARP -> c.cardWarp;
			case DOWNTIME -> c.cardDowntime;
			case FLOOR -> c.cardFloors;
			case MASTER -> c.cardMasterFloors;
			case KUUDRA -> c.cardKuudra;
			case STATS -> c.cardStats;
		};
	}

	// ---- downtime banner --------------------------------------------------------------------------------------

	public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!cfg().enabled || bannerText == null || Util.getMillis() >= bannerUntil) return;
		Font font = Minecraft.getInstance().font;
		String text = "⏸ " + bannerText;
		int w = font.width(text) + 16;
		int x = (g.guiWidth() - w) / 2;
		Draw.panel(g, x, 4, w, 16, 8, Draw.withOpacity(0xFF5A3A1E, 0.92f), 0x66FFD38A);
		g.text(font, text, x + 8, 8, 0xFFFFE2B0, false);
	}

	public static boolean bannerShown() {
		return bannerText != null && Util.getMillis() < bannerUntil;
	}

	/** For tests: queued but not yet sent. */
	public static int queued() {
		return QUEUE.size();
	}
}
