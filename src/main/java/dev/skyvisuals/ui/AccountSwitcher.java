package dev.skyvisuals.ui;

import dev.skyvisuals.account.Accounts;
import dev.skyvisuals.account.MicrosoftLogin;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * The account switcher that opens from the name tag under your character on the title screen: your accounts with
 * their faces (click one to switch, ✕ to forget a saved one), "Add account" (Microsoft sign-in with a code), and a
 * status line. Drawn in the title screen's pastel style.
 */
final class AccountSwitcher {
	private static final int WIDTH = 176;
	private static final int ROW = 18;
	private static final int BG = 0xF8FFFFFF;
	private static final int LINE = 0xFFF3AFCD;
	private static final int TEXT = 0xFFC2457E;
	private static final int DIM = 0xFFD58AB0;
	private static final int HOVER = 0xFFFDEAF3;

	private record Zone(int x, int y, int w, int h, Runnable action) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Zone> zones = new ArrayList<>();
	private int x0, y0, w0, h0;
	boolean open;

	void toggle() {
		open = !open;
		if (!open) closeSignIn();
	}

	void close() {
		open = false;
		closeSignIn();
	}

	private static void closeSignIn() {
		if (Accounts.phase() != Accounts.Phase.WORKING) Accounts.cancel();
	}

	/** Draws the panel under (or, without room, over) the name tag centred at {@code cx}. */
	void render(GuiGraphicsExtractor g, Font font, int cx, int tagTop, int tagBottom, int screenW, int screenH, int mx, int my) {
		zones.clear();
		if (!open) return;
		List<Accounts.Entry> entries = Accounts.entries();
		Accounts.Phase phase = Accounts.phase();
		MicrosoftLogin.DeviceCode code = Accounts.code();
		String message = Accounts.message();
		int h = 6 + entries.size() * ROW + ROW + 4;
		if (code != null) h += 58;
		if (!message.isEmpty() && code == null) h += 14;
		int x = Math.clamp(cx - WIDTH / 2, 4, screenW - WIDTH - 4);
		int y = tagBottom + 4 + h <= screenH - 4 ? tagBottom + 4 : Math.max(4, tagTop - 4 - h);
		x0 = x;
		y0 = y;
		w0 = WIDTH;
		h0 = h;
		Draw.roundedRect(g, x + 2, y + 3, WIDTH, h, 7, 0x22C2457E);
		Draw.panel(g, x, y, WIDTH, h, 7, BG, LINE);

		int ry = y + 4;
		for (Accounts.Entry e : entries) {
			boolean canRemove = e.saved() != null && !e.current();
			int removeX = x + WIDTH - 18;
			boolean overRemove = canRemove && mx >= removeX && mx < removeX + 14 && my >= ry && my < ry + ROW;
			boolean over = mx >= x + 3 && mx < x + WIDTH - 3 && my >= ry && my < ry + ROW && !overRemove;
			if ((over && !e.current()) || e.current()) Draw.roundedRect(g, x + 3, ry, WIDTH - 6, ROW, 5, e.current() ? 0xFFFBD9E8 : HOVER);
			PlayerFaceExtractor.extractRenderState(g, Accounts.skin(e.uuid(), e.name()), x + 8, ry + 3, 12);
			g.text(font, e.name(), x + 26, ry + 5, TEXT, false);
			if (e.current()) {
				g.text(font, "♥", x + WIDTH - 16, ry + 5, 0xFFFF6FA5, false);
			} else if (canRemove) {
				g.text(font, "✕", removeX + 3, ry + 5, overRemove ? 0xFFE5534B : DIM, false);
				zones.add(new Zone(removeX, ry, 14, ROW, () -> Accounts.remove(e)));
			}
			if (!e.current()) zones.add(new Zone(x + 3, ry, WIDTH - 24, ROW, () -> Accounts.switchTo(e)));
			ry += ROW;
		}
		Draw.roundedRect(g, x + 8, ry + 1, WIDTH - 16, 1, 0, LINE);
		ry += 3;
		boolean busy = phase == Accounts.Phase.WORKING || code != null;
		boolean overAdd = !busy && mx >= x + 3 && mx < x + WIDTH - 3 && my >= ry && my < ry + ROW;
		if (overAdd) Draw.roundedRect(g, x + 3, ry, WIDTH - 6, ROW, 5, HOVER);
		g.text(font, "+  Add account", x + 10, ry + 5, busy ? DIM : TEXT, false);
		if (!busy) zones.add(new Zone(x + 3, ry, WIDTH - 6, ROW, Accounts::add));
		ry += ROW;

		if (code != null) {
			ry += 2;
			g.text(font, "At microsoft.com/link, enter:", x + 8, ry, DIM, false);
			String c = code.userCode();
			g.pose().pushMatrix();
			g.pose().translate(x + WIDTH / 2F, ry + 13);
			g.pose().scale(1.6F, 1.6F);
			g.text(font, c, -font.width(c) / 2, 0, TEXT, false);
			g.pose().popMatrix();
			int by = ry + 32;
			button(g, font, x + 8, by, 104, "Copy + open page", mx, my, () -> {
				Minecraft.getInstance().keyboardHandler.setClipboard(c);
				Util.getPlatform().openUri(safeUri(code.verificationUri()));
			});
			button(g, font, x + 116, by, WIDTH - 124, "Cancel", mx, my, Accounts::cancel);
			ry += 56;
		}
		if (!message.isEmpty() && code == null) {
			int color = phase == Accounts.Phase.FAILED ? 0xFFE5534B : DIM;
			String shown = font.plainSubstrByWidth(message, WIDTH - 14);
			g.text(font, shown, x + 8, ry + 2, color, false);
		}
	}

	private void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, String label, int mx, int my, Runnable action) {
		boolean over = mx >= x && mx < x + w && my >= y && my < y + 16;
		Draw.panel(g, x, y, w, 16, 5, over ? 0xFFFF8DB8 : 0xFFFF6FA5, 0xFFC2457E);
		String shown = font.plainSubstrByWidth(label, w - 6);
		g.text(font, shown, x + (w - font.width(shown)) / 2, y + 4, 0xFFFFFFFF, false);
		zones.add(new Zone(x, y, w, 16, action));
	}

	/** Only Microsoft's own sign-in page is opened. */
	static URI safeUri(String uri) {
		try {
			URI u = URI.create(uri);
			String host = u.getHost() == null ? "" : u.getHost().toLowerCase(java.util.Locale.ROOT);
			if ("https".equals(u.getScheme()) && (host.equals("microsoft.com") || host.endsWith(".microsoft.com") || host.endsWith(".live.com"))) return u;
		} catch (IllegalArgumentException ignored) {
			// fall through
		}
		return URI.create("https://www.microsoft.com/link");
	}

	/** True when the click was the panel's (including a click outside, which closes it). */
	boolean click(double mx, double my) {
		if (!open) return false;
		for (Zone z : zones) {
			if (z.has(mx, my)) {
				Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
				z.action().run();
				return true;
			}
		}
		if (mx >= x0 && mx < x0 + w0 && my >= y0 && my < y0 + h0) return true;
		close();
		return true;
	}

	boolean contains(double mx, double my) {
		return open && mx >= x0 && mx < x0 + w0 && my >= y0 && my < y0 + h0;
	}
}
