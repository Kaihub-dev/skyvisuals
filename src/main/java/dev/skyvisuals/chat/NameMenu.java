package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.commands.CommandSender;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Click a player's chat line (chat open) for a small menu: party invite, message, SkyBlock profile, ignore, copy
 * name. Nothing is sent until you click an entry. Lines with their own click action (links, buttons) keep it.
 */
public final class NameMenu {
	/** Who sent a chat line: channel prefix, SkyBlock level, symbols and rank are skipped. */
	private static final Pattern SENDER = Pattern.compile(
		"^(?:(?:Party Finder|Party|Guild|Officer|Co-op|Friend) > |From |To )?(?:\\[\\d+\\] )?(?:[^\\w\\[\\s]+ )?(?:\\[[^\\]]+\\] )?"
			+ "([A-Za-z0-9_]{2,16})(?: \\[[^\\]]+\\])?(?::| joined| left| has )");
	private static final Pattern VANILLA = Pattern.compile("^<([A-Za-z0-9_]{2,16})> ");

	private static final int ROW = 13;
	private static final int WIDTH = 110;

	public enum Entry {
		INVITE("Party invite"), MESSAGE("Message"), PROFILE("View profile"), IGNORE("Ignore"), COPY("Copy name");

		public final String label;

		Entry(String label) {
			this.label = label;
		}
	}

	private static final List<Entry> ENTRIES = List.of(Entry.values());
	private static @Nullable String name;
	private static int menuX, menuY;

	private NameMenu() {}

	public static boolean enabled() {
		return SkyVisualsClient.cfg().chat.nameMenu;
	}

	public static @Nullable String openFor() {
		return name;
	}

	/** The player who wrote a chat line, or null when it is not a player's line. */
	public static @Nullable String senderName(String plain) {
		if (plain == null) return null;
		String line = plain.strip();
		Matcher m = SENDER.matcher(line);
		if (m.find()) return m.group(1);
		m = VANILLA.matcher(line);
		return m.find() ? m.group(1) : null;
	}

	/** Opens the menu for the sender of a clicked line. Returns false when the line has no player (or it is you). */
	public static boolean open(String plainLine, double x, double y, int screenWidth, int screenHeight) {
		String who = senderName(plainLine);
		Minecraft mc = Minecraft.getInstance();
		if (who == null || (mc.player != null && who.equalsIgnoreCase(mc.player.getGameProfile().name()))) return false;
		name = who;
		menuX = (int) Math.min(x, screenWidth - WIDTH - 2);
		menuY = (int) Math.min(y, screenHeight - height() - 18);
		return true;
	}

	public static void close() {
		name = null;
	}

	private static int height() {
		return 16 + ENTRIES.size() * ROW;
	}

	public static void render(GuiGraphicsExtractor g, Font font, int mx, int my) {
		String who = name;
		if (who == null) return;
		Draw.panel(g, menuX, menuY, WIDTH, height(), 5, Draw.PANEL_SOLID, Draw.ACCENT_BRIGHT);
		g.text(font, who, menuX + 6, menuY + 5, Draw.ACCENT_BRIGHT, false);
		for (int i = 0; i < ENTRIES.size(); i++) {
			int y = menuY + 16 + i * ROW;
			boolean hover = mx >= menuX && mx < menuX + WIDTH && my >= y && my < y + ROW;
			if (hover) g.fill(menuX + 2, y, menuX + WIDTH - 2, y + ROW, 0x30FFFFFF);
			g.text(font, ENTRIES.get(i).label, menuX + 8, y + 3, hover ? Draw.TEXT : Draw.TEXT_DIM, false);
		}
	}

	/** A click while the menu is open: runs the entry under it, and closes the menu either way. */
	public static boolean click(double mx, double my, EditBox input) {
		String who = name;
		if (who == null) return false;
		close();
		if (mx < menuX || mx >= menuX + WIDTH || my < menuY + 16) return true;
		int i = (int) ((my - menuY - 16) / ROW);
		if (i < 0 || i >= ENTRIES.size()) return true;
		run(ENTRIES.get(i), who, input);
		return true;
	}

	static void run(Entry entry, String who, EditBox input) {
		switch (entry) {
			case INVITE, PROFILE, IGNORE -> CommandSender.send(command(entry, who));
			case MESSAGE -> {
				input.setValue(command(entry, who));
				input.setFocused(true);
			}
			case COPY -> Minecraft.getInstance().keyboardHandler.setClipboard(who);
		}
	}

	/** The command (or for MESSAGE, the chat text) an entry uses. */
	public static String command(Entry entry, String who) {
		return switch (entry) {
			case INVITE -> "/p invite " + who;
			case MESSAGE -> "/msg " + who + " ";
			case PROFILE -> "/viewprofile " + who;
			case IGNORE -> "/ignore add " + who;
			case COPY -> who;
		};
	}
}
