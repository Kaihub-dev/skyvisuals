package dev.skyvisuals.music;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What Spotify is playing, as read from the Spotify app on this computer, and the parsers for each platform's
 * answer. Everything here is pure (unit-tested); {@link SpotifyWatcher} does the reading.
 */
public final class NowPlaying {
	private NowPlaying() {}

	public enum State {
		/** Spotify is not open. */
		NOT_RUNNING,
		/** Open, but paused or between songs. */
		PAUSED,
		PLAYING
	}

	/**
	 * A song. Position and duration are 0 when the platform does not report them. {@code art} is where its cover is: a
	 * file Spotify handed over (Windows), an https address (Linux, macOS), or empty.
	 */
	public record Track(String title, String artist, long positionMs, long durationMs, String art) {
		public Track(String title, String artist, long positionMs, long durationMs) {
			this(title, artist, positionMs, durationMs, "");
		}

		public boolean hasProgress() {
			return durationMs > 0;
		}

		/** Same song (position aside). */
		public boolean sameSong(Track o) {
			return o != null && title.equals(o.title) && artist.equals(o.artist);
		}
	}

	/** One reading: the state and, when known, the song (null while paused on Windows, where the title is hidden). */
	public record Reading(State state, Track track) {
		public static final Reading NOT_RUNNING = new Reading(State.NOT_RUNNING, null);
		public static final Reading PAUSED = new Reading(State.PAUSED, null);
	}

	/**
	 * Windows: the Spotify window's title is {@code "Artist - Song"} while a song plays and just {@code "Spotify"},
	 * {@code "Spotify Free"} or {@code "Spotify Premium"} while paused. Ads and other titles without the separator
	 * count as paused. {@code titles} are the titles of all Spotify windows; none means Spotify is not open.
	 */
	public static Reading fromWindowTitles(java.util.List<String> titles) {
		if (titles == null || titles.isEmpty()) return Reading.NOT_RUNNING;
		for (String t : titles) {
			if (t == null) continue;
			int dash = t.indexOf(" - ");
			if (dash <= 0 || dash + 3 >= t.length()) continue;
			String artist = t.substring(0, dash).strip();
			String title = t.substring(dash + 3).strip();
			if (artist.isEmpty() || title.isEmpty()) continue;
			return new Reading(State.PLAYING, new Track(title, artist, 0, 0));
		}
		return Reading.PAUSED;
	}

	private static final Pattern MPRIS_TITLE = Pattern.compile("\"xesam:title\"\\s*variant\\s+string \"(.*)\"");
	private static final Pattern MPRIS_ARTIST = Pattern.compile("\"xesam:artist\"\\s*variant\\s+array \\[\\s*string \"(.*)\"");
	private static final Pattern MPRIS_ART = Pattern.compile("\"mpris:artUrl\"\\s*variant\\s+string \"(.*)\"");
	private static final Pattern MPRIS_LENGTH = Pattern.compile("\"mpris:length\"\\s*variant\\s+u?int64 (\\d+)");
	private static final Pattern MPRIS_STRING = Pattern.compile("variant\\s+string \"(\\w+)\"");
	private static final Pattern MPRIS_INT = Pattern.compile("variant\\s+u?int64 (-?\\d+)");

	/**
	 * Linux: the answers of {@code dbus-send} for Spotify's MPRIS {@code Metadata}, {@code PlaybackStatus} and
	 * {@code Position} (null when that call failed). No metadata means Spotify is not open.
	 */
	public static Reading fromMpris(String metadata, String status, String position) {
		if (metadata == null || metadata.isBlank()) return Reading.NOT_RUNNING;
		String title = group(MPRIS_TITLE, metadata);
		String artist = group(MPRIS_ARTIST, metadata);
		String length = group(MPRIS_LENGTH, metadata);
		String playback = status == null ? null : group(MPRIS_STRING, status);
		String pos = position == null ? null : group(MPRIS_INT, position);
		if (title == null || title.isBlank()) return Reading.PAUSED;
		long durationMs = length == null ? 0 : Long.parseLong(length) / 1000;
		long positionMs = pos == null ? 0 : Math.max(0, Long.parseLong(pos) / 1000);
		Track track = new Track(title, artist == null ? "" : artist, positionMs, durationMs, coverUrl(group(MPRIS_ART, metadata)));
		return new Reading("Playing".equals(playback) ? State.PLAYING : State.PAUSED, track);
	}

	/**
	 * macOS: the AppleScript answer, either {@code "not running"}, {@code "stopped"}, or five lines: state
	 * ({@code playing} / {@code paused}), song, artist, position in seconds (decimal comma or point), duration in ms,
	 * then optionally the cover address.
	 */
	public static Reading fromAppleScript(String out) {
		if (out == null) return Reading.NOT_RUNNING;
		String s = out.strip();
		if (s.isEmpty() || s.equals("not running")) return Reading.NOT_RUNNING;
		String[] l = s.split("\\R", -1);
		if (l.length < 5) return Reading.PAUSED;
		try {
			long positionMs = Math.round(Double.parseDouble(l[3].strip().replace(',', '.')) * 1000);
			long durationMs = Math.round(Double.parseDouble(l[4].strip().replace(',', '.')));
			Track track = new Track(l[1].strip(), l[2].strip(), Math.max(0, positionMs), Math.max(0, durationMs),
				coverUrl(l.length > 5 ? l[5].strip() : null));
			if (track.title().isEmpty()) return Reading.PAUSED;
			return new Reading(l[0].strip().equals("playing") ? State.PLAYING : State.PAUSED, track);
		} catch (NumberFormatException e) {
			return Reading.PAUSED;
		}
	}

	/**
	 * Windows: one answer line of the media-controls helper ({@link WindowsSpotify}), tab separated:
	 * {@code OK, status, title, artist, position ms, length ms, cover file}. Null for anything else (no Spotify session),
	 * so the caller falls back to the window title.
	 */
	public static Reading fromMediaControls(String line) {
		if (line == null || !line.startsWith("OK\t")) return null;
		String[] f = line.split("\t", -1);
		if (f.length < 7) return null;
		State state = f[1].equals("Playing") ? State.PLAYING : State.PAUSED;
		if (f[2].isBlank()) return new Reading(state, null);
		try {
			long pos = Math.max(0, Math.round(Double.parseDouble(f[4].replace(',', '.'))));
			long len = Math.max(0, Math.round(Double.parseDouble(f[5].replace(',', '.'))));
			return new Reading(state, new Track(f[2].strip(), f[3].strip(), Math.min(pos, len), len, f[6].strip()));
		} catch (NumberFormatException e) {
			return new Reading(state, new Track(f[2].strip(), f[3].strip(), 0, 0, f[6].strip()));
		}
	}

	/** Only https covers are fetched; Spotify's old open.spotify.com/image links point at its image server. */
	static String coverUrl(String url) {
		if (url == null) return "";
		String u = url.strip().replace("https://open.spotify.com/image/", "https://i.scdn.co/image/");
		return u.startsWith("https://") ? u : "";
	}

	/** {@code m:ss}, or {@code h:mm:ss} from an hour up. */
	public static String time(long ms) {
		long s = Math.max(0, ms) / 1000;
		if (s >= 3600) return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
		return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
	}

	private static String group(Pattern p, String s) {
		Matcher m = p.matcher(s);
		return m.find() ? m.group(1) : null;
	}
}
