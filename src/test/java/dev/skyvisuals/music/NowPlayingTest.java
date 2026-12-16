package dev.skyvisuals.music;

import dev.skyvisuals.hud.NowPlayingWidget;
import dev.skyvisuals.music.NowPlaying.Reading;
import dev.skyvisuals.music.NowPlaying.State;
import dev.skyvisuals.music.NowPlaying.Track;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NowPlayingTest {
	@Test
	void windowTitles() {
		assertEquals(State.NOT_RUNNING, NowPlaying.fromWindowTitles(List.of()).state());
		Reading r = NowPlaying.fromWindowTitles(List.of("", "Daft Punk - One More Time"));
		assertEquals(State.PLAYING, r.state());
		assertEquals("One More Time", r.track().title());
		assertEquals("Daft Punk", r.track().artist());
		assertFalse(r.track().hasProgress());
		// only the first " - " splits: song titles may contain one
		assertEquals("Song - Remastered 2011", NowPlaying.fromWindowTitles(List.of("Artist - Song - Remastered 2011")).track().title());
		for (String paused : List.of("Spotify", "Spotify Premium", "Spotify Free", "Advertisement", "")) {
			assertEquals(Reading.PAUSED, NowPlaying.fromWindowTitles(List.of(paused)), paused);
		}
	}

	@Test
	void mprisFromDbusSend() {
		String metadata = """
			method return time=1733400000.1 sender=:1.50 -> destination=:1.60 serial=7 reply_serial=2
			   variant       array [
			         dict entry(
			            string "mpris:trackid"
			            variant                string "spotify:track:abc"
			         )
			         dict entry(
			            string "mpris:length"
			            variant                uint64 238000000
			         )
			         dict entry(
			            string "xesam:artist"
			            variant                array [
			                  string "Daft Punk"
			               ]
			         )
			         dict entry(
			            string "xesam:title"
			            variant                string "One More Time"
			         )
			      ]
			""";
		String status = "method return time=1 sender=:1.50 -> destination=:1.61 serial=8 reply_serial=2\n   variant       string \"Playing\"\n";
		String position = "method return time=1 sender=:1.50 -> destination=:1.62 serial=9 reply_serial=2\n   variant       int64 61500000\n";
		Reading r = NowPlaying.fromMpris(metadata, status, position);
		assertEquals(State.PLAYING, r.state());
		assertEquals(new Track("One More Time", "Daft Punk", 61_500, 238_000), r.track());
		assertEquals(State.PAUSED, NowPlaying.fromMpris(metadata, status.replace("Playing", "Paused"), null).state());
		assertEquals(Reading.NOT_RUNNING, NowPlaying.fromMpris(null, null, null));
	}

	@Test
	void appleScript() {
		Reading r = NowPlaying.fromAppleScript("playing\nOne More Time\nDaft Punk\n61,5\n238000\n");
		assertEquals(State.PLAYING, r.state());
		assertEquals(new Track("One More Time", "Daft Punk", 61_500, 238_000), r.track());
		assertEquals(State.PAUSED, NowPlaying.fromAppleScript("paused\nA\nB\n1.0\n2000").state());
		assertEquals(Reading.NOT_RUNNING, NowPlaying.fromAppleScript("not running\n"));
		assertEquals(Reading.PAUSED, NowPlaying.fromAppleScript("stopped"));
	}

	@Test
	void mediaControls() {
		Reading r = NowPlaying.fromMediaControls("OK\tPlaying\tOne More Time\tDaft Punk\t61500\t238000\tC:\\Temp\\cover-1.img");
		assertEquals(State.PLAYING, r.state());
		assertEquals(new Track("One More Time", "Daft Punk", 61_500, 238_000, "C:\\Temp\\cover-1.img"), r.track());
		assertEquals(State.PAUSED, NowPlaying.fromMediaControls("OK\tPaused\tA\tB\t0\t0\t").state());
		assertEquals(0, NowPlaying.fromMediaControls("OK\tPlaying\tA\tB\t5000\t0\t").track().positionMs(), "no length, no position");
		assertNull(NowPlaying.fromMediaControls("NONE"));
		assertNull(NowPlaying.fromMediaControls("ERR"));
		assertNull(NowPlaying.fromMediaControls(null));
		assertNull(NowPlaying.fromMediaControls("OK\tPlaying"));
	}

	@Test
	void coverAddresses() {
		String meta = "dict entry(\n string \"mpris:artUrl\"\n variant string \"https://open.spotify.com/image/ab67\"\n)\n"
			+ "dict entry(\n string \"xesam:title\"\n variant string \"T\"\n)";
		assertEquals("https://i.scdn.co/image/ab67", NowPlaying.fromMpris(meta, null, null).track().art());
		assertEquals("", NowPlaying.coverUrl("http://example.com/a.jpg"), "only https");
		assertEquals("", NowPlaying.coverUrl("file:///etc/passwd"));
		assertEquals("https://i.scdn.co/image/x", NowPlaying.fromAppleScript("playing\nA\nB\n1\n2000\nhttps://i.scdn.co/image/x").track().art());
		assertEquals("", NowPlaying.fromAppleScript("playing\nA\nB\n1\n2000").track().art());
	}

	@Test
	void coverScaling() {
		// 4x2 picture: the center 2x2 square is kept; each output pixel averages its block
		int red = 0xFF0000FF, blue = 0xFFFF0000, black = 0xFF000000;
		int[] px = {black, red, blue, black, black, red, blue, black};
		assertArrayEquals(new int[] {red, blue, red, blue}, dev.skyvisuals.hud.CoverArt.scale(px, 4, 2, 2));
		assertArrayEquals(new int[] {0xFF7F007F}, dev.skyvisuals.hud.CoverArt.scale(px, 4, 2, 1));
	}

	@Test
	void times() {
		assertEquals("0:00", NowPlaying.time(-5));
		assertEquals("1:01", NowPlaying.time(61_999));
		assertEquals("1:00:05", NowPlaying.time(3_605_000));
	}

	@Test
	void watcherSteps() {
		Track a = new Track("A", "X", 0, 0);
		Track b = new Track("B", "X", 0, 0);
		SpotifyWatcher.Snapshot s = SpotifyWatcher.next(SpotifyWatcher.Snapshot.NONE, new Reading(State.PLAYING, a), 1_000);
		assertEquals(1_000, s.changedAt());
		s = SpotifyWatcher.next(s, new Reading(State.PLAYING, a), 2_000);
		assertEquals(1_000, s.changedAt(), "same song keeps its change time");
		s = SpotifyWatcher.next(s, Reading.PAUSED, 3_000);
		assertEquals(State.PAUSED, s.state());
		assertEquals(a, s.track(), "a pause without a title keeps the song");
		assertEquals(1_000, s.changedAt());
		s = SpotifyWatcher.next(s, new Reading(State.PLAYING, b), 4_000);
		assertEquals(4_000, s.changedAt());
		assertSame(SpotifyWatcher.Snapshot.NONE, SpotifyWatcher.next(s, Reading.NOT_RUNNING, 5_000));
	}

	@Test
	void positionMovesOnWhilePlaying() {
		Track t = new Track("A", "X", 10_000, 12_000);
		assertEquals(11_500, new SpotifyWatcher.Snapshot(State.PLAYING, t, 1_000, 0).positionMs(2_500));
		assertEquals(12_000, new SpotifyWatcher.Snapshot(State.PLAYING, t, 1_000, 0).positionMs(9_000), "never past the end");
		assertEquals(10_000, new SpotifyWatcher.Snapshot(State.PAUSED, t, 1_000, 0).positionMs(9_000));
	}

	@Test
	void popupAndScroll() {
		assertEquals(1, NowPlayingWidget.popupShown(false, 999_999));
		assertEquals(0, NowPlayingWidget.popupShown(true, 6_000));
		assertEquals(1, NowPlayingWidget.popupShown(true, 3_000));
		assertEquals(0.5F, NowPlayingWidget.popupShown(true, 150), 1e-6);
		assertEquals(0, NowPlayingWidget.scroll(5_000, 50, 100), "short text does not scroll");
		assertEquals(0, NowPlayingWidget.scroll(1_000, 200, 100), "holds at the start");
		assertEquals(25, NowPlayingWidget.scroll(3_000, 200, 100));
	}
}
