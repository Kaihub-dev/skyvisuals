package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The main menu's Join button. It joins a server from your multiplayer list (the same entry the Multiplayer screen
 * uses, so its resource pack choice and name stay as you set them), by default the {@code mc.hypixel.net} entry.
 * When the list has no entry for the address, the button joins the address directly.
 */
public final class QuickJoin {
	public static final String DEFAULT_SERVER = "mc.hypixel.net";
	/** The server list is read from disk at most this often while the settings list its entries. */
	private static final long CACHE_MS = 3000;
	private static List<ServerData> cached = List.of();
	private static long cachedAt;

	private QuickJoin() {}

	/** True when the Join button is shown. */
	public static boolean enabled(SkyVisualsConfig.MainMenu m) {
		return m.quickJoinServer != null && !m.quickJoinServer.isBlank();
	}

	/** The button text: "Join " + the label, else the server list name, else the address. */
	public static String buttonLabel(SkyVisualsConfig.MainMenu m) {
		if (!m.quickJoinName.isBlank()) return "Join " + m.quickJoinName.strip();
		ServerData entry = find(m.quickJoinServer, true);
		return "Join " + (entry != null && !entry.name.isBlank() ? entry.name : m.quickJoinServer.strip());
	}

	public static void join(Screen parent, SkyVisualsConfig.MainMenu m) {
		Minecraft mc = Minecraft.getInstance();
		String address = m.quickJoinServer.strip();
		ServerData data = find(address, true);
		if (data == null) data = new ServerData(m.quickJoinName.isBlank() ? address : m.quickJoinName.strip(), address, ServerData.Type.OTHER);
		ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(data.ip), data, false, null);
	}

	/** The saved multiplayer entry for an address (port 25565 and letter case do not matter), or null. */
	private static @Nullable ServerData find(String address, boolean fresh) {
		String want = normalize(address);
		if (want.isEmpty()) return null;
		for (ServerData s : servers(fresh)) if (normalize(s.ip).equals(want)) return s;
		return null;
	}

	/** Lower case, no spaces, no trailing dot, no default port. Pure (unit-tested). */
	public static String normalize(String address) {
		if (address == null) return "";
		String a = address.strip().toLowerCase(Locale.ROOT);
		if (a.endsWith(":25565")) a = a.substring(0, a.length() - ":25565".length());
		while (a.endsWith(".")) a = a.substring(0, a.length() - 1);
		return a;
	}

	/** Setting options: off, the default Hypixel entry, then every server in the multiplayer list (by address). */
	public static List<String> choices() {
		Set<String> seen = new LinkedHashSet<>();
		List<String> out = new ArrayList<>();
		out.add(DEFAULT_SERVER);
		seen.add(normalize(DEFAULT_SERVER));
		out.add("");
		for (ServerData s : servers(false)) if (seen.add(normalize(s.ip))) out.add(s.ip.strip());
		return out;
	}

	/** How a setting option reads: the server list name and its address. */
	public static String display(String address) {
		if (address == null || address.isBlank()) return "Off (no Join button)";
		ServerData entry = find(address, false);
		if (entry != null) return entry.name + " (" + entry.ip + ")";
		return address + (normalize(address).equals(DEFAULT_SERVER) ? " (Hypixel, not in your list)" : " (not in your list)");
	}

	private static List<ServerData> servers(boolean fresh) {
		long now = System.currentTimeMillis();
		if (!fresh && now - cachedAt < CACHE_MS) return cached;
		List<ServerData> out = new ArrayList<>();
		try {
			ServerList list = new ServerList(Minecraft.getInstance());
			list.load();
			for (int i = 0; i < list.size(); i++) out.add(list.get(i));
		} catch (RuntimeException e) {
			SkyVisualsClient.LOGGER.warn("Sky Visuals could not read the server list", e);
		}
		cached = out;
		cachedAt = now;
		return out;
	}
}
