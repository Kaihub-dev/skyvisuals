package dev.skyvisuals.hud;

import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The sidebar without the filler: blank spacer lines (kept once between groups), the date / server line and the
 * website line, drawn in a rounded panel. Same place and order as vanilla.
 */
public final class CompactSidebar {
	static final Pattern DATE = Pattern.compile("^\\d{2}/\\d{2}/\\d{2}\\b.*");

	private CompactSidebar() {}

	/** Which lines (plain text, top to bottom) stay. Pure (unit-tested). */
	static List<Integer> keep(List<String> lines) {
		List<Integer> out = new ArrayList<>();
		boolean lastBlank = true;
		for (int i = 0; i < lines.size(); i++) {
			String a = DungeonFloor.ascii(lines.get(i)).strip();
			if (DATE.matcher(a).matches() || a.toLowerCase(java.util.Locale.ROOT).endsWith("hypixel.net")) continue;
			boolean blank = a.isEmpty();
			if (blank && lastBlank) continue;
			out.add(i);
			lastBlank = blank;
		}
		while (!out.isEmpty() && DungeonFloor.ascii(lines.get(out.getLast())).isBlank()) out.removeLast();
		return out;
	}

	public static void render(GuiGraphicsExtractor g, Objective objective, Comparator<PlayerScoreEntry> order) {
		Font font = Minecraft.getInstance().font;
		Scoreboard board = objective.getScoreboard();
		NumberFormat format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
		List<Component> names = new ArrayList<>();
		List<Component> scores = new ArrayList<>();
		board.listPlayerScores(objective).stream().filter(e -> !e.isHidden()).sorted(order).limit(15).forEach(e -> {
			names.add(PlayerTeam.formatNameForTeam(board.getPlayersTeam(e.owner()), e.ownerName()));
			scores.add(e.formatValue(format));
		});
		List<Integer> rows = keep(names.stream().map(c -> ChatText.plain(c.getString())).toList());
		Component title = objective.getDisplayName();
		int width = font.width(title);
		for (int i : rows) {
			int sw = font.width(scores.get(i));
			width = Math.max(width, font.width(names.get(i)) + (sw > 0 ? 6 + sw : 0));
		}
		int height = rows.size() * 9;
		int bottom = g.guiHeight() / 2 + height / 3;
		int left = g.guiWidth() - width - 5;
		int top = bottom - height - 12;
		Draw.panel(g, left - 4, top - 2, width + 8, height + 15, 5, 0xB0141517, 0x30FFFFFF);
		g.text(font, title, left + width / 2 - font.width(title) / 2, top + 1, -1, false);
		for (int r = 0; r < rows.size(); r++) {
			int i = rows.get(r);
			int y = top + 12 + r * 9;
			g.text(font, names.get(i), left, y, -1, false);
			int sw = font.width(scores.get(i));
			if (sw > 0) g.text(font, scores.get(i), left + width - sw, y, -1, false);
		}
	}
}
