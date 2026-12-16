package dev.skyvisuals.mixin;

import dev.skyvisuals.skyblock.LeapMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom leap menu: no chest texture behind the cards. Target class: {@link ContainerScreen} (26.2). */
@Mixin(ContainerScreen.class)
abstract class ContainerScreenMixin {
	/** Target: {@code extractBackground(GuiGraphicsExtractor, int, int, float)}, HEAD (cancellable). */
	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$leapBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (LeapMenu.handles((Screen) (Object) this)) ci.cancel();
	}
}
