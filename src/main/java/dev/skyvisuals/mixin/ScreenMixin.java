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
 * Inventory and chest animations slide, pop or fade in over a fraction of a
 * second. Purely a draw transform; slots and clicks are unchanged once the animation ends.
 * <p>
 * Target class: {@link Screen} (26.2), method
 * {@code extractRenderStateWithTooltipAndSubtitles(GuiGraphicsExtractor, int, int, float)}, from the container background
 * through its slots. Keep the full-screen dim layer and deferred tooltips fixed.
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
	private SkyVisualsConfig.OpenMotion skyvisuals$motion;

	@Unique
	private float skyvisuals$progress() {
		if (skyvisuals$openedAt == 0) skyvisuals$openedAt = Util.getMillis();
		float seconds = SkyVisualsClient.cfg().animations.inventoryOpenSeconds;
		float t = Math.min(1, (Util.getMillis() - skyvisuals$openedAt) / (seconds * 1000F));
		return dev.skyvisuals.anim.Easing.outCubic(t);
	}

	// The slot grid is drawn by each container's extractBackground, before the items.
	// Only the vanilla full-screen gradient within that pass needs an untransformed pose.
	@Inject(method = "extractTransparentBackground", at = @At("HEAD"))
	private void skyvisuals$startBackdrop(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!skyvisuals$animating) return;
		graphics.pose().pushMatrix();
		graphics.pose().identity();
	}

	@Inject(method = "extractTransparentBackground", at = @At("TAIL"))
	private void skyvisuals$endBackdrop(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (skyvisuals$animating) graphics.pose().popMatrix();
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"))
	private void skyvisuals$openStart(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		SkyVisualsConfig.Animations an = SkyVisualsClient.cfg().animations;
		skyvisuals$animating = false;
		if (!an.inventoryOpen || !((Object) this instanceof AbstractContainerScreen<?>)) return;
		boolean chest = (Object) this instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen;
		if (chest && !an.animateChests) return;
		skyvisuals$motion = chest ? an.chestMotion : an.inventoryMotion;
		float e = skyvisuals$progress();
		if (e >= 1) return;
		skyvisuals$animating = true;
		float scale = skyvisuals$motion.scale(e);
		float offset = skyvisuals$motion.offset(e);
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2F, height / 2F + offset);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-width / 2F, -height / 2F);
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", shift = At.Shift.AFTER))
	private void skyvisuals$openEnd(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!skyvisuals$animating) return;
		skyvisuals$animating = false;
		graphics.pose().popMatrix();
		float e = skyvisuals$progress();
		graphics.nextStratum();
		graphics.fill(0, 0, width, height, skyvisuals$motion.shade(e));
	}
}
