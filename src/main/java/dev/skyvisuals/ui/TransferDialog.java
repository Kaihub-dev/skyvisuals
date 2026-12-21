package dev.skyvisuals.ui;

import dev.skyvisuals.render.Draw;
import dev.skyvisuals.skyblock.SkySession;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/** Add a signed amount to this session's net profit. */
final class TransferDialog implements Ui.Popup {
	private final Ui ui;
	private final TextInput amount = new TextInput("", 18, c -> c >= '0' && c <= '9' || c == '+' || c == '-' || c == '.');
	private boolean invalid;
	private int x, y;

	TransferDialog(Ui ui) {
		this.ui = ui;
	}

	@Override public boolean modal() { return true; }

	@Override
	public void render(GuiGraphicsExtractor g, int mx, int my) {
		x = (g.guiWidth() - 230) / 2;
		y = (g.guiHeight() - 110) / 2;
		var font = ui.font();
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x88000000);
		Draw.panel(g, x, y, 230, 110, 10, Draw.PANEL_SOLID, 0x55FFFFFF);
		g.text(font, "Adjust net profit", x + 10, y + 9, Draw.TEXT, false);
		g.text(font, "Bank deposit +1000", x + 10, y + 23, Draw.TEXT_DIM, false);
		g.text(font, "Bank withdrawal -1000", x + 10, y + 34, Draw.TEXT_DIM, false);
		Draw.panel(g, x + 10, y + 48, 210, 19, 5, 0x88000000, 0x55FFFFFF);
		g.text(font, amount.text(), x + 15, y + 54, Draw.TEXT, false);
		int cursor = x + 15 + font.width(amount.text().substring(0, amount.cursor()));
		g.fill(cursor, y + 53, cursor + 1, y + 63, Draw.TEXT);
		g.text(font, invalid ? "Enter a nonzero amount, e.g. -25.5" : "Enter coins without commas.",
			x + 10, y + 71, invalid ? 0xFFFF9988 : Draw.TEXT_DIM, false);
		Controls.button(g, font, x + 10, y + 86, 102, 16, "Cancel", Controls.inside(mx, my, x + 10, y + 86, 102, 16), false);
		Controls.button(g, font, x + 118, y + 86, 102, 16, "Apply", Controls.inside(mx, my, x + 118, y + 86, 102, 16), true);
	}

	private void apply() {
		invalid = !SkySession.stats().correct(amount.text());
		if (!invalid) ui.closePopup();
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button != 0) return true;
		if (Controls.inside(mx, my, x + 10, y + 86, 102, 16)) ui.closePopup();
		else if (Controls.inside(mx, my, x + 118, y + 86, 102, 16)) apply();
		else if (Controls.inside(mx, my, x + 10, y + 48, 210, 19)) {
			amount.home();
			while (amount.cursor() < amount.text().length()
				&& ui.font().width(amount.text().substring(0, amount.cursor() + 1)) <= mx - x - 12) amount.right();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		switch (e.key()) {
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> apply();
			case GLFW.GLFW_KEY_ESCAPE -> ui.closePopup();
			case GLFW.GLFW_KEY_LEFT -> amount.left();
			case GLFW.GLFW_KEY_RIGHT -> amount.right();
			case GLFW.GLFW_KEY_HOME -> amount.home();
			case GLFW.GLFW_KEY_END -> amount.end();
			case GLFW.GLFW_KEY_BACKSPACE -> amount.backspace();
			case GLFW.GLFW_KEY_DELETE -> amount.delete();
		}
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		amount.insert(e.codepointAsString());
		invalid = false;
		return true;
	}
}
