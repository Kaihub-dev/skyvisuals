package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inventory open animation: container screens slide up, grow slightly and fade in from dark over a fraction of a
 * second. Purely a draw transform; slots and clicks are unchanged once the animation ends.
 * <p>
 * Target class: {@link Screen} (26.2), method
 * {@code extractRenderStateWithTooltipAndSubtitles(GuiGraphicsExtractor, int, int, float)}, HEAD and TAIL.
 */
@Mixin(Screen.class)
abstract class ScreenMixin {
	@Shadow
	public int width;

	@Shadow
	public int height;

	@Unique
	private long skyvisuals$openedAt;

	@Unique
	private boolean skyvisuals$animating;

	@Unique
	private float skyvisuals$progress() {
		if (skyvisuals$openedAt == 0) skyvisuals$openedAt = Util.getMillis();
		float seconds = SkyVisualsClient.cfg().animations.inventoryOpenSeconds;
		float t = Math.min(1, (Util.getMillis() - skyvisuals$openedAt) / (seconds * 1000F));
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"))
	private void skyvisuals$openStart(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		SkyVisualsConfig.Animations an = SkyVisualsClient.cfg().animations;
		skyvisuals$animating = false;
		if (!an.inventoryOpen || !((Object) this instanceof AbstractContainerScreen<?>)) return;
		float e = skyvisuals$progress();
		if (e >= 1) return;
		skyvisuals$animating = true;
		float scale = 0.94F + 0.06F * e;
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2F, height / 2F + (1 - e) * 10F);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-width / 2F, -height / 2F);
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
	private void skyvisuals$openEnd(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!skyvisuals$animating) return;
		graphics.pose().popMatrix();
		float e = skyvisuals$progress();
		graphics.nextStratum();
		graphics.fill(0, 0, width, height, (int) ((1 - e) * 170) << 24);
	}
}
