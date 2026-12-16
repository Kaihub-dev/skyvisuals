package dev.skyvisuals.update;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Auto update. The published update.json is fetched (https only) at startup and every few hours while the game runs.
 * When it offers a newer version for this Minecraft version, the jar is downloaded next to the current one as
 * {@code skyvisuals-<version>.jar.pending} (Fabric ignores that name) and checked (SHA-256 from update.json, mod id
 * and version inside the jar). Only the newest verified download is kept.
 * <p>
 * Installing: a loaded jar cannot be replaced while the game runs on Windows, so as soon as an update is waiting a
 * small hidden PowerShell helper is started that waits for this game process to end (also a crash or a kill from the
 * launcher), then moves every Sky Visuals jar aside, renames the newest pending download into place and deletes the
 * old jars. If a jar is still in use (the game was started again right away) nothing is changed and the next game
 * start arms the helper again. On Linux and macOS the swap runs when the game closes. Nothing is installed when any
 * check fails, and two versions are never installed side by side.
 */
public final class Updater {
	private static final long MAX_JAR_BYTES = 32L * 1024 * 1024;
	private static final long RECHECK_HOURS = 3;
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
		.connectTimeout(Duration.ofSeconds(10)).build();
	/** Last status, shown on the About page. */
	public static volatile String status = "Not checked";
	private static final AtomicBoolean CHECKING = new AtomicBoolean();
	private static volatile boolean installArmed;
	private static volatile boolean recheckStarted;

	private Updater() {}

	/** The manifest URL: the setting if filled, else the one built into the jar (gradle.properties update_manifest_url). */
	public static String manifestUrl() {
		String own = SkyVisualsClient.cfg().updates.manifestUrl.strip();
		if (!own.isEmpty()) return own;
		return FabricLoader.getInstance().getModContainer(SkyVisualsClient.MOD_ID)
			.map(c -> c.getMetadata().getCustomValue("skyvisuals:updateManifest"))
			.map(v -> v.getAsString().strip()).orElse("");
	}

	/** The jar this mod was loaded from, or null in a development run (classes folder). */
	static Path ownJar() {
		ModContainer c = FabricLoader.getInstance().getModContainer(SkyVisualsClient.MOD_ID).orElse(null);
		if (c == null) return null;
		for (Path p : c.getOrigin().getPaths()) {
			if (Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) return p.toAbsolutePath();
		}
		return null;
	}

	/**
	 * At startup, before the first check: cleans up after earlier runs (unfinished downloads, outdated downloads,
	 * leftover old jars) and arms the install of an update that was downloaded but not installed yet.
	 */
	public static void resumePending() {
		Path jar = ownJar();
		if (jar == null || jar.getParent() == null) return;
		Path pending = PendingUpdates.tidy(jar.getParent(), SkyVisualsClient.version());
		if (pending == null) return;
		String version = PendingUpdates.versionOf(pending.getFileName().toString());
		if (!SkyVisualsClient.cfg().updates.autoInstall) {
			status = version + " downloaded, install is off";
			return;
		}
		armInstall(jar);
		status = version + " ready, installs when you close the game";
	}

	public static void checkOnStartup() {
		SkyVisualsConfig.Updates cfg = SkyVisualsClient.cfg().updates;
		if (!cfg.enabled) {
			status = "Off";
			return;
		}
		check(false);
		startRechecks();
	}

	/** While the game runs: check again now and then, so a long session still picks up a new release. */
	private static synchronized void startRechecks() {
		if (recheckStarted) return;
		recheckStarted = true;
		ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "Sky Visuals update check");
			t.setDaemon(true);
			return t;
		});
		timer.scheduleAtFixedRate(() -> {
			if (SkyVisualsClient.cfg().updates.enabled) check(false);
		}, RECHECK_HOURS, RECHECK_HOURS, TimeUnit.HOURS);
	}

	/** Runs in the background; {@code manual} only changes the messages. */
	public static void check(boolean manual) {
		String url = manifestUrl();
		Path jar = ownJar();
		if (url.isEmpty()) {
			status = "No update address set";
			return;
		}
		if (jar == null || jar.getParent() == null) {
			status = "Development run: updates are only installed from a jar";
			return;
		}
		if (!CHECKING.compareAndSet(false, true)) {
			if (manual) notify("Sky Visuals", "Already checking for updates");
			return;
		}
		String before = status;
		status = "Checking...";
		CompletableFuture.runAsync(() -> {
			try {
				run(url, jar, manual);
			} catch (Exception e) {
				String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
				// A failed background re-check keeps "ready, installs when you close the game".
				status = !manual && before.contains("ready") ? before : "Update check failed: " + reason;
				SkyVisualsClient.LOGGER.warn("Sky Visuals update check failed: {}", reason);
				if (manual) notify("Sky Visuals update failed", reason);
			} finally {
				CHECKING.set(false);
			}
		});
	}

	private static void run(String url, Path jar, boolean manual) throws Exception {
		URI uri = URI.create(url);
		if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalStateException("update address must be https");
		HttpResponse<String> res = HTTP.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
			.header("User-Agent", "SkyVisuals-Updater").header("Cache-Control", "no-cache").GET().build(),
			HttpResponse.BodyHandlers.ofString());
		if (res.statusCode() / 100 != 2) throw new IllegalStateException("HTTP " + res.statusCode() + " for update.json");
		UpdateManifest m = UpdateManifest.parse(res.body());
		String current = SkyVisualsClient.version();
		if (!m.isUpdateFor(current, SharedConstants.getCurrentVersion().name())) {
			status = "Up to date (" + current + ")";
			if (manual) notify("Sky Visuals is up to date", current);
			return;
		}
		Path dir = jar.getParent();
		Path waiting = PendingUpdates.tidy(dir, current);
		String waitingVersion = waiting == null ? null : PendingUpdates.versionOf(waiting.getFileName().toString());
		boolean fresh = waitingVersion == null || UpdateManifest.compareVersions(m.version(), waitingVersion) > 0;
		if (fresh) {
			Path pending = dir.resolve(PendingUpdates.fileName(m.version()));
			Path part = dir.resolve(pending.getFileName() + ".part");
			try {
				download(m, part);
				String problem = m.verify(part);
				if (problem != null) throw new IllegalStateException("downloaded update rejected: " + problem);
				// Only a verified jar ever gets the .pending name that the install uses.
				Files.move(part, pending, StandardCopyOption.REPLACE_EXISTING);
			} finally {
				Files.deleteIfExists(part);
			}
			PendingUpdates.tidy(dir, current); // drops an older download that was waiting
			waitingVersion = m.version();
		}
		if (!SkyVisualsClient.cfg().updates.autoInstall) {
			status = waitingVersion + " downloaded, install is off";
			if (fresh || manual) notify("Sky Visuals " + waitingVersion + " is available", "Auto install is off (Sky Visuals > About)");
			return;
		}
		armInstall(jar);
		status = waitingVersion + " ready, installs when you close the game";
		if (fresh || manual) notify("Sky Visuals " + waitingVersion + " downloaded", "It is installed when you close the game");
	}

	private static void download(UpdateManifest m, Path target) throws IOException, InterruptedException {
		HttpResponse<InputStream> res = HTTP.send(HttpRequest.newBuilder(m.url()).timeout(Duration.ofMinutes(2))
			.header("User-Agent", "SkyVisuals-Updater").GET().build(), HttpResponse.BodyHandlers.ofInputStream());
		if (res.statusCode() / 100 != 2) throw new IOException("HTTP " + res.statusCode() + " for the jar");
		try (InputStream in = res.body()) {
			byte[] bytes = in.readNBytes((int) MAX_JAR_BYTES + 1);
			if (bytes.length > MAX_JAR_BYTES) throw new IOException("jar is larger than 32 MB");
			Files.write(target, bytes);
		}
	}

	/**
	 * Makes sure the newest pending download is installed once this game process has ended. Armed once per run: the
	 * helper picks the newest download when it runs, so a later, newer download needs no second helper.
	 */
	private static synchronized void armInstall(Path ownJar) {
		if (installArmed) return;
		installArmed = true;
		if (windows()) {
			try {
				String script = windowsScript(ProcessHandle.current().pid(), ownJar.getParent(), ownJar, 120);
				String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
				new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-EncodedCommand", encoded)
					.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
			} catch (IOException e) {
				installArmed = false; // the next check or start tries again
				SkyVisualsClient.LOGGER.warn("Sky Visuals could not start the update helper", e);
			}
		} else {
			Runtime.getRuntime().addShutdownHook(new Thread(() -> installUnix(ownJar), "Sky Visuals updater"));
		}
	}

	private static boolean windows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	}

	/** Linux and macOS allow removing an open file, so the swap can run while the game shuts down. */
	private static void installUnix(Path ownJar) {
		Path dir = ownJar.getParent();
		Path pending = PendingUpdates.newest(dir);
		if (pending == null) return;
		String version = PendingUpdates.versionOf(pending.getFileName().toString());
		Path target = dir.resolve("skyvisuals-" + version + ".jar");
		try (var files = Files.list(dir)) {
			for (Path p : files.toList()) {
				String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
				if (p.equals(ownJar) || (name.startsWith("skyvisuals") && name.endsWith(".jar"))) Files.deleteIfExists(p);
			}
			Files.deleteIfExists(ownJar);
			Files.move(pending, target, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException ignored) {
			// The .pending file stays; the next start arms the install again.
		}
	}

	/**
	 * The Windows helper: waits for process {@code pid}, then installs the newest {@code skyvisuals-*.jar.pending} in
	 * {@code dir}. Every Sky Visuals jar (and {@code ownJar}) is first renamed to {@code .old}; if one stays locked
	 * ({@code attempts} tries, half a second apart), or the final rename fails, every jar is put back and nothing changes.
	 */
	static String windowsScript(long pid, Path dir, Path ownJar, int attempts) {
		return String.join("\n",
			"$ErrorActionPreference = 'SilentlyContinue'",
			"$ProgressPreference = 'SilentlyContinue'",
			"$dir = " + ps(real(dir)),
			"$own = " + ps(real(ownJar)),
			"Wait-Process -Id " + pid,
			"Start-Sleep -Milliseconds 500",
			"$pending = Get-ChildItem -LiteralPath $dir -File | Where-Object { $_.Name -match '^skyvisuals-\\d+(\\.\\d+)*\\.jar\\.pending$' } |",
			"  Sort-Object { (($_.Name -replace '^skyvisuals-|\\.jar\\.pending$', '').Split('.') | ForEach-Object { $_.PadLeft(9, '0') }) -join '.' } -Descending |",
			"  Select-Object -First 1",
			"if (-not $pending) { exit }",
			"$version = $pending.Name -replace '^skyvisuals-|\\.jar\\.pending$', ''",
			"$target = Join-Path $dir ('skyvisuals-' + $version + '.jar')",
			"$old = @(Get-ChildItem -LiteralPath $dir -File | Where-Object { $_.Name -like 'skyvisuals*.jar' } | ForEach-Object { $_.FullName })",
			"if ((Test-Path -LiteralPath $own) -and ($old -notcontains $own)) { $old += $own }",
			"$moved = @()",
			"$locked = $false",
			"for ($i = 0; $i -lt " + attempts + "; $i++) {",
			"  $locked = $false",
			"  foreach ($f in $old) {",
			"    if ($moved -contains $f) { continue }",
			"    try { Move-Item -LiteralPath $f -Destination ($f + '.old') -Force -ErrorAction Stop; $moved += $f } catch { if (Test-Path -LiteralPath $f) { $locked = $true } }",
			"  }",
			"  if (-not $locked) { break }",
			"  Start-Sleep -Milliseconds 500",
			"}",
			"function Restore { foreach ($f in $moved) { Move-Item -LiteralPath ($f + '.old') -Destination $f -Force } }",
			"if ($locked) { Restore; exit }",
			"try { Move-Item -LiteralPath $pending.FullName -Destination $target -Force -ErrorAction Stop } catch { Restore; exit }",
			"foreach ($f in $moved) { Remove-Item -LiteralPath ($f + '.old') -Force }",
			"");
	}

	/**
	 * The real path: the same folder can be named in several ways (8.3 short names like {@code RUNNER~1}, junctions,
	 * other casing), and the helper must recognize its own jar among the files it lists.
	 */
	static Path real(Path p) {
		try {
			return p.toRealPath();
		} catch (IOException | RuntimeException e) {
			return p.toAbsolutePath();
		}
	}

	/** A PowerShell single-quoted literal. */
	static String ps(Path p) {
		return "'" + p.toAbsolutePath().toString().replace("'", "''") + "'";
	}

	private static void notify(String title, String body) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> SystemToast.addOrUpdate(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
			Component.literal(title), Component.literal(body)));
	}
}
