package dev.skyvisuals.hud;

import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.skyblock.LeapMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A cleaner tab list: header and footer, then the entries in tidy columns of up to 20 on a rounded panel, with
 * coloured ping bars for real players and a class badge (Mage, Berserk...) in dungeons.
 */
public final class CleanTabList {
	static final int ROWS = 20, ROW_H = 10;
	static final Pattern CLASS = Pattern.compile("\\((Archer|Berserk|Healer|Mage|Tank|DEAD|EMPTY)\\b");

	private CleanTabList() {}

	/** Columns for n entries: as few as fit 20 rows. Pure (unit-tested). */
	static int columns(int n) {
		return Math.max(1, (n + ROWS - 1) / ROWS);
	}

	/** The dungeon class in a tab entry ("[71] Name (Mage XLII)"), or "". Pure (unit-tested). */
	static String dungeonClass(String plain) {
		Matcher m = CLASS.matcher(plain);
		return m.find() ? m.group(1) : "";
	}

	public static void render(GuiGraphicsExtractor g, int screenWidth, List<PlayerInfo> infos, Component header, Component footer,
			Function<PlayerInfo, Component> name) {
		Font font = Minecraft.getInstance().font;
		int n = infos.size();
		int cols = columns(n);
		int rows = Math.min(ROWS, (n + cols - 1) / Math.max(1, cols));
		List<Component> names = new ArrayList<>(n);
		int colW = 60;
		for (PlayerInfo info : infos) {
			Component c = name.apply(info);
			names.add(c);
			colW = Math.max(colW, font.width(c) + 26);
		}
		int width = Math.min(screenWidth - 20, cols * colW + 8);
		colW = (width - 8) / cols;
		List<FormattedCharSequence> head = header == null ? List.of() : font.split(header, width - 10);
		List<FormattedCharSequence> foot = footer == null ? List.of() : font.split(footer, width - 10);
		int height = 6 + head.size() * 9 + (head.isEmpty() ? 0 : 4) + rows * ROW_H + (foot.isEmpty() ? 0 : 4) + foot.size() * 9 + 4;
		int x = (screenWidth - width) / 2, y = 10;
		Draw.panel(g, x, y, width, height, 6, 0xD0141517, 0x30FFFFFF);
		int ty = y + 5;
		for (FormattedCharSequence line : head) {
			g.text(font, line, (screenWidth - font.width(line)) / 2, ty, -1, false);
			ty += 9;
		}
		if (!head.isEmpty()) ty += 4;
		for (int i = 0; i < n; i++) {
			int col = i / rows, row = i % rows;
			int cx = x + 4 + col * colW, cy = ty + row * ROW_H;
			if (row % 2 == 0) g.fill(cx, cy - 1, cx + colW - 2, cy + ROW_H - 1, 0x10FFFFFF);
			int textX = cx + 3;
			String cls = dungeonClass(ChatText.plain(names.get(i).getString()));
			if (!cls.isEmpty() && !cls.equals("EMPTY")) {
				int color = LeapMenu.classColor(cls);
				Draw.roundedRect(g, cx + 2, cy, 8, 8, 2, color);
				g.text(font, cls.substring(0, 1), cx + 4, cy, 0xFF101010, false);
				textX += 10;
			}
			g.text(font, net.minecraft.locale.Language.getInstance().getVisualOrder(font.substrByWidth(names.get(i), colW - (textX - cx) - 14)), textX, cy, -1, false);
			ping(g, cx + colW - 13, cy, infos.get(i).getLatency());
		}
		ty += rows * ROW_H;
		if (!foot.isEmpty()) ty += 4;
		for (FormattedCharSequence line : foot) {
			g.text(font, line, (screenWidth - font.width(line)) / 2, ty, -1, false);
			ty += 9;
		}
	}

	private static void ping(GuiGraphicsExtractor g, int x, int y, int latency) {
		if (latency <= 0) return;
		int bars = latency < 150 ? 4 : latency < 300 ? 3 : latency < 600 ? 2 : 1;
		int color = bars >= 4 ? 0xFF7ED957 : bars == 3 ? 0xFFFFD24A : 0xFFFF6B6B;
		for (int b = 0; b < 4; b++) {
			int h = 2 + b * 2;
			g.fill(x + b * 2, y + 8 - h, x + b * 2 + 1, y + 8, b < bars ? color : 0x40FFFFFF);
		}
	}
}
