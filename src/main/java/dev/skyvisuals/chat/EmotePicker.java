package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Emote picker for the chat box: typing {@code :} and a letter or two lists matching emotes above the input. Up/Down
 * choose, Tab (or a click) puts the emote in. Only changes the text in your input box.
 */
public final class EmotePicker {
	public static final int MAX_ROWS = 8;
	private static final int ROW_H = 11;
	private static int selected;
	private static String lastPrefix = "";
	private static int lastWidth;

	private EmotePicker() {}

	/** The word being typed at the cursor and the emotes that match it. */
	public record Match(int start, int end, List<Map.Entry<String, String>> entries) {}

	/** Finds a {@code :prefix} word ending at the cursor with at least one letter after the colon. Pure (unit-tested). */
	public static Match find(String text, int cursor, Map<String, String> table) {
		if (cursor <= 0 || cursor > text.length()) return null;
		int start = cursor;
		while (start > 0 && !Character.isWhitespace(text.charAt(start - 1))) start--;
		String word = text.substring(start, cursor);
		if (word.length() < 2 || word.charAt(0) != ':' || (text.startsWith("/") && start == 0)) return null;
		String prefix = word.toLowerCase(Locale.ROOT);
		List<Map.Entry<String, String>> out = new ArrayList<>();
		for (Map.Entry<String, String> e : table.entrySet()) {
			if (e.getKey().toLowerCase(Locale.ROOT).startsWith(prefix) && !e.getKey().equals(word)) out.add(e);
			if (out.size() == MAX_ROWS) break;
		}
		return out.isEmpty() ? null : new Match(start, cursor, out);
	}

	private static Match current(EditBox input) {
		if (!SkyVisualsClient.cfg().chat.emotes) return null;
		Match m = find(input.getValue(), input.getCursorPosition(), Emotes.table(true, SkyVisualsClient.cfg().chat.customEmotes));
		String prefix = m == null ? "" : input.getValue().substring(m.start(), m.end());
		if (!prefix.equals(lastPrefix)) selected = 0;
		lastPrefix = prefix;
		if (m != null) selected = Math.floorMod(selected, m.entries().size());
		return m;
	}

	public static void render(GuiGraphicsExtractor g, Font font, EditBox input, int screenHeight, int mouseX, int mouseY) {
		Match m = current(input);
		if (m == null) return;
		int w = 0;
		for (Map.Entry<String, String> e : m.entries()) w = Math.max(w, font.width(e.getKey()) + font.width(e.getValue()) + 18);
		lastWidth = w;
		int h = m.entries().size() * ROW_H + 4;
		int x = 2;
		int y = screenHeight - 16 - h;
		Draw.panel(g, x, y, w, h, 5, Draw.PANEL_SOLID, Draw.BORDER);
		for (int i = 0; i < m.entries().size(); i++) {
			Map.Entry<String, String> e = m.entries().get(i);
			int ry = y + 2 + i * ROW_H;
			boolean hover = mouseX >= x && mouseX < x + w && mouseY >= ry && mouseY < ry + ROW_H;
			if (i == selected || hover) g.fill(x + 2, ry, x + w - 2, ry + ROW_H, Draw.withOpacity(Draw.ACCENT, 0.45f));
			g.text(font, e.getValue(), x + 5, ry + 2, Draw.TEXT, false);
			g.text(font, e.getKey(), x + w - 5 - font.width(e.getKey()), ry + 2, Draw.TEXT_DIM, false);
		}
	}

	/** Up/Down/Tab while the picker is open; returns true when the key was used. */
	public static boolean keyPressed(EditBox input, int key) {
		Match m = current(input);
		if (m == null) return false;
		switch (key) {
			case org.lwjgl.glfw.GLFW.GLFW_KEY_UP -> selected = Math.floorMod(selected - 1, m.entries().size());
			case org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN -> selected = Math.floorMod(selected + 1, m.entries().size());
			case org.lwjgl.glfw.GLFW.GLFW_KEY_TAB -> insert(input, m, selected);
			default -> {
				return false;
			}
		}
		return true;
	}

	/** Click on a row; returns true when it hit one. */
	public static boolean mouseClicked(EditBox input, Font font, int screenHeight, double mouseX, double mouseY) {
		Match m = current(input);
		if (m == null) return false;
		int h = m.entries().size() * ROW_H + 4;
		int y = screenHeight - 16 - h;
		int row = (int) Math.floor((mouseY - y - 2) / ROW_H);
		if (mouseX < 2 || mouseX > 2 + lastWidth || row < 0 || row >= m.entries().size()) return false;
		insert(input, m, row);
		return true;
	}

	private static void insert(EditBox input, Match m, int index) {
		String text = input.getValue();
		String emote = m.entries().get(index).getValue() + " ";
		input.setValue(text.substring(0, m.start()) + emote + text.substring(m.end()));
		input.setCursorPosition(m.start() + emote.length());
	}
}
