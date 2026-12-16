package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * In a dungeon, a plain chest ("Chest" / "Large Chest", the secret chests) that opens with something in it is closed
 * again a moment later, so you can keep moving. Menus with other titles (blessings, rewards, terminals) are left alone.
 */
public final class AutoCloseChests {
	/** Ticks to wait after the items arrive, so the server has sent the chest's contents. */
	static final int DELAY = 2;
	private static Screen seen;
	private static int ticks;

	private AutoCloseChests() {}

	/** Whether a menu title is a plain chest. Pure (unit-tested). */
	static boolean plainChest(String title) {
		String t = title.strip();
		return t.equals("Chest") || t.equals("Large Chest");
	}

	public static void tick(Minecraft mc) {
		Screen screen = mc.gui.screen();
		if (!SkyVisualsClient.cfg().dungeons.autoCloseChests || !(screen instanceof ContainerScreen chest) || mc.player == null) {
			seen = null;
			return;
		}
		if (screen != seen) {
			seen = screen;
			ticks = 0;
		}
		if (!plainChest(ChatText.plain(chest.getTitle().getString())) || !DungeonFloor.inDungeon(mc)) return;
		boolean hasItem = false;
		for (Slot s : chest.getMenu().slots) {
			if (!(s.container instanceof Inventory) && !s.getItem().isEmpty()) {
				hasItem = true;
				break;
			}
		}
		if (!hasItem) return;
		if (++ticks >= DELAY) {
			mc.player.closeContainer();
			seen = null;
		}
	}
}
