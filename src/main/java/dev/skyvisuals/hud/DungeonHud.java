package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.skyblock.DungeonScore;
import dev.skyvisuals.skyblock.Terminals;
import dev.skyvisuals.skyblock.SkySession;
import dev.skyvisuals.skyblock.SessionStats;
import dev.skyvisuals.skyblock.PartyDashboard;
import dev.skyvisuals.skyblock.LeapMenu;
import dev.skyvisuals.world.WitherDragons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Dungeon HUD panels: score estimate, Goldor terminals, Wither King dragons. Each one is placed in the HUD editor. */
public final class DungeonHud {
	public static final int SCORE_W = 112, SCORE_H = 64;
	public static final int TERMINALS_W = 124, TERMINALS_H = 66;
	public static final int DRAGONS_W = 96, DRAGONS_H = 58;
	public static final int PARTY_W = 172, PARTY_H = 74, SESSION_W = 130, SESSION_H = 77;

	private static int panel() {
		return Draw.withOpacity(Draw.PANEL_SOLID, SkyVisualsClient.cfg().dungeons.hudOpacity);
	}
	private static final int EDGE = 0x30FFFFFF;

	private DungeonHud() {}

	private static boolean hidden(Minecraft mc) {
		return mc.getDebugOverlay().showDebugScreen();
	}

	public static void party(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!SkyVisualsClient.cfg().dungeons.partyDashboard || hidden(mc) || SkySession.PARTY.members().isEmpty()) return;
		int[] b = HudLayout.PARTY.base(g.guiWidth(), g.guiHeight());
		drawParty(g, mc.font, b[0], b[1], SkySession.PARTY);
	}

	public static void drawParty(GuiGraphicsExtractor g, Font f, int x, int y, PartyDashboard party) {
		var members = party.members();
		Draw.panel(g, x, y, PARTY_W, 19 + members.size() * 11, 5, panel(), Draw.BORDER);
		g.text(f, "Dungeon party", x + 6, y + 5, Draw.TEXT, false);
		String count = members.size() + " / 5";
		g.text(f, count, x + PARTY_W - 6 - f.width(count), y + 5, Draw.TEXT_DIM, false);
		int row = y + 17;
		for (var member : members) {
			String status = party.status(member);
			int color = switch (status) {
				case "Ready", "In run" -> 0xFF75E6B4;
				case "Waiting" -> 0xFFFFC263;
				case "Dead" -> 0xFFFF7878;
				default -> Draw.TEXT_DIM;
			};
			String cls = member.cls() + (member.level() > 0 ? " " + member.level() : "");
			g.text(f, f.plainSubstrByWidth(member.name(), 65), x + 6, row, Draw.TEXT, false);
			g.text(f, f.plainSubstrByWidth(cls, 52), x + 74, row, LeapMenu.classColor(member.cls()), false);
			g.text(f, status, x + PARTY_W - 6 - f.width(status), row, color, false);
			row += 11;
		}
	}

	public static void session(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!SkySession.visible() || hidden(mc)) return;
		int[] b = HudLayout.SESSION.base(g.guiWidth(), g.guiHeight());
		drawSession(g, mc.font, b[0], b[1], SkySession.stats());
	}

	public static void drawSession(GuiGraphicsExtractor g, Font f, int x, int y, SessionStats stats) {
		Draw.panel(g, x, y, SESSION_W, SESSION_H, 5, Draw.PANEL, Draw.BORDER);
		String[][] lines = {{"Session", stats.time()}, {"Purse gain", stats.earned()}, {"Spent", stats.spent()},
			{"Net profit", SessionStats.coins(stats.net())}, {"Coins / h", stats.hourly()},
			{"Runs " + stats.runs(), "Slayers " + stats.kills()}};
		for (int i = 0; i < lines.length; i++) {
			int top = y + 6 + i * 11;
			int color = i == 3 ? (stats.net() < 0 ? 0xFFFF7878 : 0xFF75E6B4) : Draw.TEXT;
			g.text(f, lines[i][0], x + 6, top, i == 0 ? Draw.TEXT : Draw.TEXT_DIM, false);
			g.text(f, lines[i][1], x + SESSION_W - 6 - f.width(lines[i][1]), top, color, false);
		}
	}

	public static void score(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		DungeonScore.Score s = DungeonScore.score();
		DungeonScore.Stats st = DungeonScore.stats();
		if (s == null || st == null || hidden(mc)) return;
		int[] b = HudLayout.DUNGEON_SCORE.base(g.guiWidth(), g.guiHeight());
		Font f = mc.font;
		int x = b[0], y = b[1];
		int total = s.total();
		int color = total >= 300 ? 0xFFFFD24A : total >= 270 ? 0xFF7ED957 : total >= 230 ? 0xFF6EC6FF : 0xFFFF6B6B;
		Draw.panel(g, x, y, SCORE_W, SCORE_H, 5, panel(), Draw.withOpacity(color, 0.6F));
		g.text(f, "Score", x + 5, y + 4, Draw.TEXT_DIM, false);
		String big = total + " " + s.grade();
		g.text(f, big, x + SCORE_W - 5 - f.width(big), y + 4, color, false);
		String[] rows = {
			"Secrets " + (st.secretsPct() < 0 ? "?" : String.format(Locale.ROOT, "%.1f%%", st.secretsPct())),
			"Crypts " + Math.max(0, st.crypts()) + "/5   Deaths " + Math.max(0, st.deaths()),
			"Puzzles " + st.puzzlesDone() + "/" + Math.max(0, st.puzzles()) + "   Rooms " + Math.max(0, st.clearedPct()) + "%",
			"Skill " + s.skill() + "  Explore " + s.exploration(),
		};
		for (int i = 0; i < rows.length; i++) g.text(f, rows[i], x + 5, y + 16 + i * 10, Draw.TEXT, false);
		int[] room = DungeonScore.roomSecrets();
		if (room != null) {
			String r = room[0] + "/" + room[1];
			g.text(f, r, x + SCORE_W - 5 - f.width(r), y + 16, room[0] >= room[1] ? 0xFF7ED957 : 0xFFFFD24A, false);
		}
	}

	public static void terminals(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!SkyVisualsClient.cfg().dungeons.terminalTracker || !Terminals.active() || hidden(mc)) return;
		int[] b = HudLayout.TERMINALS.base(g.guiWidth(), g.guiHeight());
		Font f = mc.font;
		int x = b[0], y = b[1];
		List<Terminals.Section> sections = Terminals.sections();
		Terminals.Section cur = sections.getLast();
		Draw.panel(g, x, y, TERMINALS_W, TERMINALS_H, 5, panel(), EDGE);
		String head = Terminals.coreOpen() ? "Core open" : "Section " + sections.size() + "/" + Terminals.SECTIONS;
		g.text(f, head, x + 5, y + 4, Terminals.coreOpen() ? 0xFF7ED957 : Draw.TEXT, false);
		String count = cur.done + "/" + cur.needed;
		g.text(f, count, x + TERMINALS_W - 5 - f.width(count), y + 4, cur.done >= cur.needed ? 0xFF7ED957 : 0xFFFFD24A, false);
		float share = cur.needed == 0 ? 0 : cur.done / (float) cur.needed;
		Draw.roundedRect(g, x + 5, y + 14, TERMINALS_W - 10, 2, 1, 0x40FFFFFF);
		Draw.roundedRect(g, x + 5, y + 14, Math.max(2, (TERMINALS_W - 10) * share), 2, 1, 0xFF7ED957);
		int row = 0;
		for (Map.Entry<String, int[]> e : cur.players.entrySet()) {
			if (row == 4) break;
			int[] n = e.getValue();
			String detail = (n[0] > 0 ? n[0] + "T " : "") + (n[1] > 0 ? n[1] + "L " : "") + (n[2] > 0 ? n[2] + "D" : "");
			g.text(f, f.plainSubstrByWidth(e.getKey(), 70), x + 5, y + 20 + row * 10, Draw.TEXT, false);
			g.text(f, detail.strip(), x + TERMINALS_W - 5 - f.width(detail.strip()), y + 20 + row * 10, Draw.TEXT_DIM, false);
			row++;
		}
	}

	public static void dragons(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!SkyVisualsClient.cfg().dungeons.dragonHud || hidden(mc)) return;
		List<WitherDragons.HudLine> lines = WitherDragons.hudLines(mc);
		if (lines.isEmpty()) return;
		int[] b = HudLayout.DRAGONS.base(g.guiWidth(), g.guiHeight());
		int x = b[0], y = b[1];
		Draw.panel(g, x, y, DRAGONS_W, 14 + lines.size() * 10, 5, panel(), EDGE);
		g.text(mc.font, "Dragons", x + 5, y + 4, Draw.TEXT_DIM, false);
		for (int i = 0; i < lines.size(); i++) g.text(mc.font, lines.get(i).text(), x + 5, y + 15 + i * 10, lines.get(i).color(), false);
	}
}
