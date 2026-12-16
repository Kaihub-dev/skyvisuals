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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Auto update. At startup the published update.json is fetched (https only). When it offers a newer version for this
 * Minecraft version, the jar is downloaded next to the current one as {@code .jar.pending} (Fabric ignores that
 * name), checked (SHA-256 from update.json, mod id and version inside the jar), and swapped in when the game closes:
 * a loaded jar cannot be replaced while the game runs on Windows, so a small helper process waits for the game to
 * exit, deletes the old jar and renames the new one. Nothing is installed when any check fails.
 */
public final class Updater {
	private static final long MAX_JAR_BYTES = 32L * 1024 * 1024;
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
		.connectTimeout(Duration.ofSeconds(10)).build();
	/** Last status, shown on the About page. */
	public static volatile String status = "Not checked";
	private static volatile boolean swapScheduled;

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
			if (Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) return p;
		}
		return null;
	}

	public static void checkOnStartup() {
		SkyVisualsConfig.Updates cfg = SkyVisualsClient.cfg().updates;
		if (!cfg.enabled) {
			status = "Off";
			return;
		}
		check(false);
	}

	/** Runs in the background; {@code manual} only changes the messages. */
	public static void check(boolean manual) {
		String url = manifestUrl();
		Path jar = ownJar();
		if (url.isEmpty()) {
			status = "No update address set";
			return;
		}
		if (jar == null) {
			status = "Development run: updates are only installed from a jar";
			return;
		}
		status = "Checking...";
		CompletableFuture.runAsync(() -> {
			try {
				URI uri = URI.create(url);
				if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalStateException("update address must be https");
				HttpResponse<String> res = HTTP.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
					.header("User-Agent", "SkyVisuals-Updater").GET().build(), HttpResponse.BodyHandlers.ofString());
				if (res.statusCode() / 100 != 2) throw new IllegalStateException("HTTP " + res.statusCode() + " for update.json");
				UpdateManifest m = UpdateManifest.parse(res.body());
				String current = SkyVisualsClient.version();
				if (!m.isUpdateFor(current, SharedConstants.getCurrentVersion().name())) {
					status = "Up to date (" + current + ")";
					if (manual) notify("Sky Visuals is up to date", current);
					return;
				}
				Path pending = jar.resolveSibling("skyvisuals-" + m.version() + ".jar.pending");
				Path part = pending.resolveSibling(pending.getFileName() + ".part");
				download(m, part);
				String problem = m.verify(part);
				if (problem != null) {
					Files.deleteIfExists(part);
					throw new IllegalStateException("downloaded update rejected: " + problem);
				}
				// Only a verified jar ever gets the .pending name that the swap installs.
				Files.move(part, pending, StandardCopyOption.REPLACE_EXISTING);
				if (!SkyVisualsClient.cfg().updates.autoInstall) {
					status = m.version() + " downloaded, install is off";
					notify("Sky Visuals " + m.version() + " is available", "Auto install is off (Sky Visuals > About)");
					return;
				}
				scheduleSwap(jar, pending, jar.resolveSibling("skyvisuals-" + m.version() + ".jar"));
				status = m.version() + " ready, installs when you close the game";
				notify("Sky Visuals " + m.version() + " downloaded", "It is installed when you close the game");
			} catch (Exception e) {
				status = "Update check failed: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
				SkyVisualsClient.LOGGER.warn("Sky Visuals update check failed", e);
				if (manual) notify("Sky Visuals update failed", status);
			}
		});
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

	/** At JVM exit: replace {@code oldJar} with {@code pending} renamed to {@code finalJar}. */
	private static synchronized void scheduleSwap(Path oldJar, Path pending, Path finalJar) {
		if (swapScheduled) return;
		swapScheduled = true;
		Runtime.getRuntime().addShutdownHook(new Thread(() -> swap(oldJar, pending, finalJar), "Sky Visuals updater"));
	}

	private static void swap(Path oldJar, Path pending, Path finalJar) {
		boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
		try {
			if (!windows) {
				// Unix allows removing an open file: swap right away.
				Files.deleteIfExists(oldJar);
				Files.move(pending, finalJar, StandardCopyOption.REPLACE_EXISTING);
				return;
			}
			String script = "$old=" + ps(oldJar) + "; $new=" + ps(pending) + "; $dst=" + ps(finalJar) + "; "
				+ "for ($i = 0; $i -lt 240; $i++) { try { Remove-Item -LiteralPath $old -ErrorAction Stop; break } "
				+ "catch { Start-Sleep -Milliseconds 500 } }; "
				+ "if (-not (Test-Path -LiteralPath $old)) { Move-Item -LiteralPath $new -Destination $dst -Force }";
			new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", script)
				.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		} catch (IOException e) {
			// The .pending file stays; the next start schedules the swap again.
		}
	}

	/** A PowerShell single-quoted literal. */
	static String ps(Path p) {
		return "'" + p.toAbsolutePath().toString().replace("'", "''") + "'";
	}

	/** At startup: a download from a previous run that was not swapped in yet is scheduled again. */
	public static void resumePending() {
		Path jar = ownJar();
		if (jar == null || !SkyVisualsClient.cfg().updates.autoInstall) return;
		try (var files = Files.list(jar.getParent())) {
			files.filter(p -> p.getFileName().toString().matches("skyvisuals-[\\d.]+\\.jar\\.pending")).findFirst().ifPresent(p -> {
				String name = p.getFileName().toString();
				String version = name.substring("skyvisuals-".length(), name.length() - ".jar.pending".length());
				if (UpdateManifest.compareVersions(version, SkyVisualsClient.version()) > 0) {
					scheduleSwap(jar, p, jar.resolveSibling("skyvisuals-" + version + ".jar"));
					status = version + " ready, installs when you close the game";
				} else {
					try {
						Files.deleteIfExists(p);
					} catch (IOException ignored) {
					}
				}
			});
		} catch (IOException ignored) {
		}
	}

	private static void notify(String title, String body) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> SystemToast.addOrUpdate(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
			Component.literal(title), Component.literal(body)));
	}
}
