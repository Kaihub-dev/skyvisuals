package dev.skyvisuals.ui;

import dev.skyvisuals.config.HexColorAdapter;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.settings.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Hue / saturation / brightness / alpha bars plus a hex field. Arrow keys adjust the focused bar, Tab cycles bars,
 * Enter or Escape closes. Changes apply live.
 */
final class ColorPicker implements Ui.Popup {
	private static final int W = 168;
	private static final int H = 112;
	private static final String[] NAMES = {"Hue", "Sat", "Bright", "Alpha"};

	private final Ui ui;
	private final Setting.Color setting;
	private final int x;
	private final int y;
	private final float[] hsva;
	private int dragging = -1;
	private int focusedBar;
	private TextInput hex;

	ColorPicker(Ui ui, Setting.Color setting, int x, int y) {
		this.ui = ui;
		this.setting = setting;
		int sw = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int sh = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		this.x = Math.max(4, Math.min(x, sw - W - 4));
		this.y = y + H > sh - 4 ? Math.max(4, y - H - Controls.ROW) : y;
		this.hsva = ColorMath.toHsva(setting.get(ui.cfg()));
	}

	private int barY(int i) {
		return y + 8 + i * 18;
	}

	private int barX() {
		return x + 44;
	}

	private int barW() {
		return W - 52;
	}

	@Override
	public void render(GuiGraphicsExtractor g, int mx, int my) {
		Font font = ui.font();
		Draw.panel(g, x, y, W, H, 8, Draw.PANEL_SOLID, 0x55FFFFFF);
		for (int i = 0; i < 4; i++) {
			int by = barY(i);
			g.text(font, NAMES[i], x + 8, by + 1, i == focusedBar ? Draw.TEXT : Draw.TEXT_DIM, false);
			drawBar(g, i, barX(), by, barW(), 10);
			float v = hsva[i];
			int kx = Math.round(barX() + v * barW());
			Draw.roundedRect(g, kx - 2, by - 2, 4, 14, 2, 0xFFFFFFFF);
			Draw.roundedOutline(g, kx - 2, by - 2, 4, 14, 2, 0xFF000000);
		}
		int argb = current();
		int sy = y + H - 22;
		Controls.checker(g, x + 8, sy, 28, 14);
		Draw.roundedRect(g, x + 8, sy, 28, 14, 4, argb);
		String hexText = hex != null ? hex.text() : HexColorAdapter.toHex(argb);
		Draw.panel(g, x + 44, sy, barW(), 14, 4, 0xFF15161A, hex != null ? Draw.ACCENT_BRIGHT : 0x33FFFFFF);
		g.text(font, hexText, x + 48, sy + 3, hex != null && HexColorAdapter.parse(hexText) == null ? Draw.ERROR : Draw.TEXT, false);
		if (hex != null && (int) (ui.time() * 2) % 2 == 0) {
			int cx = x + 48 + font.width(hexText.substring(0, hex.cursor()));
			g.fill(cx, sy + 2, cx + 1, sy + 12, Draw.TEXT);
		}
	}

	/** Gradient bars drawn as thin columns (GUI gradients are vertical only). */
	private void drawBar(GuiGraphicsExtractor g, int bar, int bx, int by, int bw, int bh) {
		if (bar == 3) Controls.checker(g, bx, by, bw, bh);
		int steps = bw / 2;
		for (int s = 0; s < steps; s++) {
			float t = (s + 0.5f) / steps;
			int c = switch (bar) {
				case 0 -> ColorMath.fromHsva(t, 1, 1, 1);
				case 1 -> ColorMath.fromHsva(hsva[0], t, Math.max(hsva[2], 0.2f), 1);
				case 2 -> ColorMath.fromHsva(hsva[0], hsva[1], t, 1);
				default -> ColorMath.fromHsva(hsva[0], hsva[1], hsva[2], t);
			};
			int x0 = bx + s * bw / steps;
			int x1 = bx + (s + 1) * bw / steps;
			g.fill(x0, by, x1, by + bh, c);
		}
		Draw.roundedOutline(g, bx, by, bw, bh, 2, 0x55FFFFFF);
	}

	private int current() {
		return ColorMath.fromHsva(hsva[0], hsva[1], hsva[2], hsva[3]);
	}

	private void push() {
		setting.set(ui.cfg(), current());
		ui.changed(setting);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (!Controls.inside(mx, my, x, y, W, H)) return false;
		commitHex();
		for (int i = 0; i < 4; i++) {
			if (Controls.inside(mx, my, barX() - 3, barY(i) - 3, barW() + 6, 16)) {
				dragging = i;
				focusedBar = i;
				mouseDragged(mx, my);
				return true;
			}
		}
		if (Controls.inside(mx, my, x + 44, y + H - 22, barW(), 14)) {
			hex = new TextInput(HexColorAdapter.toHex(current()), 9,
				c -> c == '#' || Character.digit(c, 16) >= 0);
		}
		return true;
	}

	@Override
	public boolean mouseDragged(double mx, double my) {
		if (dragging < 0) return false;
		hsva[dragging] = (float) Math.max(0, Math.min(1, (mx - barX()) / barW()));
		push();
		return true;
	}

	@Override
	public void mouseReleased() {
		dragging = -1;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (hex != null) {
			if (e.isPaste()) {
				hex.insert(Minecraft.getInstance().keyboardHandler.getClipboard().trim());
				return true;
			}
			switch (e.key()) {
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> commitHex();
				case GLFW.GLFW_KEY_ESCAPE -> hex = null;
				case GLFW.GLFW_KEY_BACKSPACE -> hex.backspace();
				case GLFW.GLFW_KEY_DELETE -> hex.delete();
				case GLFW.GLFW_KEY_LEFT -> hex.left();
				case GLFW.GLFW_KEY_RIGHT -> hex.right();
				default -> { }
			}
			return true;
		}
		switch (e.key()) {
			case GLFW.GLFW_KEY_TAB -> focusedBar = Math.floorMod(focusedBar + (e.hasShiftDown() ? -1 : 1), 4);
			case GLFW.GLFW_KEY_UP -> focusedBar = Math.floorMod(focusedBar - 1, 4);
			case GLFW.GLFW_KEY_DOWN -> focusedBar = Math.floorMod(focusedBar + 1, 4);
			case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
				float step = (e.hasShiftDown() ? 0.1f : 0.01f) * (e.key() == GLFW.GLFW_KEY_LEFT ? -1 : 1);
				hsva[focusedBar] = Math.max(0, Math.min(1, hsva[focusedBar] + step));
				push();
			}
			case GLFW.GLFW_KEY_H -> hex = new TextInput(HexColorAdapter.toHex(current()), 9, c -> c == '#' || Character.digit(c, 16) >= 0);
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_ESCAPE -> ui.closePopup();
			default -> { return false; }
		}
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (hex == null) return false;
		hex.insert(e.codepointAsString());
		return true;
	}

	@Override
	public void onClose() {
		commitHex();
	}

	private void commitHex() {
		if (hex == null) return;
		Integer parsed = HexColorAdapter.parse(hex.text());
		hex = null;
		if (parsed != null) {
			float[] v = ColorMath.toHsva(parsed);
			System.arraycopy(v, 0, hsva, 0, 4);
			push();
		}
	}
}
