package dev.skyvisuals.mixin;

import dev.skyvisuals.inventory.TooltipCopy;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Where the last tooltip was drawn, for the copy-tooltip key ({@link TooltipCopy}).
 * <p>
 * Target class: {@link TooltipRenderUtil} (26.2), static
 * {@code extractTooltipBackground(GuiGraphicsExtractor, int, int, int, int, Identifier)}, HEAD.
 */
@Mixin(TooltipRenderUtil.class)
abstract class TooltipRenderUtilMixin {
	@Inject(method = "extractTooltipBackground", at = @At("HEAD"))
	private static void skyvisuals$bounds(GuiGraphicsExtractor graphics, int x, int y, int w, int h, @Nullable Identifier style, CallbackInfo ci) {
		TooltipCopy.recordBounds(graphics, x, y, w, h);
	}
}
