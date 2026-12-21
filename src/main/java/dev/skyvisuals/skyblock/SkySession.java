package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Client-only observations. Reset the party per instance, retain the coin ledger between SkyBlock islands. */
public final class SkySession {
	public static final PartyDashboard PARTY = new PartyDashboard();
	private static SessionStats stats = new SessionStats();
	private static net.minecraft.client.multiplayer.ClientLevel world;
	private static long nextSample;
	private static boolean visible;

	private SkySession() {}

	public static SessionStats stats() { return stats; }
	public static boolean visible() { return visible; }

	public static void reset() {
		stats = new SessionStats();
		nextSample = 0;
	}

	private static void syncWorld(Minecraft mc) {
		if (world == mc.level) return;
		world = mc.level;
		PARTY.clear();
		stats.newWorld();
		stats.hide();
		nextSample = 0;
		visible = false;
		if (mc.getConnection() == null) reset();
	}

	public static void tick(Minecraft mc) {
		syncWorld(mc);
		var cfg = SkyVisualsClient.cfg();
		if (!cfg.dungeons.partyDashboard) PARTY.clear();
		if (!cfg.skyblock.sessionTracker) {
			visible = false;
			stats.pause();
		}
		if (world == null || (!cfg.dungeons.partyDashboard && !cfg.skyblock.sessionTracker)) return;
		long now = Util.getMillis();
		if (now < nextSample) return;
		nextSample = now + 500;
		boolean dungeon = DungeonFloor.inDungeon(mc);
		if (cfg.dungeons.partyDashboard && dungeon) PARTY.update(DungeonParty.members(mc));
		if (cfg.skyblock.sessionTracker) {
			long balance = SessionStats.purse(Sidebar.lines(mc));
			visible = balance >= 0 || dungeon;
			if (visible) stats.sample(balance, now);
			else stats.hide();
		}
	}

	public static void onChat(Component message) {
		var cfg = SkyVisualsClient.cfg();
		if (!cfg.dungeons.partyDashboard && !cfg.skyblock.sessionTracker) return;
		Minecraft mc = Minecraft.getInstance();
		syncWorld(mc);
		if (mc.player == null) return;
		for (String raw : ChatText.plain(message.getString()).split("\\R")) {
			String line = raw.strip();
			if (cfg.dungeons.partyDashboard) PARTY.onLine(line, mc.player.getGameProfile().name());
			if (cfg.skyblock.sessionTracker) stats.message(line);
		}
	}
}
