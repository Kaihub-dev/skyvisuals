package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * A cleaner Spirit Leap / Infinileap menu: one big card per teammate in their class colour, the player you leapt to
 * last first, and number keys 1-5 to pick. Clicking a card clicks that player's head in Hypixel's own menu.
 */
public final class LeapMenu {
	static final int CARD_W = 128;
	static final int CARD_H = 34;
	static final int GAP = 6;
	private static String lastLeap = "";

	/** A teammate in the menu: the head's slot, name and class ("" when unknown). */
	public record Target(Slot slot, String name, String cls) {}

	/** Clicks a slot of the open menu. */
	@FunctionalInterface
	public interface Clicker {
		void click(Slot slot);
	}

	private LeapMenu() {}

	/** The player picked last (empty before the first leap). */
	public static String lastLeap() {
		return lastLeap;
	}

	public static boolean handles(Screen screen) {
		if (!SkyVisualsClient.cfg().dungeons.leapMenu) return false;
		String t = ChatText.plain(screen.getTitle().getString());
		return t.contains("Spirit Leap") || t.contains("Infinileap");
	}

	/** The teammates' heads in the menu, sorted: last leap first, then party (tab list) order, then by name. */
	public static List<Target> targets(AbstractContainerMenu menu) {
		List<DungeonParty.Member> party = DungeonParty.members(Minecraft.getInstance());
		List<Target> out = new ArrayList<>();
		for (Slot s : menu.slots) {
			if (s.container instanceof Inventory || !s.getItem().is(Items.PLAYER_HEAD)) continue;
			String name = ChatText.plain(s.getItem().getHoverName().getString()).strip();
			String cls = party.stream().filter(m -> m.name().equalsIgnoreCase(name)).map(DungeonParty.Member::cls).findFirst().orElse("");
			out.add(new Target(s, name, cls));
		}
		List<String> order = party.stream().map(m -> m.name().toLowerCase(Locale.ROOT)).toList();
		out.sort(order(order, lastLeap));
		return out;
	}

	/** Last leap first, then the party order, then by name. Pure (unit-tested through {@link #sortNames}). */
	static Comparator<Target> order(List<String> party, String last) {
		return Comparator.<Target>comparingInt(t -> t.name().equalsIgnoreCase(last) ? 0 : 1)
			.thenComparingInt(t -> {
				int i = party.indexOf(t.name().toLowerCase(Locale.ROOT));
				return i < 0 ? Integer.MAX_VALUE : i;
			})
			.thenComparing(t -> t.name().toLowerCase(Locale.ROOT));
	}

	/** {@link #order} on plain names. Pure (unit-tested). */
	public static List<String> sortNames(List<String> names, List<String> party, String last) {
		List<Target> t = new ArrayList<>(names.stream().map(n -> new Target(null, n, "")).toList());
		t.sort(order(party.stream().map(p -> p.toLowerCase(Locale.ROOT)).toList(), last));
		return t.stream().map(Target::name).toList();
	}

	public static int classColor(String cls) {
		return switch (cls) {
			case "Archer" -> 0xFFFFAA00;
			case "Berserk" -> 0xFFFF5555;
			case "Healer" -> 0xFFFF77DD;
			case "Mage" -> 0xFF55FFFF;
			case "Tank" -> 0xFF55FF55;
			case "DEAD" -> 0xFF777777;
			default -> 0xFFBBBBBB;
		};
	}

	/** Card i's {x, y} for a screen of width w and height h with n cards. */
	static int[] cardPos(int i, int n, int w, int h) {
		int cols = n > 2 ? 2 : Math.max(1, n);
		int rows = (n + cols - 1) / Math.max(1, cols);
		int totalW = cols * CARD_W + (cols - 1) * GAP;
		int totalH = rows * CARD_H + (rows - 1) * GAP;
		int x0 = (w - totalW) / 2;
		int y0 = (h - totalH) / 2 + 8;
		return new int[] {x0 + (i % cols) * (CARD_W + GAP), y0 + (i / cols) * (CARD_H + GAP)};
	}

	public static void render(GuiGraphicsExtractor g, AbstractContainerMenu menu, int w, int h, int mouseX, int mouseY) {
		Font font = Minecraft.getInstance().font;
		g.fill(0, 0, w, h, 0x90000000);
		List<Target> list = targets(menu);
		String title = list.isEmpty() ? "No one to leap to" : "Leap to";
		int[] first = cardPos(0, Math.max(1, list.size()), w, h);
		g.text(font, title, (w - font.width(title)) / 2, first[1] - 16, Draw.TEXT, true);
		for (int i = 0; i < list.size(); i++) {
			Target t = list.get(i);
			int[] p = cardPos(i, list.size(), w, h);
			boolean hover = mouseX >= p[0] && mouseX < p[0] + CARD_W && mouseY >= p[1] && mouseY < p[1] + CARD_H;
			int color = classColor(t.cls());
			Draw.panel(g, p[0], p[1], CARD_W, CARD_H, 6, hover ? 0xF02A2B33 : 0xE01A1B21, hover ? color : Draw.withOpacity(color, 0.55F));
			Draw.roundedRect(g, p[0], p[1], 4, CARD_H, 2, color);
			g.item(t.slot().getItem(), p[0] + 9, p[1] + 9);
			g.text(font, font.plainSubstrByWidth(t.name(), CARD_W - 50), p[0] + 30, p[1] + 8, 0xFFFFFFFF, false);
			String sub = t.cls().isEmpty() ? "" : t.cls().equals("DEAD") ? "Dead" : t.cls();
			if (t.name().equalsIgnoreCase(lastLeap)) sub = sub.isEmpty() ? "Last leap" : sub + " - last leap";
			g.text(font, sub, p[0] + 30, p[1] + 19, Draw.withOpacity(color, 0.9F), false);
			String key = String.valueOf(i + 1);
			g.text(font, key, p[0] + CARD_W - 8 - font.width(key), p[1] + 13, Draw.TEXT_DIM, false);
		}
	}

	/** A click on the menu: leaps when it is on a card. Always consumed. */
	public static void click(AbstractContainerMenu menu, int w, int h, double mouseX, double mouseY, Clicker clicker) {
		List<Target> list = targets(menu);
		for (int i = 0; i < list.size(); i++) {
			int[] p = cardPos(i, list.size(), w, h);
			if (mouseX >= p[0] && mouseX < p[0] + CARD_W && mouseY >= p[1] && mouseY < p[1] + CARD_H) {
				leap(list.get(i), clicker);
				return;
			}
		}
	}

	/** Number keys 1-5 pick a card. Returns true when the key was one of them. */
	public static boolean key(AbstractContainerMenu menu, int keyCode, Clicker clicker) {
		int i = keyCode - GLFW.GLFW_KEY_1;
		if (i < 0 || i > 4) return false;
		List<Target> list = targets(menu);
		if (i < list.size()) leap(list.get(i), clicker);
		return true;
	}

	private static void leap(Target t, Clicker clicker) {
		lastLeap = t.name();
		clicker.click(t.slot());
	}
}
