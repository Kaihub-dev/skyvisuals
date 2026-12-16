package dev.skyvisuals.hud;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The dancing CaseOh on the HUD: a looping animation from the transparent PNG frames bundled in the mod
 * ({@code assets/skyvisuals/textures/caseoh/}). Toggle, size and speed in HUD settings; position in the HUD editor.
 */
public final class CaseohOverlay {
	/** Drawn height at size 1, in GUI pixels. */
	public static final int BASE_HEIGHT = 100;
	private static List<Identifier> frames;
	private static int frameW = 1;
	private static int frameH = 1;

	private CaseohOverlay() {}

	private static SkyVisualsConfig.Hud cfg() {
		return SkyVisualsClient.cfg().hud;
	}

	/** Drawn size {w, h} at the configured scale. */
	public static int[] size() {
		frames();
		int h = Math.round(BASE_HEIGHT * cfg().caseohScale);
		return new int[] {Math.max(1, Math.round(h * frameW / (float) frameH)), h};
	}

	/** Frame index for a time in ms. Pure (unit-tested). */
	public static int frameAt(long millis, float fps, int count) {
		if (count <= 0) return 0;
		return (int) ((long) (millis * fps / 1000.0) % count);
	}

	/** Bundled frames, sorted by name; found once from the resource manager. */
	static List<Identifier> frames() {
		if (frames != null) return frames;
		Minecraft mc = Minecraft.getInstance();
		Map<Identifier, Resource> found = mc.getResourceManager().listResources("textures/caseoh",
			id -> id.getNamespace().equals(SkyVisualsClient.MOD_ID) && id.getPath().endsWith(".png"));
		List<Identifier> ids = new ArrayList<>(found.keySet());
		ids.sort(java.util.Comparator.comparing(Identifier::getPath));
		if (!ids.isEmpty()) {
			try (InputStream in = found.get(ids.getFirst()).open(); NativeImage first = NativeImage.read(in)) {
				frameW = first.getWidth();
				frameH = first.getHeight();
			} catch (Exception e) {
				SkyVisualsClient.LOGGER.warn("CaseOh frames could not be read", e);
				ids.clear();
			}
		}
		frames = ids;
		return frames;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		SkyVisualsConfig.Hud hud = cfg();
		if (!hud.caseoh || mc.getDebugOverlay().showDebugScreen()) return;
		List<Identifier> list = frames();
		if (list.isEmpty()) return;
		int[] size = size();
		int x = g.guiWidth() - size[0] - 4;
		int y = g.guiHeight() - size[1] - 24;
		Identifier frame = list.get(frameAt(Util.getMillis(), hud.caseohFps, list.size()));
		g.blit(RenderPipelines.GUI_TEXTURED, frame, x, y, 0f, 0f, size[0], size[1], frameW, frameH, frameW, frameH);
	}

	public static int frameCount() {
		return frames().size();
	}
}
