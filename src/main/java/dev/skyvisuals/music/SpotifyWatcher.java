package dev.skyvisuals.music;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.music.NowPlaying.Reading;
import dev.skyvisuals.music.NowPlaying.State;
import dev.skyvisuals.music.NowPlaying.Track;
import net.minecraft.util.Util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Watches the Spotify app on this computer from a background thread: once a second while it is open, every 3 seconds
 * while it is closed, so it is picked up again by itself when Spotify starts. Nothing goes over the network; only the
 * local app is asked (Windows media controls, or the window title; MPRIS over D-Bus on Linux; AppleScript on macOS).
 * Only the cover picture may be fetched, from Spotify's image server, on Linux and macOS ({@code CoverArt}).
 */
public final class SpotifyWatcher {
	/** What the HUD shows: the state, the last known song, when its position was read and when the song changed. */
	public record Snapshot(State state, Track track, long sampledAt, long changedAt) {
		static final Snapshot NONE = new Snapshot(State.NOT_RUNNING, null, 0, 0);

		/** Position now: the read position moved on while playing, never past the end. */
		public long positionMs(long now) {
			if (track == null) return 0;
			long p = track.positionMs() + (state == State.PLAYING ? now - sampledAt : 0);
			return track.hasProgress() ? Math.clamp(p, 0, track.durationMs()) : Math.max(0, p);
		}
	}

	private static final long OPEN_POLL_MS = 1_000;
	private static final long CLOSED_POLL_MS = 3_000;
	private static final long ERROR_POLL_MS = 10_000;

	private static volatile Snapshot current = Snapshot.NONE;
	/** Replaces the real reader (client game test). */
	private static volatile Supplier<Reading> override;
	private static Thread worker;
	private static boolean warned;

	private SpotifyWatcher() {}

	public static Snapshot current() {
		return current;
	}

	/** Called every client tick: starts the watcher the first time it is turned on. */
	public static void tick() {
		if (!SkyVisualsClient.cfg().nowPlaying.enabled || (worker != null && worker.isAlive())) return;
		worker = new Thread(SpotifyWatcher::run, "Sky Visuals Spotify watcher");
		worker.setDaemon(true);
		worker.start();
	}

	/** Test hook: read from {@code reader} instead of Spotify (null restores the real reader). */
	public static void useReader(Supplier<Reading> reader) {
		override = reader;
	}

	private static void run() {
		while (true) {
			long wait = OPEN_POLL_MS;
			try {
				if (!SkyVisualsClient.cfg().nowPlaying.enabled) {
					current = Snapshot.NONE;
					WindowsSpotify.close();
					wait = CLOSED_POLL_MS;
				} else {
					Supplier<Reading> o = override;
					Reading r = o != null ? o.get() : read();
					update(r, Util.getMillis());
					if (r.state() == State.NOT_RUNNING) wait = CLOSED_POLL_MS;
				}
			} catch (Throwable t) {
				if (!warned) SkyVisualsClient.LOGGER.warn("Could not read Spotify; trying again every {} s", ERROR_POLL_MS / 1000, t);
				warned = true;
				current = Snapshot.NONE;
				wait = ERROR_POLL_MS;
			}
			try {
				Thread.sleep(wait);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	/** Folds a reading into the snapshot. A pause without a song (Windows) keeps the last song on screen. */
	static void update(Reading r, long now) {
		current = next(current, r, now);
	}

	/** Pure step of {@link #update} (unit-tested). */
	static Snapshot next(Snapshot prev, Reading r, long now) {
		if (r.state() == State.NOT_RUNNING) return Snapshot.NONE;
		Track track = r.track() != null ? r.track() : prev.track();
		if (track == null) return new Snapshot(r.state(), null, now, prev.changedAt());
		boolean changed = !track.sameSong(prev.track());
		return new Snapshot(r.state(), track, now, changed ? now : prev.changedAt());
	}

	private static Reading read() {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win")) {
			Reading r = NowPlaying.fromMediaControls(WindowsSpotify.mediaControls());
			return r != null ? r : NowPlaying.fromWindowTitles(WindowsSpotify.titles());
		}
		if (os.contains("mac")) return NowPlaying.fromAppleScript(run(List.of("osascript", "-e", APPLESCRIPT)));
		String base = "--print-reply --dest=org.mpris.MediaPlayer2.spotify /org/mpris/MediaPlayer2 org.freedesktop.DBus.Properties.Get "
			+ "string:org.mpris.MediaPlayer2.Player string:";
		String metadata = dbus(base + "Metadata");
		if (metadata == null) return Reading.NOT_RUNNING;
		return NowPlaying.fromMpris(metadata, dbus(base + "PlaybackStatus"), dbus(base + "Position"));
	}

	/** Asks Spotify without starting it when it is closed. */
	private static final String APPLESCRIPT = """
		if application "Spotify" is running then
			tell application "Spotify"
				set s to player state as string
				if s is "stopped" then return "stopped"
				return s & linefeed & (name of current track) & linefeed & (artist of current track) & linefeed & (player position as string) & linefeed & (duration of current track as string) & linefeed & (artwork url of current track)
			end tell
		else
			return "not running"
		end if""";

	private static String dbus(String args) {
		List<String> cmd = new java.util.ArrayList<>();
		cmd.add("dbus-send");
		cmd.addAll(List.of(args.split(" ")));
		return run(cmd);
	}

	/** Output of a short command, or null when it failed or took over 2 seconds. */
	private static String run(List<String> cmd) {
		try {
			Process p = new ProcessBuilder(cmd).redirectErrorStream(false).start();
			try (InputStream in = p.getInputStream()) {
				if (!p.waitFor(2, TimeUnit.SECONDS)) {
					p.destroyForcibly();
					return null;
				}
				String out = new String(in.readAllBytes(), StandardCharsets.UTF_8);
				return p.exitValue() == 0 ? out : null;
			}
		} catch (IOException e) {
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}
}
