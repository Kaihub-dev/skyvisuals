package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * A small FPS and ping graph: the last {@value #SAMPLES} FPS readings (one per tick, about 6 seconds) as green bars and
 * ping (once a second) as a blue line over them. Ping comes from the tab list, so it is the server's own number.
 */
public final class PerfGraph {
	public static final int WIDTH = 124;
	public static final int HEIGHT = 46;
	static final int SAMPLES = 120;
	private static final int FPS_COLOR = 0xFF7ED957;
	private static final int PING_COLOR = 0xFF6EC6FF;
	private static final int[] fps = new int[SAMPLES];
	private static final int[] ping = new int[SAMPLES];
	private static int head;
	private static int filled;
	private static int ticks;
	private static int lastPing = -1;

	private PerfGraph() {}

	/** Called every client tick while the graph is on. */
	public static void tick(Minecraft mc) {
		if (!SkyVisualsClient.cfg().visuals.perfGraph) {
			filled = 0;
			return;
		}
		if (ticks++ % 20 == 0) lastPing = ping(mc);
		fps[head] = mc.getFps();
		ping[head] = lastPing;
		head = (head + 1) % SAMPLES;
		filled = Math.min(SAMPLES, filled + 1);
	}

	private static int ping(Minecraft mc) {
		if (mc.hasSingleplayerServer() || mc.getConnection() == null || mc.player == null) return -1;
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? -1 : info.getLatency();
	}

	/** A graph's top value: the samples' maximum rounded up to a step, so the scale does not jump every tick. Pure. */
	static int scaleTop(int max, int step) {
		return Math.max(step, (max + step - 1) / step * step);
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!SkyVisualsClient.cfg().visuals.perfGraph || mc.getDebugOverlay().showDebugScreen()) return;
		int[] b = HudLayout.PERF_GRAPH.base(g.guiWidth(), g.guiHeight());
		draw(g, mc.font, b[0], b[1], fps, ping, head, filled, mc.getFps(), lastPing);
	}

	/** Draws the graph at x, y from ring buffers whose newest sample is just before {@code head}. */
	static void draw(GuiGraphicsExtractor g, Font font, int x, int y, int[] fps, int[] ping, int head, int filled, int fpsNow, int pingNow) {
		Draw.panel(g, x, y, WIDTH, HEIGHT, 5, 0xC0141517, 0x30FFFFFF);
		g.text(font, fpsNow + " FPS", x + 5, y + 4, FPS_COLOR, false);
		String p = pingNow < 0 ? "-- ms" : pingNow + " ms";
		g.text(font, p, x + WIDTH - 5 - font.width(p), y + 4, PING_COLOR, false);
		int gx = x + 4, gy = y + 15, gw = WIDTH - 8, gh = HEIGHT - 19;
		g.fill(gx, gy, gx + gw, gy + gh, 0x40000000);
		int maxFps = 1, maxPing = 1;
		for (int i = 0; i < filled; i++) {
			int idx = Math.floorMod(head - 1 - i, SAMPLES);
			maxFps = Math.max(maxFps, fps[idx]);
			maxPing = Math.max(maxPing, ping[idx]);
		}
		int topFps = scaleTop(maxFps + maxFps / 4 + 1, 30);
		int topPing = scaleTop(maxPing + maxPing / 4 + 1, 50);
		int n = Math.min(filled, gw);
		int prevY = -1;
		for (int i = 0; i < n; i++) {
			int idx = Math.floorMod(head - 1 - i, SAMPLES);
			int px = gx + gw - 1 - i;
			int h = Math.round(gh * Math.min(1F, fps[idx] / (float) topFps));
			if (h > 0) g.fill(px, gy + gh - h, px + 1, gy + gh, 0x907ED957);
			if (ping[idx] >= 0) {
				int py = gy + gh - 1 - Math.round((gh - 1) * Math.min(1F, ping[idx] / (float) topPing));
				int y0 = prevY < 0 ? py : Math.min(prevY, py);
				int y1 = prevY < 0 ? py : Math.max(prevY, py);
				g.fill(px, y0, px + 1, y1 + 1, PING_COLOR);
				prevY = py;
			} else {
				prevY = -1;
			}
		}
	}
}
