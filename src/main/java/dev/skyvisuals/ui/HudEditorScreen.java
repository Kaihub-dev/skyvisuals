package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.hud.HudLayout;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Drag HUD elements around. The real HUD keeps drawing behind this screen, so moves show live. Boxes snap to the
 * screen edges and center (hold Shift to place freely); arrow keys nudge the selected box, R or right-click resets it.
 */
public final class HudEditorScreen extends Screen {
	private static final int SNAP = 4;
	private final @Nullable Screen parent;
	private @Nullable HudLayout selected;
	private @Nullable HudLayout dragging;
	private double grabX;
	private double grabY;
	private int guideX = -1;
	private int guideY = -1;

	public HudEditorScreen(@Nullable Screen parent) {
		super(Component.literal("Edit HUD layout"));
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private int[] box(HudLayout e) {
		int[] b = e.base(width, height);
		return new int[] {b[0] + e.offsetX(), b[1] + e.offsetY(), b[2], b[3]};
	}

	private @Nullable HudLayout hit(double mx, double my) {
		HudLayout found = null;
		for (HudLayout e : HudLayout.values()) {
			if (!e.shown()) continue;
			int[] b = box(e);
			// later (smaller, more specific) boxes win
			if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) found = e;
		}
		return found;
	}

	private int[] doneButton() {
		return new int[] {width / 2 + 4, height / 2 - 10, 70, 20};
	}

	private int[] resetButton() {
		return new int[] {width / 2 - 74, height / 2 - 10, 70, 20};
	}

	private static boolean inside(int[] r, double x, double y) {
		return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		// keep the HUD visible behind the boxes
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		g.fill(0, 0, width, height, 0x40000000);
		if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, Draw.ACCENT_BRIGHT);
		if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, Draw.ACCENT_BRIGHT);
		HudLayout hover = hit(mouseX, mouseY);
		for (HudLayout e : HudLayout.values()) {
			if (!e.shown()) continue;
			int[] b = box(e);
			boolean sel = e == selected || e == dragging;
			int fill = sel ? Draw.withOpacity(Draw.ACCENT | 0xFF000000, 0.35F) : e == hover ? 0x30FFFFFF : 0x18FFFFFF;
			Draw.roundedRect(g, b[0], b[1], b[2], b[3], 3, fill);
			Draw.roundedOutline(g, b[0], b[1], b[2], b[3], 3, sel ? Draw.ACCENT_BRIGHT : 0x80FFFFFF);
			if (b[3] >= 9) {
				int tw = font.width(e.label);
				int tx = b[0] + Math.max(2, (b[2] - tw) / 2);
				g.text(font, e.label, tx, b[1] + (b[3] - 8) / 2, sel ? 0xFFFFFFFF : 0xCCFFFFFF, true);
			} else if (e == hover || sel) {
				g.text(font, e.label, b[0], b[1] - 10, 0xFFFFFFFF, true);
			}
		}
		button(g, resetButton(), "Reset all", mouseX, mouseY);
		button(g, doneButton(), "Done", mouseX, mouseY);
		String help = "Drag to move · Shift: no snapping · Arrows: nudge · R / right-click: reset";
		g.text(font, help, (width - font.width(help)) / 2, height / 2 + 16, Draw.TEXT_DIM, true);
	}

	private void button(GuiGraphicsExtractor g, int[] r, String label, int mx, int my) {
		boolean hover = inside(r, mx, my);
		Draw.panel(g, r[0], r[1], r[2], r[3], 6, hover ? Draw.ACCENT | 0xFF000000 : Draw.PANEL, Draw.BORDER);
		g.text(font, label, r[0] + (r[2] - font.width(label)) / 2, r[1] + 6, Draw.TEXT, false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (event.button() == 0 && inside(doneButton(), mx, my)) {
			onClose();
			return true;
		}
		if (event.button() == 0 && inside(resetButton(), mx, my)) {
			for (HudLayout e : HudLayout.values()) e.reset();
			return true;
		}
		HudLayout e = hit(mx, my);
		if (e == null) {
			selected = null;
			return true;
		}
		selected = e;
		if (event.button() == 1) {
			e.reset();
			return true;
		}
		dragging = e;
		int[] b = box(e);
		grabX = mx - b[0];
		grabY = my - b[1];
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) return false;
		int[] base = dragging.base(width, height);
		int x = (int) Math.round(event.x() - grabX);
		int y = (int) Math.round(event.y() - grabY);
		guideX = guideY = -1;
		if (!event.hasShiftDown()) {
			int[] s = HudLayout.snap(x, y, base[2], base[3], width, height, SNAP);
			x = s[0];
			y = s[1];
			guideX = s[2];
			guideY = s[3];
		}
		dragging.setOffset(x - base[0], y - base[1]);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		guideX = guideY = -1;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (selected != null) {
			int step = event.hasShiftDown() ? 10 : 1;
			int dx = 0;
			int dy = 0;
			switch (event.key()) {
				case GLFW.GLFW_KEY_LEFT -> dx = -step;
				case GLFW.GLFW_KEY_RIGHT -> dx = step;
				case GLFW.GLFW_KEY_UP -> dy = -step;
				case GLFW.GLFW_KEY_DOWN -> dy = step;
				case GLFW.GLFW_KEY_R -> {
					selected.reset();
					return true;
				}
				default -> { }
			}
			if (dx != 0 || dy != 0) {
				selected.setOffset(selected.offsetX() + dx, selected.offsetY() + dy);
				return true;
			}
		}
		return super.keyPressed(event);
	}


	@Override
	public void onClose() {
		// From the settings screen its own save/discard covers the layout; opened directly, save now.
		if (!(parent instanceof SettingsScreen)) SkyVisualsClient.configManager().save();
		this.minecraft.gui.setScreen(parent);
	}
}
