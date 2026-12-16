package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Floor 7 terminal menus made easy: what to click is lit up (with numbers where order matters), everything else is
 * dimmed, and wrong clicks can be ignored. Clicking stays yours. Menus are told apart by their titles.
 */
public final class TerminalHelper {
	public enum Kind { ORDER, PANES, LETTER, COLOR, RUBIX, MELODY }

	/** A menu slot as the solver sees it: slot number, item id (path), stack size, plain name, enchant glint. */
	public record TermSlot(int index, String item, int count, String name, boolean foil) {}

	/** What to show on a slot: colour and a short label ("" for none). */
	public record Hint(int color, String label) {}

	/** The kind of terminal and its word (the letter or colour asked for, else ""). */
	public record Terminal(Kind kind, String word) {}

	static final String[] RUBIX_ORDER = {"red", "orange", "yellow", "green", "blue"};
	private static final int NEXT = 0xB000E676;
	private static final int SECOND = 0x90FFD24A;
	private static final int THIRD = 0x70FF8A3D;

	private TerminalHelper() {}

	/** The terminal a menu title names, or null. Pure (unit-tested). */
	public static Terminal parseTitle(String title) {
		String t = title.strip();
		if (t.equals("Click in order!")) return new Terminal(Kind.ORDER, "");
		if (t.equals("Correct all the panes!")) return new Terminal(Kind.PANES, "");
		if (t.equals("Change all to same color!")) return new Terminal(Kind.RUBIX, "");
		if (t.equals("Click the button on time!")) return new Terminal(Kind.MELODY, "");
		if (t.startsWith("What starts with: '") && t.length() > 19) return new Terminal(Kind.LETTER, t.substring(19, 20));
		if (t.startsWith("Select all the ") && t.endsWith(" items!")) {
			return new Terminal(Kind.COLOR, t.substring("Select all the ".length(), t.length() - " items!".length()));
		}
		return null;
	}

	/** What to click, by slot number. Pure (unit-tested). */
	public static Map<Integer, Hint> solve(Terminal term, List<TermSlot> slots) {
		Map<Integer, Hint> out = new LinkedHashMap<>();
		switch (term.kind()) {
			case ORDER -> {
				List<TermSlot> left = new ArrayList<>(slots.stream().filter(s -> s.item().equals("red_stained_glass_pane")).toList());
				left.sort(Comparator.comparingInt(TermSlot::count));
				int[] colors = {NEXT, SECOND, THIRD};
				for (int i = 0; i < Math.min(3, left.size()); i++) out.put(left.get(i).index(), new Hint(colors[i], String.valueOf(left.get(i).count())));
			}
			case PANES -> slots.stream().filter(s -> s.item().equals("red_stained_glass_pane")).forEach(s -> out.put(s.index(), new Hint(NEXT, "")));
			case LETTER -> slots.stream()
				.filter(s -> !s.foil() && !s.item().endsWith("stained_glass_pane") && !s.name().isEmpty()
					&& s.name().toLowerCase(Locale.ROOT).startsWith(term.word().toLowerCase(Locale.ROOT)))
				.forEach(s -> out.put(s.index(), new Hint(NEXT, "")));
			case COLOR -> {
				String key = colorKey(term.word());
				slots.stream().filter(s -> !s.foil() && !s.item().endsWith("stained_glass_pane") && matchesColor(s.item(), key))
					.forEach(s -> out.put(s.index(), new Hint(NEXT, "")));
			}
			case RUBIX -> rubix(slots, out);
			case MELODY -> melody(slots, out);
		}
		return out;
	}

	/** The item id part for a colour word: "LIGHT BLUE" -> light_blue, "SILVER" -> light_gray. */
	static String colorKey(String word) {
		String k = word.strip().toLowerCase(Locale.ROOT).replace(' ', '_');
		return k.equals("silver") ? "light_gray" : k;
	}

	static boolean matchesColor(String item, String key) {
		if (item.startsWith(key + "_")) {
			// "light_blue" items must not count for "blue"; "blue" asks only for blue_*
			return true;
		}
		return switch (key) {
			case "white" -> item.equals("bone_meal");
			case "blue" -> item.equals("lapis_lazuli");
			case "brown" -> item.equals("cocoa_beans");
			case "black" -> item.equals("ink_sac");
			default -> false;
		};
	}

	/**
	 * "Change all to same color": every pane steps through red, orange, yellow, green, blue (left click forward, right
	 * click back). Picks the colour needing the fewest clicks; labels say how many, negative for right clicks.
	 */
	private static void rubix(List<TermSlot> slots, Map<Integer, Hint> out) {
		List<int[]> panes = new ArrayList<>();
		for (TermSlot s : slots) {
			for (int c = 0; c < RUBIX_ORDER.length; c++) {
				if (s.item().equals(RUBIX_ORDER[c] + "_stained_glass_pane")) panes.add(new int[] {s.index(), c});
			}
		}
		if (panes.isEmpty()) return;
		int best = 0, bestCost = Integer.MAX_VALUE;
		for (int t = 0; t < RUBIX_ORDER.length; t++) {
			int cost = 0;
			for (int[] p : panes) cost += Math.min(Math.floorMod(t - p[1], 5), Math.floorMod(p[1] - t, 5));
			if (cost < bestCost) {
				bestCost = cost;
				best = t;
			}
		}
		for (int[] p : panes) {
			int fwd = Math.floorMod(best - p[1], 5);
			int back = Math.floorMod(p[1] - best, 5);
			if (fwd == 0) continue;
			out.put(p[0], fwd <= back ? new Hint(NEXT, String.valueOf(fwd)) : new Hint(SECOND, "-" + back));
		}
	}

	/**
	 * "Click the button on time": the magenta pane in the top row marks the column; when the moving lime pane is in
	 * that column, its row's button (lime terracotta) is the one to click now.
	 */
	private static void melody(List<TermSlot> slots, Map<Integer, Hint> out) {
		int target = -1;
		for (TermSlot s : slots) if (s.index() < 9 && s.item().equals("magenta_stained_glass_pane")) target = s.index() % 9;
		for (TermSlot s : slots) {
			if (s.index() < 9 || !s.item().equals("lime_stained_glass_pane")) continue;
			int row = s.index() / 9;
			boolean now = s.index() % 9 == target;
			for (TermSlot b : slots) {
				if (b.index() / 9 == row && b.item().equals("lime_terracotta")) out.put(b.index(), new Hint(now ? NEXT : 0x50FFFFFF, now ? "NOW" : ""));
			}
			out.put(s.index(), new Hint(now ? NEXT : SECOND, ""));
		}
	}

	// ---- in the game -------------------------------------------------------------------------------------------

	public static Terminal terminal(Screen screen) {
		if (!SkyVisualsClient.cfg().dungeons.terminalHelper) return null;
		return parseTitle(ChatText.plain(screen.getTitle().getString()));
	}

	static List<TermSlot> read(AbstractContainerMenu menu) {
		List<TermSlot> out = new ArrayList<>();
		for (Slot s : menu.slots) {
			if (s.container instanceof Inventory || s.getItem().isEmpty()) continue;
			String id = BuiltInRegistries.ITEM.getKey(s.getItem().getItem()).getPath();
			out.add(new TermSlot(s.index, id, s.getItem().getCount(), ChatText.plain(s.getItem().getHoverName().getString()), s.getItem().hasFoil()));
		}
		return out;
	}

	/** Over the slots (pose at the menu corner): dim the rest, light up the answer. */
	public static void draw(GuiGraphicsExtractor g, Screen screen, AbstractContainerMenu menu) {
		Terminal term = terminal(screen);
		if (term == null) return;
		Map<Integer, Hint> hints = solve(term, read(menu));
		Font font = Minecraft.getInstance().font;
		for (Slot s : menu.slots) {
			if (s.container instanceof Inventory) continue;
			Hint h = hints.get(s.index);
			if (h == null) {
				g.fill(s.x, s.y, s.x + 16, s.y + 16, 0xB0101014);
				continue;
			}
			int edge = h.color() | 0xFF000000;
			g.fill(s.x, s.y, s.x + 16, s.y + 16, (h.color() & 0x00FFFFFF) | 0x50000000);
			g.fill(s.x, s.y, s.x + 16, s.y + 1, edge);
			g.fill(s.x, s.y + 15, s.x + 16, s.y + 16, edge);
			g.fill(s.x, s.y + 1, s.x + 1, s.y + 15, edge);
			g.fill(s.x + 15, s.y + 1, s.x + 16, s.y + 15, edge);
			if (!h.label().isEmpty()) {
				g.text(font, h.label(), s.x + 8 - font.width(h.label()) / 2, s.y + 4, 0xFFFFFFFF, true);
			}
		}
	}

	/** With "block wrong clicks": true for a click on a slot that is not part of the answer (order, panes, letter, colour). */
	public static boolean blocks(Screen screen, AbstractContainerMenu menu, Slot slot, ContainerInput input) {
		if (!SkyVisualsClient.cfg().dungeons.blockWrongClicks || slot == null || slot.container instanceof Inventory) return false;
		Terminal term = terminal(screen);
		if (term == null || term.kind() == Kind.RUBIX || term.kind() == Kind.MELODY) return false;
		Map<Integer, Hint> hints = solve(term, read(menu));
		if (term.kind() == Kind.ORDER) {
			return hints.isEmpty() || hints.keySet().iterator().next() != slot.index;
		}
		return !hints.containsKey(slot.index);
	}
}
