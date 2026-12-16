package dev.skyvisuals.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyvisuals.ui.Figure;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.GuiSkinRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Armor on Sky Visuals menu figures. Target: {@link GuiSkinRenderer} {@code renderToTexture} (26.2), at its end: the
 * armor is submitted into the same picture with the body's pose and drawn with it. Other skins are untouched.
 */
@Mixin(GuiSkinRenderer.class)
abstract class GuiSkinRendererMixin {
	@Inject(method = "renderToTexture(Lnet/minecraft/client/renderer/state/gui/pip/GuiSkinRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V",
		at = @At("TAIL"))
	private void skyvisuals$armor(GuiSkinRenderState state, PoseStack pose, SubmitNodeCollector collector, CallbackInfo ci) {
		dev.skyvisuals.Guard.run("menu figure armor and cosmetics", () -> Figure.renderExtras(state.playerModel(), pose, collector));
	}
}
