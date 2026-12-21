package dev.skyvisuals.ui;

import dev.skyvisuals.config.HexColorAdapter;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.settings.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The settings screen's controls. Each row is drawn label-left, control-right inside the content column. */
final class Controls {
	static final int ROW = 24;
	static final int CONTROL_W = 120;

	private Controls() {}

	static boolean isActivate(KeyEvent e) {
		return e.key() == GLFW.GLFW_KEY_ENTER || e.key() == GLFW.GLFW_KEY_KP_ENTER || e.key() == GLFW.GLFW_KEY_SPACE;
	}

	/** Outline of whatever has keyboard focus. */
	static int focusColor() {
		return Draw.lerpColor(Draw.ACCENT_BRIGHT, 0xFFFFFFFF, 0.3f);
	}

	/** Section titles: the theme accent, lifted toward white so it reads on the dark panel. */
	static int headingColor() {
		return Draw.lerpColor(Draw.ACCENT_BRIGHT, 0xFFFFFFFF, 0.4f);
	}

	/** Draws capitals with one extra pixel between letters and returns the x where they end. */
	static int spaced(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			String ch = new String(Character.toChars(cp));
			g.text(font, ch, x, y, color, false);
			x += font.width(ch) + 1;
			i += Character.charCount(cp);
		}
		return x - 1;
	}

	static boolean inside(double mx, double my, float x, float y, float w, float h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	/** Base row. Coordinates are set by the screen's layout pass every frame. */
	abstract static class Control {
		final Setting<?> setting;
		int x;
		int y;
		int w;

		Control(Setting<?> setting) {
			this.setting = setting;
		}

		int height(Ui ui) {
			return ROW;
		}

		boolean focusable() {
			return true;
		}

		String label() {
			return setting == null ? "" : setting.label;
		}

		int controlX() {
			return x + w - CONTROL_W - 8;
		}

		/** Draws label + hover background, then the control itself. */
		void render(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			boolean hover = inside(mx, my, x, y, w, ROW);
			if (hover || focused) Draw.roundedRect(g, x + 2, y + 2, w - 4, ROW - 4, 4, focused ? 0x16FFFFFF : 0x0AFFFFFF);
			if (focused) Draw.roundedOutline(g, x + 2, y + 2, w - 4, ROW - 4, 4, Draw.withOpacity(focusColor(), 0.6f));
			Font font = ui.font();
			String label = label();
			int room = controlX() - x - 16;
			boolean clipped = font.width(label) > room;
			String shown = clipped ? font.plainSubstrByWidth(label, room - font.width("...")) + "..." : label;
			g.text(font, shown, x + 10, y + (ROW - 8) / 2, Draw.TEXT, false);
			if (setting != null && !setting.isDefault(ui.cfg())) {
				Draw.circle(g, x + 5, y + ROW / 2f, 1.5f, Draw.ACCENT_BRIGHT);
			}
			renderControl(ui, g, mx, my, focused);
		}

		String help(Font font) {
			String desc = setting == null ? "" : setting.description;
			if (font.width(label()) <= controlX() - x - 16) return desc;
			return label() + (desc.isEmpty() ? "" : "\n" + desc);
		}

		abstract void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused);

		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (button == 1 && setting != null && inside(mx, my, x, y, w, ROW)) {
				setting.reset(ui.cfg());
				ui.changed(setting);
				return true;
			}
			return false;
		}

		boolean mouseDragged(Ui ui, double mx, double my) {
			return false;
		}

		void mouseReleased(Ui ui) {
		}

		boolean keyPressed(Ui ui, KeyEvent e) {
			return false;
		}

		boolean charTyped(Ui ui, CharacterEvent e) {
			return false;
		}

		/** Called when focus leaves this control. */
		void blur(Ui ui) {
		}

		/** True while the control captures typing (keeps Escape/Tab from leaving the control). */
		boolean editing() {
			return false;
		}
	}

	// ---- section header (not focusable) -----------------------------------------------------------------------

	static class Header extends Control {
		private final String title;

		Header(String title) {
			super(null);
			this.title = title;
		}

		@Override
		int height(Ui ui) {
			return 22;
		}

		@Override
		boolean focusable() {
			return false;
		}

		@Override
		void render(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			int end = spaced(g, ui.font(), title.toUpperCase(java.util.Locale.ROOT), x + 3, y + 9, Draw.TEXT_DIM);
			g.fill(end + 8, y + 13, x + w - 2, y + 14, 0x0DFFFFFF);
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			return false;
		}
	}

	/** Static text line(s), e.g. in About. */
	static final class Note extends Control {
		private final Supplier<String> text;
		private final int color;

		Note(Supplier<String> text, int color) {
			super(null);
			this.text = text;
			this.color = color;
		}

		@Override
		int height(Ui ui) {
			return Math.max(1, ui.font().split(Component.literal(text.get()), w - 16).size()) * 10 + 4;
		}

		@Override
		boolean focusable() {
			return false;
		}

		@Override
		void render(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			g.textWithWordWrap(ui.font(), Component.literal(text.get()), x + 8, y + 2, w - 16, color, false);
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			return false;
		}
	}

	// ---- action button --------------------------------------------------------------------------------------

	static final class Action extends Control {
		private final String label;
		private final Supplier<String> buttonText;
		private final Runnable action;

		Action(String label, Supplier<String> buttonText, Runnable action) {
			super(null);
			this.label = label;
			this.buttonText = buttonText;
			this.action = action;
		}

		@Override
		String label() {
			return label;
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			int bx = controlX();
			boolean hover = inside(mx, my, bx, y + 3, CONTROL_W, ROW - 6);
			button(g, ui.font(), bx, y + 3, CONTROL_W, ROW - 6, buttonText.get(), hover, false);
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (button == 0 && inside(mx, my, controlX(), y + 3, CONTROL_W, ROW - 6)) {
				action.run();
				return true;
			}
			return false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			if (isActivate(e)) {
				action.run();
				return true;
			}
			return false;
		}
	}

	static void button(GuiGraphicsExtractor g, Font font, float x, float y, float w, float h, String text, boolean hover, boolean accent) {
		int accentFill = Draw.lerpColor(Draw.ACCENT, Draw.ACCENT_BRIGHT, 0.6f);
		int bg = accent ? (hover ? Draw.lerpColor(Draw.ACCENT_BRIGHT, 0xFFFFFFFF, 0.15f) : accentFill) : (hover ? 0xFF30313A : 0xFF23242B);
		Draw.panel(g, x, y, w, h, Math.min(5, h / 2), bg, accent ? Draw.withOpacity(0xFFFFFFFF, 0.25f) : 0x1AFFFFFF);
		int tw = font.width(text);
		g.text(font, text, Math.round(x + (w - tw) / 2), Math.round(y + (h - 8) / 2), accent || hover ? 0xFFFFFFFF : Draw.TEXT, false);
	}

	// ---- toggle ---------------------------------------------------------------------------------------------

	static final class Toggle extends Control {
		private final Setting.Bool bool;
		private float knob = -1;

		Toggle(Setting.Bool bool) {
			super(bool);
			this.bool = bool;
		}

		@Override
		int controlX() {
			return x + w - 30;
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			boolean on = bool.get(ui.cfg());
			float target = on ? 1 : 0;
			if (knob < 0) knob = target;
			knob += (target - knob) * 0.35f;
			if (Math.abs(target - knob) < 0.01f) knob = target;
			int sx = controlX();
			int sy = y + (ROW - 12) / 2;
			Draw.panel(g, sx, sy, 22, 12, 6, Draw.lerpColor(0xFF363949, Controls.headingColor(), knob), 0x33FFFFFF);
			Draw.circle(g, sx + 6 + knob * 10, sy + 6, 4f, Draw.lerpColor(0xFFD8D9E5, 0xFF201D31, knob));
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (super.mouseClicked(ui, mx, my, button)) return true;
			if (button == 0 && inside(mx, my, x, y, w, ROW)) {
				bool.toggle(ui.cfg());
				ui.changed(bool);
				return true;
			}
			return false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			if (isActivate(e) || e.key() == GLFW.GLFW_KEY_LEFT || e.key() == GLFW.GLFW_KEY_RIGHT) {
				bool.toggle(ui.cfg());
				ui.changed(bool);
				return true;
			}
			return false;
		}
	}

	// ---- slider ---------------------------------------------------------------------------------------------

	static final class Slider extends Control {
		private final Setting.Num num;
		private boolean dragging;
		private TextInput typing;

		Slider(Setting.Num num) {
			super(num);
			this.num = num;
		}

		private int trackX() {
			return controlX();
		}

		private int trackW() {
			return CONTROL_W - 42;
		}

		@Override
		boolean editing() {
			return typing != null;
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			float f = num.fraction(ui.cfg());
			int tx = trackX();
			int tw = trackW();
			int cy = y + ROW / 2;
			Draw.roundedRect(g, tx, cy - 2, tw, 4, 2, 0xFF34353D);
			Draw.roundedRect(g, tx, cy - 2, Math.max(4, tw * f), 4, 2, headingColor());
			boolean hoverKnob = inside(mx, my, tx - 4, cy - 6, tw + 8, 12);
			Draw.circle(g, tx + tw * f, cy, hoverKnob || dragging ? 5f : 4.5f, 0xFFF2F2F5);

			int vx = tx + tw + 6;
			int vw = CONTROL_W - tw - 6;
			Font font = ui.font();
			if (typing != null) {
				Draw.panel(g, vx, y + 4, vw, ROW - 8, 4, 0xFF15161A, Draw.ACCENT_BRIGHT);
				String t = typing.text();
				g.text(font, t, vx + 3, y + 8, Draw.TEXT, false);
				if ((int) (ui.time() * 2) % 2 == 0) {
					int cx = vx + 3 + font.width(t.substring(0, typing.cursor()));
					g.fill(cx, y + 6, cx + 1, y + 16, Draw.TEXT);
				}
			} else {
				String v = num.format(num.get(ui.cfg()));
				boolean hover = inside(mx, my, vx, y + 4, vw, ROW - 8);
				Draw.roundedRect(g, vx, y + 4, vw, ROW - 8, 4, hover ? 0x25FFFFFF : 0x44000000);
				g.text(font, v, vx + (vw - font.width(v)) / 2, y + 8, Draw.TEXT, false);
			}
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (super.mouseClicked(ui, mx, my, button)) return true;
			if (button != 0) return false;
			int vx = trackX() + trackW() + 6;
			if (inside(mx, my, vx, y + 2, CONTROL_W - trackW() - 6, ROW - 4)) {
				typing = new TextInput(num.format(num.get(ui.cfg())).replaceAll("[^0-9.,\\-]", ""), 12,
					c -> Character.isDigit(c) || c == '.' || c == ',' || c == '-');
				return true;
			}
			if (inside(mx, my, trackX() - 4, y, trackW() + 8, ROW)) {
				commitTyping(ui);
				dragging = true;
				mouseDragged(ui, mx, my);
				return true;
			}
			return false;
		}

		@Override
		boolean mouseDragged(Ui ui, double mx, double my) {
			if (!dragging) return false;
			num.setFraction(ui.cfg(), (float) ((mx - trackX()) / trackW()));
			ui.changed(num);
			return true;
		}

		@Override
		void mouseReleased(Ui ui) {
			dragging = false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			if (typing != null) {
				switch (e.key()) {
					case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> commitTyping(ui);
					case GLFW.GLFW_KEY_ESCAPE -> typing = null;
					case GLFW.GLFW_KEY_BACKSPACE -> typing.backspace();
					case GLFW.GLFW_KEY_DELETE -> typing.delete();
					case GLFW.GLFW_KEY_LEFT -> typing.left();
					case GLFW.GLFW_KEY_RIGHT -> typing.right();
					default -> { return false; }
				}
				return true;
			}
			int steps = e.hasShiftDown() ? 10 : 1;
			if (e.key() == GLFW.GLFW_KEY_LEFT || e.key() == GLFW.GLFW_KEY_DOWN) {
				for (int i = 0; i < steps; i++) num.nudge(ui.cfg(), -1);
				ui.changed(num);
				return true;
			}
			if (e.key() == GLFW.GLFW_KEY_RIGHT || e.key() == GLFW.GLFW_KEY_UP) {
				for (int i = 0; i < steps; i++) num.nudge(ui.cfg(), 1);
				ui.changed(num);
				return true;
			}
			if (isActivate(e)) {
				typing = new TextInput(num.format(num.get(ui.cfg())).replaceAll("[^0-9.,\\-]", ""), 12,
					c -> Character.isDigit(c) || c == '.' || c == ',' || c == '-');
				return true;
			}
			return false;
		}

		@Override
		boolean charTyped(Ui ui, CharacterEvent e) {
			if (typing == null) return false;
			typing.insert(e.codepointAsString());
			return true;
		}

		@Override
		void blur(Ui ui) {
			commitTyping(ui);
			dragging = false;
		}

		private void commitTyping(Ui ui) {
			if (typing == null) return;
			Float v = Setting.Num.parse(typing.text());
			typing = null;
			if (v != null) {
				num.set(ui.cfg(), v);
				ui.changed(num);
			}
		}
	}

	// ---- dropdown -------------------------------------------------------------------------------------------

	/** The same choice binding as a dropdown, with the three palettes visible side by side. */
	static final class Themes extends Control {
		private final Setting.Choice choice;
		private static final ThemePalette[] PALETTES = ThemePalette.values();

		Themes(Setting.Choice choice) {
			super(choice);
			this.choice = choice;
		}

		@Override
		int height(Ui ui) {
			return Math.clamp(w / 5 + 21, 64, 92);
		}

		@Override
		void render(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			int h = height(ui) - 4;
			for (ThemePalette t : PALETTES) {
				int left = x + t.ordinal() * (w + 6) / PALETTES.length;
				int width = (w + 6) / PALETTES.length - 6;
				boolean chosen = choice.get(ui.cfg()).equals(t.name());
				boolean hover = inside(mx, my, left, y, width, h);
				int border = chosen ? headingColor() : hover ? 0xFFAAAAAF : 0x30FFFFFF;
				Draw.panel(g, left, y, width, h, 5, chosen ? Draw.ACCENT : 0xFF252633, border);
				ThemeLandscape.draw(g, t, left + 3, y + 3, width - 6, h - 22);
				g.text(ui.font(), choice.display(t.name()), left + 7, y + h - 13, Draw.TEXT, false);
				if (chosen) {
					Draw.circle(g, left + width - 11, y + h - 9, 4, headingColor());
					Draw.circle(g, left + width - 11, y + h - 9, 2, Draw.ACCENT);
					if (focused) Draw.roundedOutline(g, left - 1, y - 1, width + 2, h + 2, 6, 0xFFFFFFFF);
				}
			}
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (button == 1) {
				choice.reset(ui.cfg());
				ui.changed(choice);
				return true;
			}
			for (ThemePalette t : PALETTES) {
				int left = x + t.ordinal() * (w + 6) / PALETTES.length;
				if (button == 0 && inside(mx, my, left, y, (w + 6) / PALETTES.length - 6, height(ui) - 4)) {
					choice.set(ui.cfg(), t.name());
					ui.changed(choice);
					return true;
				}
			}
			return false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			int i = ThemePalette.byName(choice.get(ui.cfg())).ordinal();
			if (e.key() == GLFW.GLFW_KEY_LEFT) i--;
			else if (e.key() == GLFW.GLFW_KEY_RIGHT) i++;
			else if (!isActivate(e)) return false;
			choice.set(ui.cfg(), PALETTES[Math.floorMod(i, PALETTES.length)].name());
			ui.changed(choice);
			return true;
		}
	}

	static final class Dropdown extends Control {
		private final Setting.Choice choice;

		Dropdown(Setting.Choice choice) {
			super(choice);
			this.choice = choice;
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			int bx = controlX();
			boolean hover = inside(mx, my, bx, y + 3, CONTROL_W, ROW - 6);
			Draw.panel(g, bx, y + 3, CONTROL_W, ROW - 6, 5, hover ? 0xFF34353D : 0xFF2A2B32, 0x33FFFFFF);
			Font font = ui.font();
			String text = font.plainSubstrByWidth(choice.display(choice.get(ui.cfg())), CONTROL_W - 20);
			g.text(font, text, bx + 6, y + 8, Draw.TEXT, false);
			g.text(font, "▾", bx + CONTROL_W - 10, y + 8, Draw.TEXT_DIM, false);
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (super.mouseClicked(ui, mx, my, button)) return true;
			if (button == 0 && inside(mx, my, controlX(), y + 3, CONTROL_W, ROW - 6)) {
				open(ui);
				return true;
			}
			return false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			if (isActivate(e)) {
				open(ui);
				return true;
			}
			List<String> opts = choice.options();
			int i = opts.indexOf(choice.get(ui.cfg()));
			if (e.key() == GLFW.GLFW_KEY_LEFT || e.key() == GLFW.GLFW_KEY_RIGHT) {
				int d = e.key() == GLFW.GLFW_KEY_LEFT ? -1 : 1;
				choice.set(ui.cfg(), opts.get(Math.floorMod(i + d, opts.size())));
				ui.changed(choice);
				return true;
			}
			return false;
		}

		private void open(Ui ui) {
			ui.openPopup(new DropdownList(ui, controlX(), y + ROW - 3, CONTROL_W, choice.options(), choice::display,
				choice.get(ui.cfg()), v -> {
					choice.set(ui.cfg(), v);
					ui.changed(choice);
				}));
		}
	}

	/** Small rounded list under a dropdown button. Keyboard: Up/Down, Enter, Escape. */
	static final class DropdownList implements Ui.Popup {
		private final Ui ui;
		private final int x;
		private int y;
		private final int w;
		private final List<String> options;
		private final java.util.function.Function<String, String> display;
		private final Consumer<String> onPick;
		private int highlighted;
		private final int pageSize;
		private int offset;
		private boolean hasPointer;
		private int lastX, lastY;

		DropdownList(Ui ui, int x, int y, int w, List<String> options, java.util.function.Function<String, String> display,
				String current, Consumer<String> onPick) {
			this.ui = ui;
			this.x = x;
			this.y = y;
			this.w = w;
			this.options = options;
			this.display = display;
			this.onPick = onPick;
			this.highlighted = Math.max(0, options.indexOf(current));
			int screenH = Minecraft.getInstance().getWindow().getGuiScaledHeight();
			pageSize = Math.min(options.size(), Math.min(12, (screenH - 12) / 14));
			int h = pageSize * 14 + 4;
			if (this.y + h > screenH - 4) this.y = Math.max(4, this.y - h - ROW + 6);
			reveal();
		}

		private void reveal() {
			if (pageSize > 0) offset = Math.clamp(offset, Math.max(0, highlighted - pageSize + 1), highlighted);
		}

		@Override
		public void scroll(double amount) {
			if (pageSize == 0) return;
			offset = Math.clamp(offset - (int) Math.signum(amount) * 3, 0, options.size() - pageSize);
			highlighted = Math.clamp(highlighted, offset, offset + pageSize - 1);
		}

		@Override
		public void render(GuiGraphicsExtractor g, int mx, int my) {
			int h = pageSize * 14 + 4;
			Draw.panel(g, x, y, w, h, 6, Draw.PANEL_SOLID, 0x55FFFFFF);
			// Opening a menu under a stationary cursor must preserve the keyboard selection.
			if (hasPointer && (mx != lastX || my != lastY) && inside(mx, my, x, y + 2, w, h - 4)) {
				highlighted = offset + (my - y - 2) / 14;
			}
			hasPointer = true;
			lastX = mx;
			lastY = my;
			for (int i = offset; i < offset + pageSize; i++) {
				int iy = y + 2 + (i - offset) * 14;
				if (i == highlighted) Draw.roundedRect(g, x + 2, iy, w - 4, 14, 4, Draw.ACCENT);
				String t = ui.font().plainSubstrByWidth(display.apply(options.get(i)), w - 12);
				g.text(ui.font(), t, x + 6, iy + 3, Draw.TEXT, false);
			}
			if (pageSize < options.size()) {
				float step = (h - 6f) / options.size();
				Draw.roundedRect(g, x + w - 4, y + 3 + step * offset, 2, step * pageSize, 1, headingColor());
			}
		}

		@Override
		public boolean mouseClicked(double mx, double my, int button) {
			if (!inside(mx, my, x, y + 2, w, pageSize * 14)) return false;
			onPick.accept(options.get(offset + (int) ((my - y - 2) / 14)));
			ui.closePopup();
			return true;
		}

		@Override
		public boolean keyPressed(KeyEvent e) {
			if (options.isEmpty()) return false;
			switch (e.key()) {
				case GLFW.GLFW_KEY_UP -> highlighted = Math.floorMod(highlighted - 1, options.size());
				case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_TAB -> highlighted = Math.floorMod(highlighted + 1, options.size());
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
					onPick.accept(options.get(highlighted));
					ui.closePopup();
				}
				case GLFW.GLFW_KEY_ESCAPE -> ui.closePopup();
				default -> { return false; }
			}
			reveal();
			return true;
		}
	}

	// ---- color ----------------------------------------------------------------------------------------------

	static final class ColorSwatch extends Control {
		private final Setting.Color color;

		ColorSwatch(Setting.Color color) {
			super(color);
			this.color = color;
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			int bx = controlX();
			int argb = color.get(ui.cfg());
			checker(g, bx, y + 4, 22, ROW - 8);
			Draw.roundedRect(g, bx, y + 4, 22, ROW - 8, 4, argb);
			Draw.roundedOutline(g, bx, y + 4, 22, ROW - 8, 4, 0x55FFFFFF);
			g.text(ui.font(), HexColorAdapter.toHex(argb), bx + 28, y + 8, Draw.TEXT_DIM, false);
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (super.mouseClicked(ui, mx, my, button)) return true;
			if (button == 0 && inside(mx, my, controlX(), y + 2, CONTROL_W, ROW - 4)) {
				ui.openPopup(new ColorPicker(ui, color, controlX() - 40, y + ROW));
				return true;
			}
			return false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			if (isActivate(e)) {
				ui.openPopup(new ColorPicker(ui, color, controlX() - 40, y + ROW));
				return true;
			}
			return false;
		}
	}

	static void checker(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		for (int cy = 0; cy < h; cy += 3) {
			for (int cx = 0; cx < w; cx += 3) {
				int c = ((cx / 3 + cy / 3) & 1) == 0 ? 0xFF8A8A8A : 0xFF5A5A5A;
				g.fill(x + cx, y + cy, Math.min(x + w, x + cx + 3), Math.min(y + h, y + cy + 3), c);
			}
		}
	}

	// ---- key binding ----------------------------------------------------------------------------------------

	/** Rebinds a {@link net.minecraft.client.KeyMapping}: activate, then press a key (Escape or Backspace unbinds). */
	static final class KeyBind extends Control {
		private final net.minecraft.client.KeyMapping mapping;
		private final String label;
		private boolean listening;

		KeyBind(net.minecraft.client.KeyMapping mapping, String label) {
			super(null);
			this.mapping = mapping;
			this.label = label;
		}

		@Override
		String label() {
			return label;
		}

		@Override
		boolean editing() {
			return listening;
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			int bx = controlX();
			boolean hover = inside(mx, my, bx, y + 3, CONTROL_W, ROW - 6);
			String text = listening ? "> press a key <" : (mapping.isUnbound() ? "Unbound" : mapping.getTranslatedKeyMessage().getString());
			button(g, ui.font(), bx, y + 3, CONTROL_W, ROW - 6, text, hover || listening, listening);
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (button == 1 && inside(mx, my, x, y, w, ROW)) {
				set(com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
				return true;
			}
			if (button == 0 && inside(mx, my, controlX(), y + 3, CONTROL_W, ROW - 6)) {
				listening = !listening;
				return true;
			}
			return false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			if (!listening) {
				if (isActivate(e)) {
					listening = true;
					return true;
				}
				return false;
			}
			listening = false;
			if (e.isEscape() || e.key() == GLFW.GLFW_KEY_BACKSPACE) set(com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
			else set(com.mojang.blaze3d.platform.InputConstants.getKey(e));
			return true;
		}

		@Override
		void blur(Ui ui) {
			listening = false;
		}

		private void set(com.mojang.blaze3d.platform.InputConstants.Key key) {
			mapping.setKey(key);
			net.minecraft.client.KeyMapping.resetMapping();
			Minecraft.getInstance().options.save();
		}
	}

	// ---- text -----------------------------------------------------------------------------------------------

	static final class TextField extends Control {
		private final Setting.Text text;
		private TextInput input;

		TextField(Setting.Text text) {
			super(text);
			this.text = text;
		}

		private String current(Ui ui) {
			return input != null ? input.text() : text.get(ui.cfg());
		}

		private String error(Ui ui) {
			return text.validateValue(current(ui));
		}

		@Override
		int height(Ui ui) {
			return error(ui) != null ? ROW + 10 : ROW;
		}

		@Override
		boolean editing() {
			return input != null;
		}

		@Override
		int controlX() {
			return x + w - (CONTROL_W + 40) - 6;
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			int bx = controlX();
			int bw = CONTROL_W + 40;
			String err = error(ui);
			Draw.panel(g, bx, y + 3, bw, ROW - 6, 5, 0xFF15161A, input != null ? Draw.ACCENT_BRIGHT : (err != null ? Draw.ERROR : 0x33FFFFFF));
			Font font = ui.font();
			String value = current(ui);
			if (text.masked) value = "•".repeat(value.length());
			int avail = bw - 10;
			int start = 0;
			int cursor = input != null ? input.cursor() : value.length();
			while (font.width(value.substring(start, cursor)) > avail && start < cursor) start++;
			String shown = font.plainSubstrByWidth(value.substring(start), avail);
			g.text(font, shown, bx + 5, y + 8, Draw.TEXT, false);
			if (input != null && (int) (ui.time() * 2) % 2 == 0) {
				int cx = bx + 5 + font.width(value.substring(start, cursor));
				g.fill(cx, y + 6, cx + 1, y + 16, Draw.TEXT);
			}
			if (err != null) {
				g.text(font, font.plainSubstrByWidth(err, w - 16), x + 8, y + ROW, Draw.ERROR, false);
			}
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			if (super.mouseClicked(ui, mx, my, button)) return true;
			if (button == 0 && inside(mx, my, controlX(), y + 3, CONTROL_W + 40, ROW - 6)) {
				if (input == null) input = new TextInput(text.get(ui.cfg()), 256, c -> c >= 32 && c != 127);
				return true;
			}
			return false;
		}

		@Override
		boolean keyPressed(Ui ui, KeyEvent e) {
			if (input == null) {
				if (isActivate(e)) {
					input = new TextInput(text.get(ui.cfg()), 256, c -> c >= 32 && c != 127);
					return true;
				}
				return false;
			}
			if (e.isPaste()) {
				input.insert(Minecraft.getInstance().keyboardHandler.getClipboard());
				return true;
			}
			switch (e.key()) {
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> commit(ui);
				case GLFW.GLFW_KEY_ESCAPE -> input = null;
				case GLFW.GLFW_KEY_BACKSPACE -> input.backspace();
				case GLFW.GLFW_KEY_DELETE -> input.delete();
				case GLFW.GLFW_KEY_LEFT -> input.left();
				case GLFW.GLFW_KEY_RIGHT -> input.right();
				case GLFW.GLFW_KEY_HOME -> input.home();
				case GLFW.GLFW_KEY_END -> input.end();
				default -> { return true; }
			}
			return true;
		}

		@Override
		boolean charTyped(Ui ui, CharacterEvent e) {
			if (input == null) return false;
			input.insert(e.codepointAsString());
			return true;
		}

		@Override
		void blur(Ui ui) {
			commit(ui);
		}

		private void commit(Ui ui) {
			if (input == null) return;
			String v = input.text();
			input = null;
			if (!v.equals(text.get(ui.cfg()))) {
				text.set(ui.cfg(), v);
				ui.changed(text);
			}
		}
	}
}
