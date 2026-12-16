package dev.skyvisuals.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.Set;

/**
 * Slot locking and binding for the player's own inventory (any screen that shows it, including server menus).
 * <ul>
 * <li>Locked slots cannot be dropped (Q in the world or in a menu) and their item cannot be picked up, moved,
 * shift-clicked, number-key swapped or gathered by a double click. Tap the lock key over a slot to lock or unlock.</li>
 * <li>A bound pair joins an inventory slot and a hotbar slot: shift-click either one and the two swap (a vanilla
 * number-key swap, so it works on any server). With the lock key held, click one slot and then the other (or drag
 * between them) to bind; do it again, or click a bound slot with the key held, to unbind. A line above the slots
 * says what happened.</li>
 * </ul>
 * Slot numbers are the player inventory's: 0-8 hotbar, 9-35 the rest. Armor and offhand are left alone.
 */
public final class SlotLocks {
	public static final int HOTBAR = 9;
	public static final int SIZE = 36;
	private static final int LOCK_TINT = 0x55000000;
	private static final int BIND_COLOR = 0xFF2FB8FF;
	private static final int BIND_LIT = 0xFF9BE3FF;

	/** Read the hovered slot of a container screen (implemented by the screen mixin). */
	public interface Hovered {
		@Nullable
		Slot skyvisuals$hoveredSlot();
	}

	public static KeyMapping key;
	private static boolean keyHeld;
	private static int pressedOn = -1;
	private static boolean usedForBind;
	private static int dragFrom = -1;
	/** First slot of a two-click bind (key held, click one slot, then the other), or -1. */
	private static int pendingFrom = -1;
	private static boolean ownClick;
	private static String status = "";
	private static long statusUntil;

	private SlotLocks() {}

	private static String keyName() {
		return key == null ? "the lock key" : key.getTranslatedKeyMessage().getString();
	}

	private static void status(String text) {
		status = text;
		statusUntil = System.currentTimeMillis() + 3000;
	}

	/** Binds two slots the user picked and says what happened. */
	private static void link(int a, int b) {
		if ((a < HOTBAR) == (b < HOTBAR)) {
			status("Bind one hotbar slot to one inventory slot");
			return;
		}
		bind(cfg().binds, a, b);
		SkyVisualsClient.configManager().save();
		status(partner(cfg().binds, a) != null ? "Bound: shift-click either slot to swap" : "Unbound");
	}

	private static void unbind(int index) {
		cfg().binds.entrySet().removeIf(e -> e.getKey() == index || e.getValue() == index);
		SkyVisualsClient.configManager().save();
		status("Unbound");
	}

	private static SkyVisualsConfig.SlotLocks cfg() {
		return SkyVisualsClient.cfg().slotLocks;
	}

	/** Registers the slot lock key and returns the inventory key category. */
	public static KeyMapping.Category register() {
		KeyMapping.Category category = KeyMapping.Category.register(SkyVisualsClient.id("inventory"));
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyvisuals.slot_lock", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_L, category));
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				if (!cfg().enabled || !key.matches(event)) return true;
				if (!keyHeld) {
					keyHeld = true;
					usedForBind = false;
					pressedOn = inventoryIndex(hovered(s));
				}
				return false;
			});
			ScreenKeyboardEvents.afterKeyRelease(screen).register((s, event) -> {
				if (!key.matches(event)) return;
				keyHeld = false;
				int now = inventoryIndex(hovered(s));
				if (cfg().enabled && !usedForBind && pressedOn >= 0 && now == pressedOn) toggleLock(pressedOn);
				pressedOn = -1;
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
				if (!cfg().enabled || !keyHeld) {
					pendingFrom = -1;
					return true;
				}
				usedForBind = true;
				ownClick = true;
				int at = inventoryIndex(hovered(s));
				if (pendingFrom >= 0 && at >= 0 && at != pendingFrom) {
					link(pendingFrom, at);
					pendingFrom = -1;
				} else {
					dragFrom = at;
				}
				return false;
			});
			ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> {
				if (!ownClick) return true;
				ownClick = false;
				int from = dragFrom;
				dragFrom = -1;
				int to = inventoryIndex(hovered(s));
				if (from < 0 || to < 0) return false;
				if (to != from) link(from, to);
				else if (partner(cfg().binds, from) != null) unbind(from);
				else {
					pendingFrom = from;
					status((from < HOTBAR ? "Now hold " + keyName() + " and click an inventory slot" : "Now hold " + keyName() + " and click a hotbar slot"));
				}
				return false;
			});
			ScreenEvents.remove(screen).register(s -> {
				keyHeld = false;
				pressedOn = -1;
				dragFrom = -1;
				pendingFrom = -1;
				ownClick = false;
			});
		});
		return category;
	}

	public static @Nullable Slot hovered(Object screen) {
		return screen instanceof Hovered h ? h.skyvisuals$hoveredSlot() : null;
	}

	/** The player-inventory index (0-35) of a menu slot, or -1 for any other slot. */
	public static int inventoryIndex(@Nullable Slot slot) {
		if (slot == null || !(slot.container instanceof Inventory)) return -1;
		int i = slot.getContainerSlot();
		return i >= 0 && i < SIZE ? i : -1;
	}

	private static void toggleLock(int index) {
		Set<Integer> locked = cfg().locked;
		if (!locked.remove(index)) locked.add(index);
		SkyVisualsClient.configManager().save();
	}

	public static boolean locked(int index) {
		return index >= 0 && cfg().enabled && cfg().locked.contains(index);
	}

	// ---- clicks -------------------------------------------------------------------------------------------------

	/**
	 * Called before a container click is sent. Returns true when the click must not happen. A shift-click on a bound
	 * slot is turned into the swap here ({@code swap} sends it).
	 */
	public static boolean onClick(AbstractContainerMenu menu, @Nullable Slot slot, int button, ContainerInput input, SwapSender swap) {
		SkyVisualsConfig.SlotLocks c = cfg();
		if (!c.enabled) return false;
		int index = inventoryIndex(slot);
		if (input == ContainerInput.QUICK_MOVE && index >= 0) {
			Integer other = partner(c.binds, index);
			if (other != null && !c.locked.contains(index) && !c.locked.contains(other)) {
				int main = index >= HOTBAR ? index : other;
				int hotbar = index >= HOTBAR ? other : index;
				Slot mainSlot = index >= HOTBAR ? slot : find(menu, main);
				if (mainSlot != null) swap.send(mainSlot, hotbar);
				return true;
			}
		}
		if (blocks(c.locked, index, input, button)) return true;
		if (input == ContainerInput.PICKUP_ALL) {
			ItemStack carried = menu.getCarried();
			for (Slot s : menu.slots) {
				if (c.locked.contains(inventoryIndex(s)) && ItemStack.isSameItemSameComponents(s.getItem(), carried)) return true;
			}
		}
		return false;
	}

	/** Sends a number-key swap of {@code slot} with hotbar slot {@code hotbar}. */
	@FunctionalInterface
	public interface SwapSender {
		void send(Slot slot, int hotbar);
	}

	/** Whether a click on inventory slot {@code index} (-1: not the player's) is blocked by a lock. Pure. */
	public static boolean blocks(Set<Integer> locked, int index, ContainerInput input, int button) {
		if (input == ContainerInput.CLONE) return false;
		if (index >= 0 && locked.contains(index)) return true;
		return input == ContainerInput.SWAP && button >= 0 && button < HOTBAR && locked.contains(button);
	}

	/** Q in the world: the selected hotbar slot is locked. Shows why on the action bar. */
	public static boolean blocksDrop(Minecraft mc) {
		if (mc.player == null || !locked(mc.player.getInventory().getSelectedSlot())) return false;
		mc.player.sendOverlayMessage(Component.literal("This slot is locked (Sky Visuals)"));
		return true;
	}

	private static @Nullable Slot find(AbstractContainerMenu menu, int index) {
		for (Slot s : menu.slots) if (inventoryIndex(s) == index) return s;
		return null;
	}

	// ---- binding (pure, unit-tested) ----------------------------------------------------------------------------

	/** The slot bound to {@code index}, or null. Bindings are stored inventory slot (9-35) to hotbar slot (0-8). */
	public static @Nullable Integer partner(Map<Integer, Integer> binds, int index) {
		if (index >= HOTBAR) return binds.get(index);
		for (Map.Entry<Integer, Integer> e : binds.entrySet()) if (e.getValue() == index) return e.getKey();
		return null;
	}

	/**
	 * Binds {@code a} and {@code b} when one is a hotbar slot and the other is not; each slot keeps one binding, so
	 * older ones of either are dropped. Binding an already bound pair again unbinds it. Other pairs: nothing.
	 */
	public static void bind(Map<Integer, Integer> binds, int a, int b) {
		if (a < 0 || b < 0 || a >= SIZE || b >= SIZE || (a < HOTBAR) == (b < HOTBAR)) return;
		int main = Math.max(a, b);
		int hotbar = Math.min(a, b);
		boolean same = Integer.valueOf(hotbar).equals(binds.get(main));
		binds.remove(main);
		binds.values().removeIf(v -> v == hotbar);
		if (!same) binds.put(main, hotbar);
	}

	/** Drops slot numbers out of range and pairs that are not inventory-to-hotbar or share a hotbar slot. */
	public static void clean(Set<Integer> locked, Map<Integer, Integer> binds) {
		locked.removeIf(i -> i == null || i < 0 || i >= SIZE);
		java.util.Set<Integer> used = new java.util.HashSet<>();
		binds.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null || e.getKey() < HOTBAR || e.getKey() >= SIZE
			|| e.getValue() < 0 || e.getValue() >= HOTBAR || !used.add(e.getValue()));
	}

	// ---- drawing ------------------------------------------------------------------------------------------------

	/**
	 * Drawn over the slots (pose at the screen's top left): a padlock on locked slots, a frame on bound ones, a line
	 * to the partner of the hovered slot, and the line being dragged while binding.
	 */
	public static void draw(GuiGraphicsExtractor g, AbstractContainerMenu menu, @Nullable Slot hovered, int mouseX, int mouseY) {
		SkyVisualsConfig.SlotLocks c = cfg();
		if (!c.enabled) return;
		if (System.currentTimeMillis() < statusUntil) {
			var font = Minecraft.getInstance().font;
			int w = font.width(status) + 8;
			Draw.roundedRect(g, 0, -14, w, 12, 3, 0xC0000000);
			g.text(font, status, 4, -12, Draw.TEXT, false);
		}
		if (c.locked.isEmpty() && c.binds.isEmpty() && dragFrom < 0 && pendingFrom < 0) return;
		int hoveredIndex = inventoryIndex(hovered);
		Integer hoveredPartner = hoveredIndex >= 0 ? partner(c.binds, hoveredIndex) : null;
		Slot from = null;
		for (Slot s : menu.slots) {
			int i = inventoryIndex(s);
			if (i < 0) continue;
			if (c.locked.contains(i)) {
				g.fill(s.x, s.y, s.x + 16, s.y + 16, LOCK_TINT);
				padlock(g, s.x + 9, s.y + 8);
			}
			if (partner(c.binds, i) != null) {
				boolean lit = i == hoveredIndex || (hoveredPartner != null && hoveredPartner == i);
				Draw.roundedOutline(g, s.x - 1, s.y - 1, 18, 18, 3, lit ? BIND_LIT : BIND_COLOR);
				g.fill(s.x + 13, s.y, s.x + 16, s.y + 3, lit ? BIND_LIT : BIND_COLOR);
			}
			if (i == dragFrom || (dragFrom < 0 && i == pendingFrom)) from = s;
		}
		if (hoveredPartner != null && hovered != null) {
			Slot other = find(menu, hoveredPartner);
			if (other != null) line(g, hovered.x + 8, hovered.y + 8, other.x + 8, other.y + 8, BIND_COLOR);
		}
		if (from != null) line(g, from.x + 8, from.y + 8, mouseX, mouseY, Draw.ACCENT_BRIGHT | 0xFF000000);
	}

	private static void padlock(GuiGraphicsExtractor g, int x, int y) {
		int gold = 0xFFFFD24A;
		int dark = 0xFF3A2A00;
		// shackle
		g.fill(x + 1, y, x + 6, y + 1, gold);
		g.fill(x + 1, y, x + 2, y + 4, gold);
		g.fill(x + 5, y, x + 6, y + 4, gold);
		// body
		g.fill(x - 1, y + 3, x + 8, y + 9, dark);
		g.fill(x, y + 4, x + 7, y + 8, gold);
		g.fill(x + 3, y + 5, x + 4, y + 7, dark);
	}

	private static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int color) {
		float dx = x1 - x0;
		float dy = y1 - y0;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 1) return;
		g.pose().pushMatrix();
		g.pose().translate(x0, y0);
		g.pose().rotate((float) Math.atan2(dy, dx));
		Draw.roundedRect(g, 0, -1, len, 2, 1, color);
		g.pose().popMatrix();
	}
}
