package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.ui.InventoryScale;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Inventory size on window resize. Target class: {@link Minecraft} (26.2). Screen switching lives in {@link ScreenSwitchMixin}. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	/** Target: {@code resizeGui()}, {@code Window.calculateScale}: keeps the inventory scale while a container is open. */
	@ModifyExpressionValue(method = "resizeGui", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;calculateScale(IZ)I"))
	private int skyvisuals$resizeScale(int scale) {
		Minecraft mc = (Minecraft) (Object) this;
		return SkyVisualsClient.configManager() == null || mc.gui == null ? scale : InventoryScale.scaleFor(mc.gui.screen(), scale);
	}
}
