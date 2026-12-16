package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.ui.InventoryScale;
import dev.skyvisuals.ui.MainMenuScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom main menu and inventory size. Target class: {@link Gui} (26.2), which owns the current screen. */
@Mixin(Gui.class)
abstract class ScreenSwitchMixin {
	/** Target: {@code setScreen(Screen)}, argument at HEAD. Swaps the vanilla title screen for the custom menu. */
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen skyvisuals$mainMenu(Screen screen) {
		if (screen instanceof TitleScreen && !MainMenuScreen.showVanilla && SkyVisualsClient.configManager() != null
				&& SkyVisualsClient.cfg().mainMenu.enabled) {
			return new MainMenuScreen();
		}
		return screen;
	}

	/**
	 * Target: {@code setScreen(Screen)}, where {@code this.screen} is assigned (the final screen is known, before it
	 * is laid out). Switches to the inventory GUI scale for container screens and back for everything else.
	 */
	@Inject(method = "setScreen", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;screen:Lnet/minecraft/client/gui/screens/Screen;",
		opcode = Opcodes.PUTFIELD))
	private void skyvisuals$inventoryScale(Screen screen, CallbackInfo ci) {
		if (SkyVisualsClient.configManager() != null) InventoryScale.apply(Minecraft.getInstance(), screen);
	}
}
