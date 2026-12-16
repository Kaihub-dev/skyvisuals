package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Lower or hidden burning overlay. Target: {@link ScreenEffectRenderer} (26.2). */
@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
	/** Target: {@code submit}, the {@code submitFire} call: skipped when the fire height is 0. */
	@WrapWithCondition(method = "submit", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"))
	private boolean skyvisuals$fireShown(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite) {
		return SkyVisualsClient.cfg().camera.fireHeight > 0.0F;
	}

	/** Target: the fire geometry lambda in private static {@code submitFire}, the {@code -0.3F} vertical offset of each flame: lowered by the fire height. */
	@ModifyConstant(method = "lambda$submitFire$0", constant = @Constant(floatValue = -0.3F), require = 0)
	private static float skyvisuals$fireHeight(float y) {
		return y - (1.0F - SkyVisualsClient.cfg().camera.fireHeight) * 0.6F;
	}
}
