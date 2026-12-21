package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Movable HUD elements. Each element has its normal place (its vanilla position for the current screen size) and an
 * offset from it, stored in {@code hud.layout}. The HUD draws
 * every element shifted by its offset; the HUD editor drags these boxes. Bounds are close approximations of where
 * vanilla draws each element and are only used for the editor boxes and snapping.
 */
public enum HudLayout {
	HOTBAR("Hotbar"),
	HEALTH("Health"),
	FOOD("Hunger"),
	ARMOR("Armor"),
	AIR("Air bubbles"),
	EXPERIENCE("Experience bar"),
	EFFECTS("Potion effects"),
	SCOREBOARD("Scoreboard"),
	BOSS_BAR("Boss bar"),
	ACTION_BAR("Action bar"),
	TITLE("Titles"),
	SLAYER("Slayer tracker"),
	CASEOH("CaseOh"),
	NOW_PLAYING("Now playing"),
	PERF_GRAPH("FPS and ping graph"),
	PARTY("Party dashboard"),
		SESSION("Session profit"),
		DUNGEON_SCORE("Dungeon score"),
	TERMINALS("Terminals"),
	DRAGONS("Dragons"),
	NOTIFICATIONS("Notifications"),
	SLAYER_HEALTH("Slayer health"),
	SPRITE_1("Sprite 1"),
	SPRITE_2("Sprite 2"),
	SPRITE_3("Sprite 3"),
	SPRITE_4("Sprite 4");

	public final String label;

	HudLayout(String label) {
		this.label = label;
	}

	public String key() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	/** Normal bounds {x, y, w, h} in GUI pixels for a screen of size w x h. */
	public int[] base(int w, int h) {
		int cx = w / 2;
		return switch (this) {
			case HOTBAR -> new int[] {cx - 91, h - 22, 182, 22};
			case HEALTH -> new int[] {cx - 91, h - 39, 81, 9};
			case FOOD -> new int[] {cx + 10, h - 39, 81, 9};
			case ARMOR -> new int[] {cx - 91, h - 49, 81, 9};
			case AIR -> new int[] {cx + 10, h - 49, 81, 9};
			case EXPERIENCE -> new int[] {cx - 91, h - 32, 182, 8};
			case EFFECTS -> new int[] {w - 128, 1, 127, 52};
			case SCOREBOARD -> new int[] {w - 112, h / 2 - 60, 110, 120};
			case BOSS_BAR -> new int[] {cx - 91, 2, 182, 20};
			case ACTION_BAR -> new int[] {cx - 90, h - 74, 180, 12};
			case TITLE -> new int[] {cx - 110, h / 2 - 44, 220, 64};
			case SLAYER -> new int[] {2, 100, 130, 90};
			case SPRITE_1, SPRITE_2, SPRITE_3, SPRITE_4 -> {
				int i = ordinal() - SPRITE_1.ordinal();
				int[] s = HudSprites.size(i);
				yield new int[] {4 + i * 24, h - s[1] - 30 - i * 24, s[0], s[1]};
			}
			case NOW_PLAYING -> {
				int[] s = NowPlayingWidget.size();
				yield new int[] {4, 4, s[0], s[1]};
			}
			case PERF_GRAPH -> new int[] {w - PerfGraph.WIDTH - 2, 56, PerfGraph.WIDTH, PerfGraph.HEIGHT};
			case PARTY -> dungeonBox(4, 4, DungeonHud.PARTY_W, DungeonHud.PARTY_H);
			case SESSION -> new int[] {w - DungeonHud.SESSION_W - 4, h - DungeonHud.SESSION_H - 8, DungeonHud.SESSION_W, DungeonHud.SESSION_H};
			case DUNGEON_SCORE -> dungeonBox(4, 4 + partyHeight(), DungeonHud.SCORE_W, DungeonHud.SCORE_H);
			case TERMINALS -> dungeonBox(4, 4 + partyHeight() + scaled(DungeonHud.SCORE_H + 4), DungeonHud.TERMINALS_W, DungeonHud.TERMINALS_H);
			case DRAGONS -> dungeonBox(Math.min(cx + 96, w - scaled(DungeonHud.DRAGONS_W) - 4), 24, DungeonHud.DRAGONS_W, DungeonHud.DRAGONS_H);
			case NOTIFICATIONS -> new int[] {w - Notifications.WIDTH - 4, h / 2 - 80, Notifications.WIDTH, Notifications.SHOWN * (Notifications.ROW + 2)};
			case SLAYER_HEALTH -> SlayerHealthHud.bounds(w, h);
			case CASEOH -> {
				int[] s = CaseohOverlay.size();
				yield new int[] {w - s[0] - 4, h - s[1] - 24, s[0], s[1]};
			}
		};
	}

	private static int scaled(int n) { return Math.round(n * SkyVisualsClient.cfg().dungeons.hudScale); }

	private static int partyHeight() {
		return SkyVisualsClient.cfg().dungeons.partyDashboard ? scaled(DungeonHud.PARTY_H + 4) : 0;
	}

	private static int[] dungeonBox(int x, int y, int w, int h) {
		return new int[] {x, y, scaled(w), scaled(h)};
	}

	public static HudLayout sprite(int index) {
		return values()[SPRITE_1.ordinal() + index];
	}

	/** Elements shown in the HUD editor: sprite slots only when they have a file. */
	public boolean shown() {
		if (ordinal() >= SPRITE_1.ordinal()) return HudSprites.active(ordinal() - SPRITE_1.ordinal());
		if (this == NOW_PLAYING) return SkyVisualsClient.cfg().nowPlaying.enabled;
		if (this == PERF_GRAPH) return SkyVisualsClient.cfg().visuals.perfGraph;
		if (this == PARTY) return SkyVisualsClient.cfg().dungeons.partyDashboard;
		if (this == SESSION) return SkyVisualsClient.cfg().skyblock.sessionTracker;
		if (this == DUNGEON_SCORE) return SkyVisualsClient.cfg().dungeons.scoreTracker;
		if (this == TERMINALS) return SkyVisualsClient.cfg().dungeons.terminalTracker;
		if (this == DRAGONS) return SkyVisualsClient.cfg().dungeons.dragonHud;
		if (this == NOTIFICATIONS) return SkyVisualsClient.cfg().hud.notifications;
		if (this == SLAYER_HEALTH) return SkyVisualsClient.cfg().skyblock.slayerHealth;
		return true;
	}

	public int offsetX() {
		SkyVisualsConfig.Hud hud = SkyVisualsClient.cfg().hud;
		SkyVisualsConfig.Offset o = hud.layout.get(key());
		return o == null ? 0 : o.x;
	}

	public int offsetY() {
		SkyVisualsConfig.Hud hud = SkyVisualsClient.cfg().hud;
		SkyVisualsConfig.Offset o = hud.layout.get(key());
		return o == null ? 0 : o.y;
	}

	public void setOffset(int x, int y) {
		SkyVisualsConfig.Hud hud = SkyVisualsClient.cfg().hud;
		if (x == 0 && y == 0) {
			hud.layout.remove(key());
		} else {
			hud.layout.put(key(), new SkyVisualsConfig.Offset(x, y));
		}
	}

	public void reset() {
		setOffset(0, 0);
	}

	/** Runs {@code draw} with the pose shifted by this element's offset. */
	public void drawShifted(GuiGraphicsExtractor g, Runnable draw) {
		int x = offsetX();
		int y = offsetY();
		float scale = switch (this) {
			case PARTY, DUNGEON_SCORE, TERMINALS, DRAGONS -> SkyVisualsClient.cfg().dungeons.hudScale;
			case SLAYER_HEALTH -> SkyVisualsClient.cfg().skyblock.slayerScale;
			default -> 1;
		};
		if (x == 0 && y == 0 && scale == 1) {
			draw.run();
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		if (scale != 1) {
			int[] b = base(g.guiWidth(), g.guiHeight());
			g.pose().translate(b[0], b[1]);
			g.pose().scale(scale, scale);
			g.pose().translate(-b[0], -b[1]);
		}
		draw.run();
		g.pose().popMatrix();
	}

	/**
	 * Snapping for the editor: moves a box {x, y, w, h} so an edge or its center lines up with the screen center or
	 * edges when within {@code range}. Returns {x, y, guideX, guideY}, guides -1 when not snapped. Pure (unit-tested).
	 */
	public static int[] snap(int x, int y, int bw, int bh, int screenW, int screenH, int range) {
		int gx = -1;
		int gy = -1;
		int[][] xs = {{x, 0, 0}, {x + bw, screenW, screenW - bw}, {x + bw / 2, screenW / 2, screenW / 2 - bw / 2}};
		for (int[] c : xs) {
			if (Math.abs(c[0] - c[1]) <= range) {
				x = c[2];
				gx = c[1];
				break;
			}
		}
		int[][] ys = {{y, 0, 0}, {y + bh, screenH, screenH - bh}, {y + bh / 2, screenH / 2, screenH / 2 - bh / 2}};
		for (int[] c : ys) {
			if (Math.abs(c[0] - c[1]) <= range) {
				y = c[2];
				gy = c[1];
				break;
			}
		}
		return new int[] {x, y, gx, gy};
	}
}
