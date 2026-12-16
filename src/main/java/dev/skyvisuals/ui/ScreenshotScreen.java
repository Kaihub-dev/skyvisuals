package dev.skyvisuals.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.GpuImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

/**
 * In-game screenshot gallery: thumbnails of {@code .minecraft/screenshots}, newest first. Click one to view it, then copy
 * it to the clipboard, open it, or delete it (asks twice). Images load in the background and are freed when closed.
 */
public final class ScreenshotScreen extends Screen {
	private static final int THUMB_W = 128;
	private static final int THUMB_H = 72;
	private static final int GAP = 8;
	private static final int TOP = 30;
	private final @Nullable Screen parent;
	private final List<Shot> shots = new ArrayList<>();
	private final ExecutorService loader = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Sky Visuals screenshots");
		t.setDaemon(true);
		return t;
	});
	private final List<Identifier> textures = new ArrayList<>();
	private int scroll;
	private int viewing = -1;
	private boolean confirmDelete;
	private String status = "";
	private long statusAt;
	private static int counter;

	private static final class Shot {
		final Path path;
		volatile BufferedImage thumb;
		volatile boolean requested;
		volatile boolean failed;
		Identifier thumbId;
		int tw;
		int th;
		volatile BufferedImage full;
		Identifier fullId;
		int fw;
		int fh;

		Shot(Path path) {
			this.path = path;
		}
	}

	public ScreenshotScreen(@Nullable Screen parent) {
		super(Component.literal("Screenshots"));
		this.parent = parent;
	}

	public static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
	}

	@Override
	protected void init() {
		if (shots.isEmpty()) {
			try (Stream<Path> files = Files.list(folder())) {
				files.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
					.sorted(Comparator.comparing((Path p) -> p.toFile().lastModified()).reversed())
					.forEach(p -> shots.add(new Shot(p)));
			} catch (IOException ignored) {
				// No screenshots folder yet: the gallery is empty.
			}
		}
		rebuild();
	}

	private void rebuild() {
		clearWidgets();
		if (viewing < 0) {
			addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> openFolder()).bounds(width - 96, 6, 90, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width - 192, 6, 90, 18).build());
			return;
		}
		int y = height - 26;
		int bw = 80;
		int x = width / 2 - (bw * 4 + 12) / 2;
		addRenderableWidget(Button.builder(Component.literal("Copy image"), b -> copy()).bounds(x, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Open"), b -> Util.getPlatform().openPath(shots.get(viewing).path)).bounds(x + bw + 4, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal(confirmDelete ? "Click to confirm" : "Delete"), b -> delete())
			.bounds(x + (bw + 4) * 2, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> view(-1)).bounds(x + (bw + 4) * 3, y, bw, 20).build());
	}

	private void openFolder() {
		try {
			Files.createDirectories(folder());
		} catch (IOException ignored) {
			// openPath shows the error itself.
		}
		Util.getPlatform().openPath(folder());
	}

	private void view(int index) {
		viewing = index;
		confirmDelete = false;
		rebuild();
	}

	private void say(String text) {
		status = text;
		statusAt = Util.getMillis();
	}

	private void copy() {
		Path p = shots.get(viewing).path;
		say("Copying...");
		ScreenshotClipboard.copy(p).thenAccept(ok -> Minecraft.getInstance().execute(() ->
			say(ok ? "Copied to clipboard" : "Could not copy on this system (use Open)")));
	}

	private void delete() {
		if (!confirmDelete) {
			confirmDelete = true;
			rebuild();
			return;
		}
		Shot s = shots.get(viewing);
		try {
			Files.deleteIfExists(s.path);
			release(s.thumbId);
			release(s.fullId);
			shots.remove(viewing);
			say("Deleted " + s.path.getFileName());
			view(shots.isEmpty() ? -1 : Math.min(viewing, shots.size() - 1));
		} catch (IOException e) {
			say("Could not delete: " + e.getMessage());
		}
	}

	private void release(@Nullable Identifier id) {
		if (id != null) {
			Minecraft.getInstance().getTextureManager().release(id);
			textures.remove(id);
		}
	}

	/** Decodes in the background; full images are limited to 1920 px on the long side. */
	private void request(Shot s, boolean full) {
		if (full ? s.full != null || s.fullId != null : s.requested) return;
		if (!full) s.requested = true;
		loader.submit(() -> {
			try {
				BufferedImage img = ImageIO.read(s.path.toFile());
				if (img == null) throw new IOException("not an image");
				if (full) s.full = scale(img, 1920);
				else s.thumb = scale(img, THUMB_W * 2);
			} catch (Exception e) {
				s.failed = true;
			}
		});
	}

	private static BufferedImage scale(BufferedImage img, int maxSide) {
		float k = Math.min(1, maxSide / (float) Math.max(img.getWidth(), img.getHeight()));
		int w = Math.max(1, Math.round(img.getWidth() * k));
		int h = Math.max(1, Math.round(img.getHeight() * k));
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		var gfx = out.createGraphics();
		gfx.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		gfx.drawImage(img, 0, 0, w, h, null);
		gfx.dispose();
		return out;
	}

	private Identifier upload(BufferedImage img) {
		NativeImage n = new NativeImage(img.getWidth(), img.getHeight(), false);
		for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) n.setPixel(x, y, img.getRGB(x, y));
		Identifier id = SkyVisualsClient.id("screenshot/" + counter++);
		Minecraft.getInstance().getTextureManager().register(id, new GpuImage("Sky Visuals screenshot", n));
		textures.add(id);
		return id;
	}

	private int columns() {
		return Math.max(1, (width - GAP) / (THUMB_W + GAP));
	}

	private int left() {
		return (width - (columns() * (THUMB_W + GAP) - GAP)) / 2;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0xE0101014);
		if (viewing >= 0) renderViewer(g);
		else renderGrid(g, mouseX, mouseY);
		if (!status.isEmpty() && Util.getMillis() - statusAt < 3000) {
			int w = font.width(status) + 12;
			Draw.panel(g, (width - w) / 2f, height - 46, w, 14, 5, Draw.PANEL_SOLID, Draw.BORDER);
			g.text(font, status, (width - w) / 2 + 6, height - 43, Draw.TEXT, false);
		}
		super.extractRenderState(g, mouseX, mouseY, delta);
	}

	private void renderGrid(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, "Screenshots (" + shots.size() + ")", 10, 11, Draw.TEXT, true);
		if (shots.isEmpty()) {
			g.text(font, "No screenshots yet. Press F2 in game to take one.", 10, TOP + 10, Draw.TEXT_DIM, false);
			return;
		}
		int cols = columns();
		int left = left();
		g.enableScissor(0, TOP - 2, width, height);
		for (int i = 0; i < shots.size(); i++) {
			int x = left + (i % cols) * (THUMB_W + GAP);
			int y = TOP + (i / cols) * (THUMB_H + GAP + 10) - scroll;
			if (y + THUMB_H < 0 || y > height) continue;
			Shot s = shots.get(i);
			request(s, false);
			if (s.thumbId == null && s.thumb != null) {
				s.tw = s.thumb.getWidth();
				s.th = s.thumb.getHeight();
				s.thumbId = upload(s.thumb);
				s.thumb = null;
			}
			boolean hover = mouseX >= x && mouseX < x + THUMB_W && mouseY >= y && mouseY < y + THUMB_H;
			Draw.panel(g, x - 2, y - 2, THUMB_W + 4, THUMB_H + 4, 4, hover ? Draw.ACCENT | 0xFF000000 : Draw.PANEL, Draw.BORDER);
			if (s.thumbId != null) fit(g, s.thumbId, s.tw, s.th, x, y, THUMB_W, THUMB_H);
			else g.text(font, s.failed ? "Can't read" : "Loading...", x + 6, y + THUMB_H / 2 - 4, Draw.TEXT_DIM, false);
			String name = font.plainSubstrByWidth(s.path.getFileName().toString().replace(".png", ""), THUMB_W);
			g.text(font, name, x, y + THUMB_H + 3, Draw.TEXT_DIM, false);
		}
		g.disableScissor();
	}

	private void renderViewer(GuiGraphicsExtractor g) {
		Shot s = shots.get(viewing);
		request(s, true);
		if (s.fullId == null && s.full != null) {
			s.fw = s.full.getWidth();
			s.fh = s.full.getHeight();
			s.fullId = upload(s.full);
			s.full = null;
		}
		g.text(font, s.path.getFileName().toString() + "   (" + (viewing + 1) + "/" + shots.size() + ", arrows to browse)", 10, 11, Draw.TEXT, true);
		if (s.fullId != null) fit(g, s.fullId, s.fw, s.fh, 10, TOP, width - 20, height - TOP - 34);
		else if (s.thumbId != null) fit(g, s.thumbId, s.tw, s.th, 10, TOP, width - 20, height - TOP - 34);
	}

	/** Draws a texture scaled to fit the box, centered, keeping its aspect ratio. */
	private static void fit(GuiGraphicsExtractor g, Identifier id, int tw, int th, int x, int y, int w, int h) {
		float k = Math.min(w / (float) tw, h / (float) th);
		int dw = Math.max(1, Math.round(tw * k));
		int dh = Math.max(1, Math.round(th * k));
		g.blit(RenderPipelines.GUI_TEXTURED, id, x + (w - dw) / 2, y + (h - dh) / 2, 0, 0, dw, dh, tw, th, tw, th);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (viewing >= 0 || event.button() != 0) return false;
		int cols = columns();
		int left = left();
		for (int i = 0; i < shots.size(); i++) {
			int x = left + (i % cols) * (THUMB_W + GAP);
			int y = TOP + (i / cols) * (THUMB_H + GAP + 10) - scroll;
			if (event.x() >= x && event.x() < x + THUMB_W && event.y() >= y && event.y() < y + THUMB_H && y >= TOP - 2) {
				view(i);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (viewing >= 0) {
			if (scrollY != 0) view(Math.floorMod(viewing + (scrollY < 0 ? 1 : -1), shots.size()));
			return true;
		}
		int rows = (shots.size() + columns() - 1) / columns();
		int max = Math.max(0, rows * (THUMB_H + GAP + 10) - (height - TOP));
		scroll = Math.max(0, Math.min(max, scroll - (int) Math.round(scrollY * 30)));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (viewing >= 0 && !shots.isEmpty()) {
			if (event.key() == GLFW.GLFW_KEY_RIGHT) {
				view((viewing + 1) % shots.size());
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_LEFT) {
				view(Math.floorMod(viewing - 1, shots.size()));
				return true;
			}
			if (event.isEscape()) {
				view(-1);
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		loader.shutdownNow();
		for (Identifier id : List.copyOf(textures)) Minecraft.getInstance().getTextureManager().release(id);
		textures.clear();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
