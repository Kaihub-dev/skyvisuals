package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * Inventory size: chests, the inventory and other container screens use their own GUI scale while open (like the
 * vanilla GUI Scale option, but only for those screens). Mouse input follows automatically because the game scales
 * it with the same value.
 */
public final class InventoryScale {
	private InventoryScale() {}

	/** GUI scale to use while {@code screen} is open, given the normal scale. */
	public static int scaleFor(Screen screen, int normal) {
		int wanted = SkyVisualsClient.cfg().hud.inventoryScale;
		if (wanted <= 0 || !(screen instanceof AbstractContainerScreen<?>)) return normal;
		Minecraft mc = Minecraft.getInstance();
		return mc.getWindow().calculateScale(wanted, mc.isEnforceUnicode());
	}

	/** Called when the screen changes: switches the window to the right scale before the new screen lays itself out. */
	public static void apply(Minecraft mc, Screen screen) {
		int normal = mc.getWindow().calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
		int scale = scaleFor(screen, normal);
		if (mc.getWindow().getGuiScale() != scale) mc.getWindow().setGuiScale(scale);
	}
}
