package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.music.NowPlaying;
import dev.skyvisuals.music.NowPlaying.State;
import dev.skyvisuals.music.NowPlaying.Track;
import dev.skyvisuals.music.SpotifyWatcher;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * The now-playing card: the song's cover (or a Spotify-green tile with equalizer bars), the song and the artist, and a progress bar where the
 * platform reports the position. Its border flashes green for a moment when the song changes; in popup mode it only slides in
 * for a few seconds then. Position and size in the HUD editor and HUD settings.
 */
public final class NowPlayingWidget {
	public static final int WIDTH = 150;
	public static final int HEIGHT = 34;
	public static final int GREEN = 0xFF1DB954;
	private static final long FLASH_MS = 3_000;
	private static final long POPUP_MS = 6_000;
	private static final long SLIDE_MS = 300;

	private NowPlayingWidget() {}

	private static SkyVisualsConfig.NowPlaying cfg() {
		return SkyVisualsClient.cfg().nowPlaying;
	}

	/** Drawn size {w, h} at the configured scale. */
	public static int[] size() {
		float s = cfg().scale;
		return new int[] {Math.round(WIDTH * s), Math.round(HEIGHT * s)};
	}

	/**
	 * How far the card is shown, 0..1, for popup mode: slides in after a song change, stays, slides out. Always 1
	 * outside popup mode. Pure (unit-tested).
	 */
	public static float popupShown(boolean popupOnly, long sinceChange) {
		if (!popupOnly) return 1;
		if (sinceChange < 0 || sinceChange >= POPUP_MS) return 0;
		float in = Math.min(1, sinceChange / (float) SLIDE_MS);
		float out = Math.min(1, (POPUP_MS - sinceChange) / (float) SLIDE_MS);
		return Math.min(in, out);
	}

	/** Pixels a too-long text has scrolled by at {@code ms}: holds at the start, scrolls, wraps around. Pure. */
	public static int scroll(long ms, int textWidth, int room) {
		if (textWidth <= room) return 0;
		int cycle = textWidth + 24;
		long hold = 2_000;
		long t = ms % (hold + cycle * 40L);
		return t < hold ? 0 : (int) ((t - hold) / 40);
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		SkyVisualsConfig.NowPlaying c = cfg();
		if (!c.enabled || mc.getDebugOverlay().showDebugScreen()) return;
		SpotifyWatcher.Snapshot s = SpotifyWatcher.current();
		if (s.state() == State.NOT_RUNNING || (s.state() == State.PAUSED && !c.showWhenPaused)) return;
		long now = Util.getMillis();
		float shown = popupShown(c.popupOnly, now - s.changedAt());
		if (shown <= 0) return;
		float ease = 1 - (1 - shown) * (1 - shown);
		g.pose().pushMatrix();
		g.pose().translate(4 - (1 - ease) * (WIDTH * c.scale + 8), 4);
		g.pose().scale(c.scale, c.scale);
		draw(g, mc.font, s.state(), s.track(), s.positionMs(now), now - s.changedAt(), now, ease);
		g.pose().popMatrix();
	}

	/**
	 * Draws the card at 0,0 (WIDTH x HEIGHT). {@code track} may be null (paused before any song was seen);
	 * {@code sinceChange} drives the song-change flash; {@code opacity} fades the whole card.
	 */
	public static void draw(GuiGraphicsExtractor g, Font font, State state, Track track, long positionMs, long sinceChange,
			long now, float opacity) {
		boolean playing = state == State.PLAYING;
		float dim = playing ? 1 : 0.7F;
		float flash = sinceChange >= 0 && sinceChange < FLASH_MS ? 1 - sinceChange / (float) FLASH_MS : 0;
		SkyVisualsConfig.NowPlaying c = SkyVisualsClient.cfg().nowPlaying;
		int tint = track != null && c.coverTint && c.showCover ? CoverArt.color(track.art()) : 0;
		int accent = tint != 0 ? tint : GREEN;
		int border = Draw.lerpColor(tint != 0 ? (tint & 0xFFFFFF) | 0xC0000000 : 0x33FFFFFF, accent, flash);
		Draw.panel(g, 0, 0, WIDTH, HEIGHT, 7, Draw.withOpacity(0xE6141517, opacity), Draw.withOpacity(border, opacity));

		// the song's cover, dimmed while paused; else a green tile with equalizer bars, flat while paused
		Identifier cover = track != null && SkyVisualsClient.cfg().nowPlaying.showCover ? CoverArt.get(track.art()) : null;
		if (cover != null) {
			int shade = Draw.withOpacity(playing ? 0xFFFFFFFF : 0xFF8C8C8C, opacity);
			g.blit(RenderPipelines.GUI_TEXTURED, cover, 5, 5, 0, 0, 24, 24, CoverArt.SIZE, CoverArt.SIZE, CoverArt.SIZE, CoverArt.SIZE, shade);
			Draw.roundedOutline(g, 5, 5, 24, 24, 2, Draw.withOpacity(0x30FFFFFF, opacity));
		} else {
			drawTile(g, playing, now, opacity);
		}

		int tx = 35;
		int room = WIDTH - tx - 6;
		String title = track == null ? "Spotify" : track.title();
		String artist = track == null ? "" : track.artist();
		boolean progress = track != null && track.hasProgress();
		String right = progress ? NowPlaying.time(positionMs) + " / " + NowPlaying.time(track.durationMs()) : playing ? "" : "Paused";
		int rightW = right.isEmpty() ? 0 : font.width(right) + 4;
		int y = progress ? 6 : 8;

		int titleColor = Draw.withOpacity(0xFFFFFFFF, opacity * dim);
		int titleW = font.width(title);
		int shift = scroll(now, titleW, room);
		g.enableScissor(tx, y - 2, tx + room, y + 9);
		g.text(font, title, tx - shift, y, titleColor, false);
		if (shift > 0) g.text(font, title, tx - shift + titleW + 24, y, titleColor, false);
		g.disableScissor();

		int artistColor = Draw.withOpacity(0xFFB3B3B3, opacity * dim);
		g.text(font, font.plainSubstrByWidth(artist, room - rightW), tx, y + 11, artistColor, false);
		if (!right.isEmpty()) g.text(font, right, WIDTH - 6 - font.width(right), y + 11, Draw.withOpacity(0xFF8A8A8A, opacity), false);

		if (progress) {
			float f = Math.clamp(positionMs / (float) track.durationMs(), 0, 1);
			Draw.roundedRect(g, tx, 28, room, 2, 1, Draw.withOpacity(0x40FFFFFF, opacity));
			if (f > 0) Draw.roundedRect(g, tx, 28, Math.max(2, room * f), 2, 1, Draw.withOpacity(playing ? accent : 0xFFB3B3B3, opacity));
		}
	}

	/** Spotify-green tile with equalizer bars, flat while paused (no cover). */
	private static void drawTile(GuiGraphicsExtractor g, boolean playing, long now, float opacity) {
		Draw.roundedRect(g, 5, 5, 24, 24, 5, Draw.withOpacity(playing ? GREEN : 0xFF2E7D4A, opacity));
		for (int i = 0; i < 4; i++) {
			float h = playing ? 4 + 10 * (0.5F + 0.5F * (float) Math.sin(now / 1000.0 * (5.1 + i * 1.7) + i * 1.3)) : 3;
			Draw.roundedRect(g, 9 + i * 4.5F, 25 - h, 3, h, 1, Draw.withOpacity(0xFF0B0B0C, opacity));
		}
	}
}
