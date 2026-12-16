package dev.skyvisuals.ui;

import dev.skyvisuals.render.Draw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Modal confirmation with 2-3 buttons. Keyboard: Left/Right/Tab to choose, Enter/Space to press, Escape = cancel. */
final class ConfirmDialog implements Ui.Popup {
	record Choice(String label, boolean accent, Runnable action) {}

	private static final int W = 230;
	private final Ui ui;
	private final String title;
	private final String message;
	private final List<Choice> choices;
	private final Runnable onCancel;
	private int selected;

	ConfirmDialog(Ui ui, String title, String message, List<Choice> choices, Runnable onCancel) {
		this.ui = ui;
		this.title = title;
		this.message = message;
		this.choices = choices;
		this.onCancel = onCancel;
	}

	@Override
	public boolean modal() {
		return true;
	}

	private int height(Font font) {
		return 46 + font.split(Component.literal(message), W - 20).size() * 10;
	}

	private int x(GuiGraphicsExtractor g) {
		return (g.guiWidth() - W) / 2;
	}

	private int lastX;
	private int lastY;
	private int lastH;

	@Override
	public void render(GuiGraphicsExtractor g, int mx, int my) {
		Font font = ui.font();
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x88000000);
		int h = height(font);
		int x = x(g);
		int y = (g.guiHeight() - h) / 2;
		lastX = x;
		lastY = y;
		lastH = h;
		Draw.panel(g, x, y, W, h, 10, Draw.PANEL_SOLID, 0x55FFFFFF);
		g.text(font, title, x + 10, y + 9, Draw.TEXT, false);
		g.textWithWordWrap(font, Component.literal(message), x + 10, y + 22, W - 20, Draw.TEXT_DIM, false);
		for (int i = 0; i < choices.size(); i++) {
			int[] b = buttonRect(i);
			boolean hover = Controls.inside(mx, my, b[0], b[1], b[2], b[3]);
			Controls.button(g, font, b[0], b[1], b[2], b[3], choices.get(i).label(), hover || i == selected, choices.get(i).accent());
			if (i == selected) Draw.roundedOutline(g, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, 6, 0xFFAFA6D6);
		}
	}

	private int[] buttonRect(int i) {
		int n = choices.size();
		int bw = (W - 20 - (n - 1) * 6) / n;
		return new int[] {lastX + 10 + i * (bw + 6), lastY + lastH - 22, bw, 16};
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		for (int i = 0; i < choices.size(); i++) {
			int[] b = buttonRect(i);
			if (Controls.inside(mx, my, b[0], b[1], b[2], b[3])) {
				press(i);
				return true;
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		switch (e.key()) {
			case GLFW.GLFW_KEY_LEFT -> selected = Math.floorMod(selected - 1, choices.size());
			case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_TAB -> selected = Math.floorMod(selected + 1, choices.size());
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> press(selected);
			case GLFW.GLFW_KEY_ESCAPE -> {
				ui.closePopup();
				if (onCancel != null) onCancel.run();
			}
			default -> { }
		}
		return true;
	}

	private void press(int i) {
		ui.closePopup();
		choices.get(i).action().run();
	}
}
