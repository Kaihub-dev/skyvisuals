package dev.skyvisuals.music;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.ptr.IntByReference;
import dev.skyvisuals.SkyVisualsClient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Windows readers, called from the watcher thread only.
 * <ul>
 * <li>{@link #mediaControls()}: Windows' media controls (the panel behind the volume keys), where Spotify shares the
 * song, play state, position, length and cover. Read by one PowerShell helper that stays open and answers a line per
 * request; it saves the cover to a temp file when it changes. Nothing leaves this computer.</li>
 * <li>{@link #titles()}: the fallback, the titles of the Spotify app's windows (JNA, which Minecraft ships).</li>
 * </ul>
 */
final class WindowsSpotify {
	private static final long RESCAN_MS = 3_000;
	/** After this many helper failures in a row, only the window title is used until the game restarts. */
	private static final int MAX_FAILURES = 3;
	private static Set<Long> pids = Set.of();
	private static long lastScan;

	private static Process helper;
	private static OutputStream requests;
	private static BlockingQueue<String> answers;
	private static int failures;
	private static Path coverDir;

	private WindowsSpotify() {}

	/**
	 * Asks Windows' media controls about Spotify. Returns the helper's answer line ({@code OK\t...}, {@code NONE} when
	 * Spotify has no media session, {@code ERR}), or null when the helper is unavailable.
	 */
	static String mediaControls() {
		if (failures >= MAX_FAILURES) return null;
		try {
			if (helper == null || !helper.isAlive()) start();
			answers.clear();
			requests.write('\n');
			requests.flush();
			String line = answers.poll(4, TimeUnit.SECONDS);
			if (line == null) throw new IOException("no answer");
			failures = 0;
			return line;
		} catch (IOException e) {
			if (++failures >= MAX_FAILURES) SkyVisualsClient.LOGGER.warn("Windows media controls unavailable, using the Spotify window title", e);
			close();
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}

	/** Stops the helper (feature turned off). It also ends by itself when the game closes, as its input closes. */
	static void close() {
		if (helper != null) helper.destroy();
		helper = null;
		if (coverDir != null) {
			try (var files = Files.list(coverDir)) {
				for (Path f : (Iterable<Path>) files::iterator) Files.deleteIfExists(f);
				Files.deleteIfExists(coverDir);
			} catch (IOException ignored) {
				// temp files, removed by the system later
			}
			coverDir = null;
		}
	}

	private static void start() throws IOException {
		Path dir = Files.createTempDirectory("skyvisuals-cover");
		coverDir = dir;
		String script = SCRIPT.replace("%DIR%", dir.toString().replace("'", "''"));
		String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
		helper = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
			.redirectError(ProcessBuilder.Redirect.DISCARD).start();
		requests = helper.getOutputStream();
		BlockingQueue<String> queue = new ArrayBlockingQueue<>(8);
		answers = queue;
		Process p = helper;
		Thread reader = new Thread(() -> {
			try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
				for (String line; (line = in.readLine()) != null; ) {
					queue.clear();
					queue.offer(line);
				}
			} catch (IOException ignored) {
				// helper closed
			}
		}, "Sky Visuals media controls reader");
		reader.setDaemon(true);
		reader.start();
	}

	/**
	 * The helper: waits for a line on its input, answers one line. Covers are written as cover-N.img next to each
	 * other; a new file only when the picture changed (Spotify sometimes updates the cover a moment after the title),
	 * and the old one is deleted.
	 */
	private static final String SCRIPT = """
		$ErrorActionPreference = 'Stop'
		[Console]::OutputEncoding = [Text.Encoding]::UTF8
		Add-Type -AssemblyName System.Runtime.WindowsRuntime
		$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
		function Await($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $null = $t.Wait(3000); $t.Result }
		$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
		$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
		$toStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [type[]]@([Windows.Storage.Streams.IInputStream]))
		$md5 = [Security.Cryptography.MD5]::Create()
		$dir = '%DIR%'
		$mgr = $null; $key = $null; $tries = 0; $hash = ''; $art = ''; $n = 0
		function Say($s) { [Console]::Out.WriteLine($s); [Console]::Out.Flush() }
		function Clean($s) { if ($s) { $s -replace '[\\t\\r\\n]', ' ' } else { '' } }
		while ($null -ne [Console]::In.ReadLine()) {
		  try {
		    if (-not $mgr) { $mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]) }
		    $s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*spotify*' } | Select-Object -First 1
		    if (-not $s) { Say 'NONE'; continue }
		    $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
		    $status = [string]$s.GetPlaybackInfo().PlaybackStatus
		    $k = "$($p.Artist)|$($p.Title)"
		    if ($k -ne $key) { $key = $k; $tries = 4 }
		    if ($tries -gt 0) {
		      $tries--
		      $bytes = $null
		      if ($p.Thumbnail) {
		        $st = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
		        $ns = $toStream.Invoke($null, @($st)); $ms = New-Object IO.MemoryStream; $ns.CopyTo($ms); $ns.Dispose()
		        $bytes = $ms.ToArray()
		      }
		      $h = if ($bytes) { [Convert]::ToBase64String($md5.ComputeHash($bytes)) } else { '' }
		      if ($h -ne $hash) {
		        $hash = $h
		        if ($art) { Remove-Item -LiteralPath $art -ErrorAction SilentlyContinue }
		        $art = ''
		        if ($bytes) { $n++; $art = Join-Path $dir "cover-$n.img"; [IO.File]::WriteAllBytes($art, $bytes) }
		      }
		    }
		    $tl = $s.GetTimelineProperties()
		    $pos = $tl.Position.TotalMilliseconds
		    if ($status -eq 'Playing' -and $tl.LastUpdatedTime.Year -gt 2000) { $pos += ([DateTimeOffset]::Now - $tl.LastUpdatedTime).TotalMilliseconds }
		    Say ("OK`t$status`t$(Clean $p.Title)`t$(Clean $p.Artist)`t$([long]$pos)`t$([long]$tl.EndTime.TotalMilliseconds)`t$art")
		  } catch { $mgr = $null; Say 'ERR' }
		}
		if ($art) { Remove-Item -LiteralPath $art -ErrorAction SilentlyContinue }
		Remove-Item -LiteralPath $dir -ErrorAction SilentlyContinue
		""";

	/** Titles of Spotify's windows; empty when Spotify is not open, {@code [""]} when open without a titled window. */
	static List<String> titles() {
		Set<Long> spotify = spotifyPids();
		if (spotify.isEmpty()) return List.of();
		List<String> out = new ArrayList<>();
		User32.INSTANCE.EnumWindows((WinDef.HWND hwnd, com.sun.jna.Pointer data) -> {
			IntByReference pid = new IntByReference();
			User32.INSTANCE.GetWindowThreadProcessId(hwnd, pid);
			if (spotify.contains((long) pid.getValue())) {
				int len = User32.INSTANCE.GetWindowTextLength(hwnd);
				if (len > 0) {
					char[] buf = new char[len + 1];
					User32.INSTANCE.GetWindowText(hwnd, buf, buf.length);
					out.add(Native.toString(buf));
				}
			}
			return true;
		}, null);
		return out.isEmpty() ? List.of("") : out;
	}

	/** Spotify's process ids, looked up again when one has closed or, while it is not open, every few seconds. */
	private static Set<Long> spotifyPids() {
		boolean alive = !pids.isEmpty() && pids.stream().allMatch(p -> ProcessHandle.of(p).map(ProcessHandle::isAlive).orElse(false));
		long now = System.currentTimeMillis();
		if (alive || (pids.isEmpty() && now - lastScan < RESCAN_MS)) return pids;
		lastScan = now;
		Set<Long> found = new HashSet<>();
		ProcessHandle.allProcesses().forEach(p -> {
			String cmd = p.info().command().orElse("").toLowerCase(Locale.ROOT);
			if (cmd.endsWith("\\spotify.exe")) found.add(p.pid());
		});
		pids = Set.copyOf(found);
		return pids;
	}
}
