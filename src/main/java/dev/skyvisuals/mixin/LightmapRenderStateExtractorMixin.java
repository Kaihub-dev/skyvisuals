package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fullbright and the darkness pulse switch. Lightmap values only. Target: {@link LightmapRenderStateExtractor} (26.2). */
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
	/** Target: {@code extract(LightmapRenderState, float)}, the darkness effect blend factor: 0 when darkness is hidden. */
	@ModifyExpressionValue(method = "extract", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float skyvisuals$noDarkness(float factor) {
		return SkyVisualsClient.cfg().camera.hideDarkness ? 0.0F : factor;
	}

	/** Target: {@code extract(LightmapRenderState, float)}, TAIL. Fullbright lights everything like full night vision. */
	@Inject(method = "extract", at = @At("TAIL"))
	private void skyvisuals$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (SkyVisualsClient.cfg().camera.fullbright && state.needsUpdate) state.nightVisionEffectIntensity = 1.0F;
	}
}
