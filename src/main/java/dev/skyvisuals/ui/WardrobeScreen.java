package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.cosmetics.Accessories;
import dev.skyvisuals.cosmetics.AnimatedCapes;
import dev.skyvisuals.cosmetics.Cosmetics;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.settings.SettingsRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The wardrobe: browse every cosmetic by category and try it on a live 3D preview of your own skin before equipping it.
 * Hovering a card tries the item on; clicking equips it. Everything here is drawn only for you; nothing is sent.
 */
public final class WardrobeScreen extends Screen {
	enum Tab {
		CAPES("Capes", 0xFF7FA7FF, true), WINGS("Wings", 0xFFB388FF, true), HATS("Hats", 0xFFFFC94D, false),
		BACK("Back", 0xFFFFA94D, true), SHOULDER("Buddies", 0xFF7ED957, false), EXTRAS("Extras", 0xFFFF6FA5, false);

		final String title;
		final int color;
		/** Whether the preview turns to show your back for this tab. */
		final boolean showBack;

		Tab(String title, int color, boolean showBack) {
			this.title = title;
			this.color = color;
			this.showBack = showBack;
		}
	}

	private static final int[] LORE_COLORS = {0xFFFFC94D, 0xFFFFFFFF, 0xFFFF6FA5, 0xFF7ED957, 0xFF6EC6FF, 0xFFB388FF, 0xFFFF5555};
	private static final int TAB_W = 104;

	private final @Nullable Screen parent;
	private final long openedAt = Util.getMillis();
	private final TextInput lore;
	private Tab tab = Tab.CAPES;
	private Figure figure;
	private @Nullable String hovered;
	private boolean loreFocused;
	private float dragYaw;
	private float shownYaw = -20;
	private boolean dragging;
	private double lastDragX;
	private float gridScroll;

	private int px, py, pw, ph, gridX, gridY, gridW, gridH, previewX, previewW;

	public WardrobeScreen(@Nullable Screen parent) {
		super(Component.literal("Wardrobe"));
		this.parent = parent;
		this.lore = new TextInput(cfg().lore, 48, c -> c >= 32 && c != 127 && c != '§');
	}

	private static SkyVisualsConfig.Cosmetics cfg() {
		return SkyVisualsClient.cfg().cosmetics;
	}

	private float time() {
		return (Util.getMillis() - openedAt) / 1000f;
	}

	@Override
	protected void init() {
		if (figure == null) figure = new Figure();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		cfg().lore = lore.text().strip();
		SkyVisualsClient.configManager().save();
		minecraft.gui.setScreen(parent);
	}

	// ---- model ----------------------------------------------------------------------------------------------

	private List<String> items(Tab t) {
		return switch (t) {
			case CAPES -> Cosmetics.CAPES;
			case WINGS -> Cosmetics.WINGS;
			case HATS -> Accessories.ids(Accessories.Slot.HEAD);
			case BACK -> Accessories.ids(Accessories.Slot.BACK);
			case SHOULDER -> Accessories.ids(Accessories.Slot.SHOULDER);
			case EXTRAS -> List.of("HALO");
		};
	}

	private String equipped(Tab t) {
		SkyVisualsConfig.Cosmetics c = cfg();
		return switch (t) {
			case CAPES -> c.cape;
			case WINGS -> c.wings;
			case HATS -> c.hat;
			case BACK -> c.back;
			case SHOULDER -> c.shoulder;
			case EXTRAS -> c.halo ? "HALO" : "";
		};
	}

	private void equip(Tab t, String id) {
		SkyVisualsConfig.Cosmetics c = cfg();
		switch (t) {
			case CAPES -> c.cape = id;
			case WINGS -> c.wings = id;
			case HATS -> c.hat = id;
			case BACK -> c.back = id;
			case SHOULDER -> c.shoulder = id;
			case EXTRAS -> c.halo = !c.halo;
		}
		minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
			net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, 1.2F));
	}

	static String label(Tab t, String id) {
		if (Accessories.NONE.equals(id)) return "None";
		if (t == Tab.EXTRAS) return "Halo";
		Accessories.Accessory a = Accessories.get(id);
		if (a != null) return a.name();
		return SettingsRegistry.prettyEnum(id);
	}

	/** The outfit shown: what you wear, with the hovered card tried on. */
	private Figure.Outfit outfit() {
		SkyVisualsConfig.Cosmetics c = cfg();
		String cape = c.cape, wings = c.wings, hat = c.hat, back = c.back, shoulder = c.shoulder;
		boolean halo = c.halo;
		if (hovered != null) {
			switch (tab) {
				case CAPES -> cape = hovered;
				case WINGS -> wings = hovered;
				case HATS -> hat = hovered;
				case BACK -> back = hovered;
				case SHOULDER -> shoulder = hovered;
				case EXTRAS -> halo = true;
			}
		}
		return new Figure.Outfit(cape, wings, c.wingSize, c.wingSpeed, c.wingsGlow, halo, hat, back, shoulder, time() * 20);
	}

	// ---- layout ---------------------------------------------------------------------------------------------

	private void layout() {
		pw = Math.min(width - 20, 680);
		ph = Math.min(height - 20, 390);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		previewW = Math.min(230, (int) (pw * 0.36F));
		previewX = px + pw - previewW - 12;
		gridX = px + TAB_W + 14;
		gridY = py + 48;
		gridW = previewX - 12 - gridX;
		gridH = py + ph - 12 - gridY;
	}

	private int columns() {
		return Math.max(1, gridW / 96);
	}

	private int cardW() {
		int cols = columns();
		return (gridW - (cols - 1) * 6) / cols;
	}

	private static final int CARD_H = 46;

	private int[] cardRect(int i) {
		int cols = columns();
		int cw = cardW();
		int x = gridX + (i % cols) * (cw + 6);
		int y = gridY + (i / cols) * (CARD_H + 6) - Math.round(gridScroll);
		return new int[] {x, y, cw, CARD_H};
	}

	private int[] tabRect(int i) {
		return new int[] {px + 10, py + 48 + i * 22, TAB_W - 20, 18};
	}

	private int[] doneRect() {
		return new int[] {px + pw - 70, py + 12, 58, 18};
	}

	private int[] loreRect() {
		return new int[] {gridX, gridY + 76, gridW, 18};
	}

	private int[] loreColorRect(int i) {
		return new int[] {gridX + i * 22, gridY + 100, 18, 18};
	}

	private int[] folderRect() {
		return new int[] {px + 10, py + ph - 30, TAB_W - 20, 18};
	}

	private static boolean in(double mx, double my, int[] r) {
		return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
	}

	// ---- drawing --------------------------------------------------------------------------------------------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (minecraft.level == null) extractPanorama(g, a);
		extractBlurredBackground(g);
		g.fill(0, 0, width, height, 0x80000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		layout();
		super.extractRenderState(g, mx, my, a);
		int main = Draw.lerpColor(Draw.PANEL_SOLID, 0xFF000000, 0.15f);
		int side = Draw.lerpColor(Draw.PANEL_SOLID, 0xFF000000, 0.4f);
		for (int i = 4; i >= 1; i--) Draw.roundedRect(g, px - i, py - i + 3, pw + i * 2, ph + i * 2, 14 + i, 0x14000000);
		Draw.roundedRect(g, px, py, pw, ph, 14, main);
		Draw.roundedRect(g, px, py, TAB_W, ph, 14, side);
		g.fill(px + TAB_W - 14, py, px + TAB_W, py + ph, side);
		Draw.roundedOutline(g, px, py, pw, ph, 14, 0x1FFFFFFF);

		// header
		g.text(font, "Sky Visuals", px + 12, py + 13, 0xFFFFFFFF, false);
		g.text(font, "Cosmetics", px + 12, py + 23, Draw.TEXT_DIM, false);
		g.pose().pushMatrix();
		g.pose().translate(gridX, py + 12);
		g.pose().scale(1.5f, 1.5f);
		g.text(font, "Wardrobe", 0, 0, 0xFFFFFFFF, false);
		g.pose().popMatrix();
		g.text(font, font.plainSubstrByWidth("Hover to try on, click to wear. Only you see these.", doneRect()[0] - gridX - 8), gridX, py + 28, Draw.TEXT_DIM, false);
		int[] done = doneRect();
		Controls.button(g, font, done[0], done[1], done[2], done[3], "Done", in(mx, my, done), true);

		// tabs
		Tab[] tabs = Tab.values();
		for (int i = 0; i < tabs.length; i++) {
			int[] r = tabRect(i);
			boolean sel = tabs[i] == tab;
			boolean hover = in(mx, my, r);
			if (sel) {
				Draw.roundedRect(g, r[0], r[1], r[2], r[3], 9, Draw.withOpacity(Draw.ACCENT_BRIGHT, 0.32f));
				Draw.roundedOutline(g, r[0], r[1], r[2], r[3], 9, Draw.withOpacity(Draw.ACCENT_BRIGHT, 0.6f));
			} else if (hover) {
				Draw.roundedRect(g, r[0], r[1], r[2], r[3], 9, 0x14FFFFFF);
			}
			Draw.circle(g, r[0] + 9, r[1] + 9, 3.5f, tabs[i].color);
			g.text(font, tabs[i].title, r[0] + 18, r[1] + 5, sel ? 0xFFFFFFFF : Draw.TEXT, false);
		}

		// cards
		hovered = null;
		List<String> list = items(tab);
		g.enableScissor(gridX - 2, gridY - 2, gridX + gridW + 2, gridY + gridH);
		String worn = equipped(tab);
		for (int i = 0; i < list.size(); i++) {
			int[] r = cardRect(i);
			if (r[1] + r[3] < gridY || r[1] > gridY + gridH) continue;
			String id = list.get(i);
			boolean hover = in(mx, my, r) && my >= gridY && my < gridY + gridH;
			boolean on = id.equals(worn);
			if (hover) hovered = id;
			Draw.roundedRect(g, r[0], r[1], r[2], r[3], 8, hover ? 0x1AFFFFFF : 0x0DFFFFFF);
			Draw.roundedOutline(g, r[0], r[1], r[2], r[3], 8, on ? Draw.withOpacity(Draw.ACCENT_BRIGHT, 0.9f) : 0x14FFFFFF);
			icon(g, tab, id, r[0] + 6, r[1] + 6, 34);
			g.text(font, font.plainSubstrByWidth(label(tab, id), r[2] - 50), r[0] + 46, r[1] + 12, 0xFFFFFFFF, false);
			String sub = on ? "Equipped" : tab == Tab.EXTRAS ? (cfg().halo ? "On" : "Off") : AnimatedCapes.isAnimated(id) ? "Animated" : "";
			g.text(font, sub, r[0] + 46, r[1] + 24, on ? Draw.ACCENT_BRIGHT : Draw.TEXT_DIM, false);
		}
		g.disableScissor();
		if (tab == Tab.EXTRAS) extras(g, mx, my);
		if (tab == Tab.CAPES) {
			int[] f = folderRect();
			Controls.button(g, font, f[0], f[1], f[2], f[3], "Cape folder", in(mx, my, f), false);
		}

		preview(g, mx, my);
	}

	/** Lore text and colour under the halo card. */
	private void extras(GuiGraphicsExtractor g, int mx, int my) {
		g.text(font, "Lore (a line above your head)", gridX, gridY + 64, Draw.TEXT_DIM, false);
		int[] r = loreRect();
		Draw.panel(g, r[0], r[1], r[2], r[3], 9, 0xFF0C0D10, loreFocused ? Draw.ACCENT_BRIGHT : 0x1FFFFFFF);
		String text = lore.text();
		if (text.isEmpty() && !loreFocused) g.text(font, "e.g. SkyBlock enjoyer", r[0] + 7, r[1] + 5, Draw.TEXT_DIM, false);
		else {
			String shown = font.plainSubstrByWidth(text, r[2] - 14);
			g.text(font, shown, r[0] + 7, r[1] + 5, cfg().loreColor, false);
			if (loreFocused && (int) (time() * 2) % 2 == 0) {
				int cx = r[0] + 7 + font.width(shown.substring(0, Math.min(shown.length(), lore.cursor())));
				g.fill(cx, r[1] + 4, cx + 1, r[1] + 14, Draw.TEXT);
			}
		}
		for (int i = 0; i < LORE_COLORS.length; i++) {
			int[] c = loreColorRect(i);
			Draw.circle(g, c[0] + 9, c[1] + 9, 7, LORE_COLORS[i]);
			if ((cfg().loreColor | 0xFF000000) == LORE_COLORS[i]) Draw.roundedOutline(g, c[0], c[1], 18, 18, 9, 0xFFFFFFFF);
		}
	}

	/** A small picture of an item for its card. */
	private void icon(GuiGraphicsExtractor g, Tab t, String id, int x, int y, int s) {
		Draw.roundedRect(g, x, y, s, s, 7, 0xFF15161B);
		if (Accessories.NONE.equals(id)) {
			g.text(font, "-", x + s / 2 - 2, y + s / 2 - 4, Draw.TEXT_DIM, false);
			return;
		}
		switch (t) {
			case CAPES -> {
				Identifier tex = Cosmetics.capeTexture(id);
				if (tex == null) {
					g.text(font, "+", x + s / 2 - 2, y + s / 2 - 4, Draw.TEXT_DIM, false);
					return;
				}
				// the cape's front: texels 1..11 x 1..17 of the 64x32 layout
				int cw = s * 10 / 18;
				int ch = s - 4;
				g.blit(tex, x + (s - cw) / 2, y + 2, x + (s - cw) / 2 + cw, y + 2 + ch, 1 / 64F, 11 / 64F, 1 / 32F, 17 / 32F);
			}
			case WINGS -> {
				var design = dev.skyvisuals.cosmetics.DesignModels.get(id);
				if (design != null) {
					swatches(g, design.palette(), x, y, s);
					return;
				}
				Identifier tex = Cosmetics.texture("wings", id);
				g.blit(tex, x + s / 2, y + 3, x + s - 2, y + s - 3, 0, 1, 0, 1);
				g.blit(tex, x + 2, y + 3, x + s / 2, y + s - 3, 1, 0, 0, 1);
			}
			case EXTRAS -> {
				Identifier halo = SkyVisualsClient.id("textures/cosmetics/halo.png");
				g.blit(halo, x + 4, y + s / 2 - 6, x + s - 4, y + s / 2 + 6, 0, 1, 0, 1);
			}
			default -> {
				Accessories.Accessory acc = Accessories.get(id);
				if (acc == null) return;
				swatches(g, acc.palette(), x, y, s);
			}
		}
	}

	/** Up to three colour dots for an item drawn from boxes. */
	private static void swatches(GuiGraphicsExtractor g, int[] palette, int x, int y, int s) {
		int n = Math.min(3, palette.length);
		for (int i = 0; i < n; i++) Draw.circle(g, x + s / 2f + (i - (n - 1) / 2f) * 9, y + s / 2f, 5, palette[i]);
	}

	/** The big live preview: your skin in the outfit, turning slowly; drag to turn it yourself. */
	private void preview(GuiGraphicsExtractor g, int mx, int my) {
		int top = py + 48;
		int h = py + ph - 12 - top;
		Draw.roundedRect(g, previewX, top, previewW, h, 10, 0xFF101116);
		int glow = Draw.ACCENT_BRIGHT & 0xFFFFFF;
		Draw.circle(g, previewX + previewW / 2f, top + h * 0.45f, h * 0.42f, 0x12000000 | glow);
		Draw.roundedOutline(g, previewX, top, previewW, h, 10, 0x14FFFFFF);
		float t = time();
		float target = (tab.showBack ? 180 : -20) + (float) Math.sin(t * 0.5) * 22 + dragYaw;
		shownYaw += (target - shownYaw) * 0.12f;
		int boxH = (int) (h * 0.68f);
		int cx = previewX + previewW / 2;
		int bottom = top + h - 22;
		Draw.roundedRect(g, cx - boxH * 0.2f, bottom - 3, boxH * 0.4f, 6, 3, 0x55000000);
		figure.draw(g, Figure.yourSkin(), m -> Figure.idle(m, t), outfit(), -6, shownYaw, cx - boxH / 4, bottom - boxH, cx + boxH / 4, bottom);
		String loreText = tab == Tab.EXTRAS ? lore.text() : cfg().lore;
		if (!loreText.isBlank()) {
			String shown = font.plainSubstrByWidth(loreText, previewW - 16);
			int lw = font.width(shown) + 8;
			int ly = bottom - boxH - (Accessories.get(outfit().hat()) != null ? 30 : 18);
			Draw.roundedRect(g, cx - lw / 2f, ly - 2, lw, 12, 3, 0x40000000);
			g.text(font, shown, cx - font.width(shown) / 2, ly, cfg().loreColor, false);
		}
		String hint = "Drag to turn";
		g.text(font, hint, cx - font.width(hint) / 2, top + h - 14, Draw.withOpacity(Draw.TEXT_DIM, 0.7f), false);
	}

	// ---- input ----------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		if (event.button() != 0) return super.mouseClicked(event, doubleClick);
		loreFocused = false;
		if (in(mx, my, doneRect())) {
			onClose();
			return true;
		}
		Tab[] tabs = Tab.values();
		for (int i = 0; i < tabs.length; i++) {
			if (in(mx, my, tabRect(i))) {
				tab = tabs[i];
				gridScroll = 0;
				return true;
			}
		}
		if (mx >= previewX && mx < previewX + previewW && my >= py + 48) {
			dragging = true;
			lastDragX = mx;
			return true;
		}
		if (tab == Tab.EXTRAS) {
			if (in(mx, my, loreRect())) {
				loreFocused = true;
				return true;
			}
			for (int i = 0; i < LORE_COLORS.length; i++) {
				if (in(mx, my, loreColorRect(i))) {
					cfg().loreColor = LORE_COLORS[i];
					return true;
				}
			}
		}
		if (tab == Tab.CAPES && in(mx, my, folderRect())) {
			java.nio.file.Path dir = Cosmetics.customCapeFile().getParent();
			try {
				java.nio.file.Files.createDirectories(dir);
			} catch (java.io.IOException ignored) {
				// openPath reports the problem.
			}
			Util.getPlatform().openPath(dir);
			return true;
		}
		if (my >= gridY && my < gridY + gridH) {
			List<String> list = items(tab);
			for (int i = 0; i < list.size(); i++) {
				if (in(mx, my, cardRect(i))) {
					equip(tab, list.get(i));
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			dragYaw += (float) (event.x() - lastDragX) * 1.6f;
			lastDragX = event.x();
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		int rows = (items(tab).size() + columns() - 1) / columns();
		float max = Math.max(0, rows * (CARD_H + 6) - 6 - gridH);
		gridScroll = Math.clamp(gridScroll - (float) scrollY * 20, 0, max);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (loreFocused) {
			switch (e.key()) {
				case GLFW.GLFW_KEY_BACKSPACE -> lore.backspace();
				case GLFW.GLFW_KEY_DELETE -> lore.delete();
				case GLFW.GLFW_KEY_LEFT -> lore.left();
				case GLFW.GLFW_KEY_RIGHT -> lore.right();
				case GLFW.GLFW_KEY_HOME -> lore.home();
				case GLFW.GLFW_KEY_END -> lore.end();
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_ESCAPE -> loreFocused = false;
				default -> {
					return true;
				}
			}
			cfg().lore = lore.text().strip();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (loreFocused) {
			lore.insert(Character.toString(e.codepoint()));
			cfg().lore = lore.text().strip();
			return true;
		}
		return super.charTyped(e);
	}
}
