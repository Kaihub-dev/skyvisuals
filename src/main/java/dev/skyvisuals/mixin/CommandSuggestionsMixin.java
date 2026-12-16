package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.skyvisuals.chat.ChatStyler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import dev.skyvisuals.render.Draw;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Themed command usage hints (the grey syntax lines above the chat input), used with the rounded chat input.
 * <p>
 * Target class: {@link CommandSuggestions} (26.2), method {@code extractUsage(GuiGraphicsExtractor)}, call
 * {@code GuiGraphicsExtractor.fill(IIIII)} (one background per usage line).
 */
@Mixin(CommandSuggestions.class)
abstract class CommandSuggestionsMixin {
	@WrapWithCondition(method = "extractUsage",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private boolean skyvisuals$usageLine(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
		if (!ChatStyler.cfg().roundedInput) return true;
		Draw.panel(graphics, x0 - 2, y0, x1 - x0 + 4, y1 - y0, 5, ChatStyler.panelColor(), ChatStyler.borderColor());
		return false;
	}
}
