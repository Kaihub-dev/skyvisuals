package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.brigadier.suggestion.Suggestion;
import dev.skyvisuals.chat.ChatStyler;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Themed command suggestion list (the popup when typing "/"), used when the rounded chat input is on: one rounded
 * panel in the chat colors, an accent highlight on the selected row and small markers when the list scrolls.
 * <p>
 * Target class: {@code net.minecraft.client.gui.components.CommandSuggestions$SuggestionsList} (26.2),
 * method {@code extractRenderState(GuiGraphicsExtractor, int, int)}.
 */
@Mixin(targets = "net.minecraft.client.gui.components.CommandSuggestions$SuggestionsList")
abstract class CommandSuggestionsListMixin {
	@Shadow
	@Final
	private Rect2i rect;

	@Shadow
	@Final
	private List<Suggestion> suggestionList;

	@Shadow
	private int offset;

	@Shadow
	private int current;

	/**
	 * Every {@code GuiGraphicsExtractor.fill} in the method (row backgrounds and the dotted scroll markers): skipped
	 * when themed.
	 */
	@WrapWithCondition(method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private boolean skyvisuals$fill(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
		if (!ChatStyler.cfg().roundedInput) return true;
		return false;
	}

	/** {@code GuiGraphicsExtractor.text(Font, String, int, int, int)} color: white when selected, theme grey otherwise. */
	@ModifyArg(method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"),
		index = 4)
	private int skyvisuals$textColor(int color) {
		if (!ChatStyler.cfg().roundedInput) return color;
		return color == -256 ? 0xFFFFFFFF : Draw.TEXT_DIM;
	}

	/** HEAD: the rounded panel and selection, drawn before the text so they sit under it. */
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void skyvisuals$panel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		int rows = rect.getHeight() / 12; // vanilla sizes the list as visible rows x 12
		if (!ChatStyler.cfg().roundedInput || rows == 0) return;
		int x = rect.getX() - 3;
		int y = rect.getY() - 3;
		int w = rect.getWidth() + 6;
		int h = rows * 12 + 6;
		Draw.panel(graphics, x, y, w, h, Math.min(ChatStyler.cfg().cornerRadius, 8),
			Draw.withOpacity(ChatStyler.cfg().backgroundColor | 0xFF000000, 0.97f), ChatStyler.borderColor());
		int sel = current - offset;
		if (sel >= 0 && sel < rows) {
			Draw.roundedRect(graphics, rect.getX() - 1, rect.getY() + 12 * sel, rect.getWidth() + 2, 12, 4, ChatStyler.accent() | 0xFF000000);
		}
		int accent = Draw.lerpColor(ChatStyler.accent() | 0xFF000000, 0xFFFFFFFF, 0.4f);
		int cx = rect.getX() + rect.getWidth() / 2;
		if (offset > 0) Draw.roundedRect(graphics, cx - 8, y + 1, 16, 2, 1, accent);
		if (suggestionList.size() > offset + rows) Draw.roundedRect(graphics, cx - 8, y + h - 3, 16, 2, 1, accent);
	}
}
