package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Copies a PNG to the system clipboard as an image. The game runs without desktop AWT, so this asks the operating
 * system: PowerShell on Windows, osascript on macOS, wl-copy or xclip on Linux. The file path is passed as an
 * argument or environment value, never pasted into a command string.
 */
public final class ScreenshotClipboard {
	private ScreenshotClipboard() {}

	public static CompletableFuture<Boolean> copy(Path file) {
		return CompletableFuture.supplyAsync(() -> {
			String abs = file.toAbsolutePath().toString();
			return switch (Util.getPlatform()) {
				case WINDOWS -> run(List.of("powershell", "-NoProfile", "-NonInteractive", "-STA", "-Command",
					"Add-Type -AssemblyName System.Windows.Forms,System.Drawing; "
						+ "$img = [System.Drawing.Image]::FromFile($env:SV_IMAGE); [System.Windows.Forms.Clipboard]::SetImage($img); $img.Dispose()"), abs);
				case OSX -> run(List.of("osascript", "-e", "on run argv", "-e",
					"set the clipboard to (read (POSIX file (item 1 of argv)) as «class PNGf»)", "-e", "end run", abs), abs);
				default -> run(List.of("sh", "-c", "wl-copy --type image/png < \"$SV_IMAGE\" || xclip -selection clipboard -t image/png -i \"$SV_IMAGE\""), abs);
			};
		});
	}

	private static boolean run(List<String> command, String image) {
		try {
			ProcessBuilder pb = new ProcessBuilder(command).redirectErrorStream(true);
			pb.environment().put("SV_IMAGE", image);
			Process p = pb.start();
			p.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
			if (!p.waitFor(15, TimeUnit.SECONDS)) {
				p.destroyForcibly();
				return false;
			}
			return p.exitValue() == 0;
		} catch (Exception e) {
			SkyVisualsClient.LOGGER.warn("Copying the screenshot to the clipboard failed on {}", System.getProperty("os.name", "").toLowerCase(Locale.ROOT), e);
			return false;
		}
	}
}
