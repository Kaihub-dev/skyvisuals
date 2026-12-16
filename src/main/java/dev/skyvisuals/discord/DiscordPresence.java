package dev.skyvisuals.discord;

import com.google.gson.JsonObject;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.skyblock.DungeonFloor;
import dev.skyvisuals.skyblock.Sidebar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Discord Rich Presence: shows on your Discord profile that you are playing with Sky Visuals, and where (the SkyBlock
 * area or dungeon floor from the sidebar, or just singleplayer / multiplayer). It talks only to the Discord app on
 * this computer, never names a server other than Hypixel, and stops when turned off or when Discord closes.
 * <p>
 * The client thread works out the activity every few seconds; a background thread connects to Discord and sends it
 * when it changes (Discord allows only a few updates a minute).
 */
public final class DiscordPresence {
	static final long LOOK_EVERY_TICKS = 100;
	static final long RETRY_MS = 30_000, MIN_SEND_MS = 15_000;
	private static final long START = System.currentTimeMillis() / 1000;
	private static volatile Activity wanted;
	private static Thread worker;
	private static long lookedAt = Long.MIN_VALUE;

	/** What the profile shows: a top line and a second line. */
	public record Activity(String details, String state) {}

	private DiscordPresence() {}

	public static void tick(Minecraft mc) {
		SkyVisualsConfig.Discord d = SkyVisualsClient.cfg().discord;
		boolean on = d.enabled && !d.applicationId.isBlank();
		if (!on) {
			wanted = null;
			return;
		}
		long now = mc.level != null ? mc.level.getGameTime() : System.currentTimeMillis() / 50;
		if (Math.abs(now - lookedAt) < LOOK_EVERY_TICKS && wanted != null) return;
		lookedAt = now;
		ServerData server = mc.getCurrentServer();
		wanted = describe(mc.level != null, mc.hasSingleplayerServer(), server == null ? null : server.ip,
			mc.level != null && d.showLocation ? Sidebar.lines(mc) : List.of(), SkyVisualsClient.version());
		if (worker == null || !worker.isAlive()) {
			worker = new Thread(DiscordPresence::run, "Sky Visuals Discord presence");
			worker.setDaemon(true);
			worker.start();
		}
	}

	/** The activity for where you are. Pure (unit-tested). */
	public static Activity describe(boolean inWorld, boolean singleplayer, String serverIp, List<String> sidebar, String version) {
		String mod = "Sky Visuals " + version;
		if (!inWorld) return new Activity("In the menus", mod);
		if (singleplayer) return new Activity("Singleplayer", mod);
		boolean hypixel = serverIp != null && serverIp.toLowerCase(Locale.ROOT).contains("hypixel.net");
		if (!hypixel) return new Activity("Multiplayer", mod);
		DungeonFloor.Floor floor = DungeonFloor.parse(sidebar);
		if (floor != null) {
			return new Activity("Dungeons: " + (floor.master() ? "Master Mode " : "Floor ") + floor.number(), "Hypixel SkyBlock");
		}
		String area = area(sidebar);
		return area != null ? new Activity("SkyBlock: " + area, "Hypixel SkyBlock") : new Activity("Hypixel", mod);
	}

	/** The SkyBlock area from the sidebar's location line ("⏣ Hub", "ф Wizard Tower"), or null. Pure. */
	static String area(List<String> sidebar) {
		for (String line : sidebar) {
			int at = Math.max(line.indexOf('⏣'), line.indexOf('ф'));
			if (at < 0) continue;
			String area = DungeonFloor.ascii(line.substring(at + 1)).strip();
			if (!area.isEmpty()) return area;
		}
		return null;
	}

	private static void run() {
		DiscordIpc ipc = null;
		Activity sent = null;
		long sentAt = 0;
		try {
			while (true) {
				Activity want = wanted;
				SkyVisualsConfig.Discord d = SkyVisualsClient.cfg().discord;
				if (want == null) {
					if (ipc != null) {
						clear(ipc);
						ipc.close();
					}
					return;
				}
				try {
					if (ipc == null) {
						ipc = DiscordIpc.connect(d.applicationId.strip());
						sent = null;
					}
					long now = System.currentTimeMillis();
					if (!Objects.equals(want, sent) && now - sentAt >= MIN_SEND_MS) {
						ipc.send(DiscordIpc.FRAME, setActivity(want));
						ipc.read();
						sent = want;
						sentAt = now;
					}
					Thread.sleep(1_000);
				} catch (java.io.IOException | RuntimeException e) {
					if (ipc != null) ipc.close();
					ipc = null;
					SkyVisualsClient.LOGGER.debug("Discord presence: {}", e.getMessage());
					Thread.sleep(RETRY_MS);
				}
			}
		} catch (InterruptedException e) {
			if (ipc != null) ipc.close();
		}
	}

	private static void clear(DiscordIpc ipc) {
		try {
			JsonObject msg = command(null);
			ipc.send(DiscordIpc.FRAME, msg);
		} catch (java.io.IOException ignored) {
			// Discord clears it when the connection closes anyway
		}
	}

	static JsonObject setActivity(Activity a) {
		JsonObject activity = new JsonObject();
		activity.addProperty("details", a.details());
		activity.addProperty("state", a.state());
		JsonObject times = new JsonObject();
		times.addProperty("start", START);
		activity.add("timestamps", times);
		JsonObject assets = new JsonObject();
		assets.addProperty("large_image", "logo");
		assets.addProperty("large_text", "Sky Visuals");
		activity.add("assets", assets);
		return command(activity);
	}

	private static JsonObject command(JsonObject activity) {
		JsonObject args = new JsonObject();
		args.addProperty("pid", ProcessHandle.current().pid());
		if (activity != null) args.add("activity", activity);
		JsonObject msg = new JsonObject();
		msg.addProperty("cmd", "SET_ACTIVITY");
		msg.add("args", args);
		msg.addProperty("nonce", UUID.randomUUID().toString());
		return msg;
	}
}
