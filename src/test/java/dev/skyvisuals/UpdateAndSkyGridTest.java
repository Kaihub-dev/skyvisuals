package dev.skyvisuals;

import dev.skyvisuals.config.SkyVisualsConfig.ImageLayout;
import dev.skyvisuals.sky.SkyboxSelector;
import dev.skyvisuals.update.UpdateManifest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class UpdateAndSkyGridTest {
	private static final String SHA = "a".repeat(64);

	@Test
	void gridDetectedByAspectRatio() {
		assertTrue(SkyboxSelector.isGrid(ImageLayout.AUTO, 3072, 2048));
		assertTrue(SkyboxSelector.isGrid(ImageLayout.AUTO, 288, 194), "small rounding still counts as 3:2");
		assertFalse(SkyboxSelector.isGrid(ImageLayout.AUTO, 4096, 2048), "2:1 is a panorama");
		assertTrue(SkyboxSelector.isGrid(ImageLayout.GRID_3X2, 4096, 2048), "forced layout wins");
		assertFalse(SkyboxSelector.isGrid(ImageLayout.PANORAMA, 3072, 2048));
	}

	@Test
	void versionsCompareNumerically() {
		assertTrue(UpdateManifest.compareVersions("1.0.10", "1.0.9") > 0);
		assertTrue(UpdateManifest.compareVersions("1.1", "1.0.9") > 0);
		assertEquals(0, UpdateManifest.compareVersions("1.0.9", "1.0.9"));
		assertTrue(UpdateManifest.compareVersions("1.0.8", "1.0.9") < 0);
	}

	@Test
	void manifestParsingAndChecks() {
		UpdateManifest m = UpdateManifest.parse("{\"version\":\"1.0.10\",\"minecraft\":\"26.1.2\",\"url\":\"https://example.com/s.jar\",\"sha256\":\"" + SHA + "\"}");
		assertTrue(m.isUpdateFor("1.0.9", "26.1.2"));
		assertFalse(m.isUpdateFor("1.0.10", "26.1.2"), "same version is not an update");
		assertFalse(m.isUpdateFor("1.0.9", "26.2"), "other Minecraft version");
		assertThrows(IllegalArgumentException.class, () -> UpdateManifest.parse(
			"{\"version\":\"1.0.10\",\"url\":\"http://example.com/s.jar\",\"sha256\":\"" + SHA + "\"}"), "plain http is refused");
		assertThrows(IllegalArgumentException.class, () -> UpdateManifest.parse(
			"{\"version\":\"1.0.10\",\"url\":\"https://example.com/s.jar\",\"sha256\":\"abc\"}"), "hash must be complete");
		assertThrows(IllegalArgumentException.class, () -> UpdateManifest.parse("{\"url\":\"https://e.com/a.jar\",\"sha256\":\"" + SHA + "\"}"));
	}

	private static Path jar(Path dir, String id, String version) throws IOException {
		Path p = dir.resolve(id + "-" + version + ".jar");
		try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(p))) {
			zip.putNextEntry(new ZipEntry("fabric.mod.json"));
			OutputStream out = zip;
			out.write(("{\"id\":\"" + id + "\",\"version\":\"" + version + "\"}").getBytes(StandardCharsets.UTF_8));
			zip.closeEntry();
		}
		return p;
	}

	@Test
	void downloadedJarIsVerified(@TempDir Path dir) throws IOException {
		Path good = jar(dir, "skyvisuals", "1.0.10");
		String sha = UpdateManifest.sha256(good);
		UpdateManifest m = new UpdateManifest("1.0.10", "26.1.2", java.net.URI.create("https://e.com/a.jar"), sha);
		assertNull(m.verify(good));
		assertNotNull(new UpdateManifest("1.0.10", "", m.url(), SHA).verify(good), "wrong hash is rejected");
		Path other = jar(dir, "othermod", "1.0.10");
		assertEquals("jar is not Sky Visuals", new UpdateManifest("1.0.10", "", m.url(), UpdateManifest.sha256(other)).verify(other));
		Path old = jar(dir, "skyvisuals", "1.0.3");
		assertNotNull(new UpdateManifest("1.0.10", "", m.url(), UpdateManifest.sha256(old)).verify(old), "version inside the jar must match");
	}

	@Test
	void caseohFrameLoop() {
		assertEquals(0, dev.skyvisuals.hud.CaseohOverlay.frameAt(0, 12, 144));
		assertEquals(12, dev.skyvisuals.hud.CaseohOverlay.frameAt(1000, 12, 144));
		assertEquals(0, dev.skyvisuals.hud.CaseohOverlay.frameAt(12_000, 12, 144), "loops after 144 frames");
		assertEquals(0, dev.skyvisuals.hud.CaseohOverlay.frameAt(500, 12, 0));
		assertFalse(new dev.skyvisuals.config.SkyVisualsConfig().hud.caseoh, "off by default");
	}
}
