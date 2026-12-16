package dev.skyvisuals.commands;

import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/**
 * The only place Sky Visuals sends anything to a server: party command replies (when enabled) and the instance /
 * requeue keybinds. Callers go through {@link PartyCommands}, which rate-limits and spaces messages out.
 */
public final class CommandSender {
	/** Number of messages/commands sent this session (read by the client game test). */
	public static int sentCount;
	public static String lastSent = "";

	private CommandSender() {}

	public static boolean send(String text) {
		if (text == null || text.isBlank()) return false;
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection == null) return false;
		String t = text.strip();
		if (t.startsWith("/")) connection.sendCommand(t.substring(1));
		else connection.sendChat(t);
		sentCount++;
		lastSent = t;
		SkyVisualsClient.LOGGER.info("Sent: {}", t);
		return true;
	}
}
