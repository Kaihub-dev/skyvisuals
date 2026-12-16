package dev.skyvisuals.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.ui.ScreenshotClipboard;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Hover an item in a menu and press the copy key: its tooltip is copied to the clipboard as a picture, ready to paste
 * into Discord. The picture is cut from the last drawn frame, so it looks exactly like the tooltip on screen.
 * <p>
 * The tooltip's place is recorded when Minecraft draws its background (TooltipRenderUtilMixin).
 */
public final class TooltipCopy {
	/** Frame border plus padding around the tooltip's text area, in GUI pixels. */
	private static final int EDGE = 4;

	public static KeyMapping key;
	/** Last tooltip drawn, in GUI pixels: x, y, width, height; and when. */
	private static float tx, ty, tw, th;
	private static long drawnAt;
	private static long noteAt;
	private static String note = "";

	private TooltipCopy() {}

	public static void register(KeyMapping.Category category) {
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyvisuals.copy_tooltip", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				if (!SkyVisualsClient.cfg().skyblock.tooltipCopy || ItemRenames.editing() || !key.matches(event)) return true;
				Slot slot = SlotLocks.hovered(s);
				if (slot == null || !slot.hasItem()) return true;
				copy(mc);
				return false;
			});
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> renderNote(g, mc));
		});
	}

	/** Called for each tooltip background with its text area; the corners are mapped through the current transform. */
	public static void recordBounds(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Vector2f a = g.pose().transformPosition(new Vector2f(x - EDGE, y - EDGE));
		Vector2f b = g.pose().transformPosition(new Vector2f(x + w + EDGE, y + h + EDGE));
		tx = Math.min(a.x, b.x);
		ty = Math.min(a.y, b.y);
		tw = Math.abs(b.x - a.x);
		th = Math.abs(b.y - a.y);
		drawnAt = Util.getMillis();
	}

	/** The crop rectangle in framebuffer pixels {x, y, w, h}, clamped to the frame, or null when it is empty. */
	public static int[] crop(float x, float y, float w, float h, double scale, int frameW, int frameH) {
		int x0 = Math.max(0, (int) Math.floor(x * scale));
		int y0 = Math.max(0, (int) Math.floor(y * scale));
		int x1 = Math.min(frameW, (int) Math.ceil((x + w) * scale));
		int y1 = Math.min(frameH, (int) Math.ceil((y + h) * scale));
		return x1 - x0 < 2 || y1 - y0 < 2 ? null : new int[] {x0, y0, x1 - x0, y1 - y0};
	}

	private static void copy(Minecraft mc) {
		if (Util.getMillis() - drawnAt > 250) {
			show("Hover the item until its tooltip shows");
			return;
		}
		double scale = mc.getWindow().getGuiScale();
		float x = tx, y = ty, w = tw, h = th;
		Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), frame -> {
			int[] r = crop(x, y, w, h, scale, frame.getWidth(), frame.getHeight());
			if (r == null) {
				frame.close();
				mc.execute(() -> show("Could not find the tooltip"));
				return;
			}
			NativeImage cut = new NativeImage(r[2], r[3], false);
			for (int py = 0; py < r[3]; py++) {
				for (int px = 0; px < r[2]; px++) cut.setPixel(px, py, frame.getPixel(r[0] + px, r[1] + py));
			}
			frame.close();
			Util.ioPool().execute(() -> {
				try (cut) {
					Path file = Files.createTempFile("skyvisuals-tooltip", ".png");
					file.toFile().deleteOnExit();
					cut.writeToFile(file);
					ScreenshotClipboard.copy(file).thenAccept(ok -> mc.execute(() -> show(ok ? "Tooltip copied as a picture" : "Copying failed")));
				} catch (Exception e) {
					SkyVisualsClient.LOGGER.warn("Could not copy the tooltip picture", e);
					mc.execute(() -> show("Copying failed"));
				}
			});
		});
	}

	/** The last message shown (read by the client game test). */
	public static String note() {
		return note;
	}

	private static void show(String text) {
		note = text;
		noteAt = Util.getMillis();
	}

	private static void renderNote(GuiGraphicsExtractor g, Minecraft mc) {
		if (Util.getMillis() - noteAt > 1800) return;
		int w = mc.font.width(note) + 12;
		int x = (g.guiWidth() - w) / 2;
		Draw.panel(g, x, 6, w, 15, 5, Draw.PANEL, Draw.ACCENT_BRIGHT);
		g.text(mc.font, note, x + 6, 10, Draw.TEXT, false);
	}
}
