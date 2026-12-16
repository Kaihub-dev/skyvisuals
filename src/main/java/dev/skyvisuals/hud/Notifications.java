package dev.skyvisuals.hud;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.render.Draw;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Notification centre: short toasts in the corner for things worth noticing (your name in party or guild chat,
 * friends joining, auctions, downtime, dragons), and the last 20 in a list while the "Notifications" key is held.
 */
public final class Notifications {
	public static final int WIDTH = 170, ROW = 14, SHOWN = 4;
	static final long TOAST_MS = 6_000L;
	static final Pattern FRIEND = Pattern.compile("^Friend > ([A-Za-z0-9_]{1,16}) (joined|left)\\.$");
	static final Pattern AUCTION = Pattern.compile("^\\[Auction] (.+?) bought (.+?) for ([\\d,]+) coins");
	static final Pattern CHANNEL = Pattern.compile("^(Party|Guild) > (?:\\[[^\\]]+\\] ?)?([A-Za-z0-9_]{1,16})(?: \\[[^\\]]+\\])?: (.*)$");

	/** One notification: text, colour, when it came in. */
	public record Note(String text, int color, long at) {}

	private static final Deque<Note> NOTES = new ArrayDeque<>();
	public static KeyMapping listKey;

	private Notifications() {}

	public static void register(KeyMapping.Category category) {
		listKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyvisuals.notifications", InputConstants.Type.KEYSYM,
			InputConstants.UNKNOWN.getValue(), category));
	}

	public static void push(String text, int color) {
		if (!SkyVisualsClient.cfg().hud.notifications) return;
		NOTES.addFirst(new Note(text, color, Util.getMillis()));
		while (NOTES.size() > 20) NOTES.removeLast();
	}

	public static List<Note> notes() {
		return List.copyOf(NOTES);
	}

	/** Every chat line: friends, auctions and your name in party or guild chat. */
	public static void onChat(Component message) {
		var hud = SkyVisualsClient.cfg().hud;
		if (!hud.notifications) return;
		Minecraft mc = Minecraft.getInstance();
		String me = mc.player == null ? "" : mc.player.getGameProfile().name();
		String text = classify(ChatText.plain(message.getString()), me, hud.friendToasts);
		if (text != null) push(text, text.startsWith("Friend") ? 0xFF7ED957 : text.startsWith("Sold") ? 0xFFFFD24A : 0xFF6EC6FF);
	}

	/** The toast for a chat line, or null. Pure (unit-tested). */
	static String classify(String line, String me, boolean friends) {
		String l = line.strip();
		Matcher m;
		if (friends && (m = FRIEND.matcher(l)).matches()) return "Friend " + m.group(1) + " " + m.group(2);
		if ((m = AUCTION.matcher(l)).find()) return "Sold " + m.group(2) + " to " + m.group(1) + " (" + m.group(3) + ")";
		if (!me.isEmpty() && (m = CHANNEL.matcher(l)).matches() && !m.group(2).equalsIgnoreCase(me)
			&& m.group(3).toLowerCase(Locale.ROOT).contains(me.toLowerCase(Locale.ROOT))) {
			return m.group(1) + ": " + m.group(2) + " mentioned you";
		}
		return null;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!SkyVisualsClient.cfg().hud.notifications || mc.getDebugOverlay().showDebugScreen()) return;
		boolean list = listKey != null && listKey.isDown() && mc.gui.screen() == null;
		long now = Util.getMillis();
		List<Note> show = new ArrayList<>();
		for (Note n : NOTES) {
			if (list || now - n.at() < TOAST_MS) show.add(n);
			if (!list && show.size() >= SHOWN) break;
		}
		if (show.isEmpty()) {
			if (list) show.add(new Note("No notifications yet", Draw.TEXT_DIM, now));
			else return;
		}
		int[] b = HudLayout.NOTIFICATIONS.base(g.guiWidth(), g.guiHeight());
		Font f = mc.font;
		for (int i = 0; i < show.size(); i++) {
			Note n = show.get(i);
			int y = b[1] + i * (ROW + 2);
			float fade = list ? 1 : Math.clamp((TOAST_MS - (now - n.at())) / 600F, 0, 1);
			Draw.panel(g, b[0], y, WIDTH, ROW, 4, Draw.withOpacity(0xFF141517, 0.85F * fade), Draw.withOpacity(n.color(), 0.6F * fade));
			Draw.roundedRect(g, b[0], y, 3, ROW, 1, Draw.withOpacity(n.color(), fade));
			g.text(f, f.plainSubstrByWidth(n.text(), WIDTH - 12), b[0] + 7, y + 3, Draw.withOpacity(0xFFFFFFFF, Math.max(0.05F, fade)), false);
		}
	}
}
