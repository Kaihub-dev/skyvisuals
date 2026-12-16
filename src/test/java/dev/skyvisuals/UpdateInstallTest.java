package dev.skyvisuals;

import dev.skyvisuals.update.PendingUpdates;
import dev.skyvisuals.ui.QuickJoin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class UpdateInstallTest {
	private static Path touch(Path dir, String name) throws IOException {
		return Files.writeString(dir.resolve(name), name);
	}

	private static String names(Path dir) throws IOException {
		try (Stream<Path> files = Files.list(dir)) {
			return String.join(",", files.map(p -> p.getFileName().toString()).sorted().toList());
		}
	}

	@Test
	void pendingFileNames() {
		assertEquals("1.0.45", PendingUpdates.versionOf("skyvisuals-1.0.45.jar.pending"));
		assertNull(PendingUpdates.versionOf("skyvisuals-1.0.45.jar"));
		assertNull(PendingUpdates.versionOf("skyvisuals-1.0.45.jar.pending.part"));
		assertEquals("skyvisuals-1.0.45.jar.pending", PendingUpdates.fileName("1.0.45"));
	}

	@Test
	void tidyKeepsOnlyTheNewestUsefulDownload(@TempDir Path dir) throws IOException {
		touch(dir, "skyvisuals-1.0.41.jar");
		touch(dir, "skyvisuals-1.0.42.jar.pending");
		touch(dir, "skyvisuals-1.0.45.jar.pending");
		touch(dir, "skyvisuals-1.0.9.jar.pending");
		touch(dir, "skyvisuals-1.0.46.jar.pending.part");
		touch(dir, "skyvisuals-1.0.40.jar.old");
		touch(dir, "othermod-1.0.jar");
		Path left = PendingUpdates.tidy(dir, "1.0.41");
		assertEquals(dir.resolve("skyvisuals-1.0.45.jar.pending"), left, "1.0.45 > 1.0.42 > 1.0.9 (numeric)");
		assertEquals("othermod-1.0.jar,skyvisuals-1.0.41.jar,skyvisuals-1.0.45.jar.pending", names(dir));
	}

	@Test
	void tidyDropsDownloadsThatAreNotNewer(@TempDir Path dir) throws IOException {
		touch(dir, "skyvisuals-1.0.45.jar");
		touch(dir, "skyvisuals-1.0.45.jar.pending");
		assertNull(PendingUpdates.tidy(dir, "1.0.45"));
		assertEquals("skyvisuals-1.0.45.jar", names(dir));
	}

	@Test
	void quickJoinAddressesCompareLoosely() {
		assertEquals("mc.hypixel.net", QuickJoin.normalize(" MC.Hypixel.net:25565 "));
		assertEquals("mc.hypixel.net", QuickJoin.normalize("mc.hypixel.net."));
		assertEquals("play.example.com:25566", QuickJoin.normalize("play.example.com:25566"));
		assertEquals("", QuickJoin.normalize(null));
	}

	private static String script(Path dir, Path own, int attempts) throws Exception {
		Class<?> updater = Class.forName("dev.skyvisuals.update.Updater");
		Method m = updater.getDeclaredMethod("windowsScript", long.class, Path.class, Path.class, int.class);
		m.setAccessible(true);
		// A process id that has already ended: the helper starts right away.
		Process done = new ProcessBuilder("cmd.exe", "/c", "exit").start();
		done.waitFor(10, TimeUnit.SECONDS);
		return (String) m.invoke(null, done.pid(), dir, own, attempts);
	}

	private static void runHelper(String script) throws Exception {
		String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
		Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
			.redirectErrorStream(true).start();
		String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertTrue(p.waitFor(60, TimeUnit.SECONDS), "helper finished");
		assertEquals("", out.strip(), "helper prints nothing");
	}

	@Test
	@EnabledOnOs(OS.WINDOWS)
	void windowsHelperInstallsTheNewestDownload(@TempDir Path dir) throws Exception {
		Path own = touch(dir, "skyvisuals-1.0.41.jar");
		touch(dir, "skyvisuals-1.0.42.jar"); // a stray second copy must not stay installed next to the update
		touch(dir, "skyvisuals-1.0.9.jar.pending");
		touch(dir, "skyvisuals-1.0.45.jar.pending");
		touch(dir, "othermod-1.0.jar");
		runHelper(script(dir, own, 4));
		assertEquals("othermod-1.0.jar,skyvisuals-1.0.45.jar,skyvisuals-1.0.9.jar.pending", names(dir));
		assertEquals("skyvisuals-1.0.45.jar.pending", Files.readString(dir.resolve("skyvisuals-1.0.45.jar")));
	}

	@Test
	@EnabledOnOs(OS.WINDOWS)
	void windowsHelperRecognizesItsOwnJarUnderAnotherSpelling(@TempDir Path dir) throws Exception {
		// The game may name the mods folder differently than a listing does (8.3 short names, junctions, casing).
		Path real = dir.resolve("mods");
		Files.createDirectories(real.resolve("x"));
		touch(real, "skyvisuals-1.0.41.jar");
		touch(real, "skyvisuals-1.0.45.jar.pending");
		Path own = real.resolve("x").resolve("..").resolve("SKYVISUALS-1.0.41.JAR");
		runHelper(script(real, own, 2));
		assertEquals("skyvisuals-1.0.45.jar,x", names(real));
	}

	@Test
	@EnabledOnOs(OS.WINDOWS)
	void windowsHelperChangesNothingWhileTheJarIsInUse(@TempDir Path dir) throws Exception {
		Path own = touch(dir, "skyvisuals-1.0.41.jar");
		touch(dir, "skyvisuals-1.0.40.jar");
		touch(dir, "skyvisuals-1.0.45.jar.pending");
		String before = names(dir);
		// Like a game that was started again right away: the jar is open and cannot be moved.
		try (RandomAccessFile lock = new RandomAccessFile(own.toFile(), "r")) {
			runHelper(script(dir, own, 2));
		}
		assertEquals(before, names(dir), "every jar is put back, the download stays for the next close");
	}
}
