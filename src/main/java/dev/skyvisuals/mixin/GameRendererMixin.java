package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.blur.MotionBlurRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Target class: {@link GameRenderer} (net.minecraft.client.renderer.GameRenderer, 26.2). */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/**
	 * Target: {@code renderItemInHand(CameraRenderState, float, Matrix4fc)}, call
	 * {@code GameRenderer.bobView(CameraRenderState, PoseStack)}. Skips walking bob for the hand/item only; the
	 * camera bob (vanilla View Bobbing option) is untouched.
	 */
	@WrapWithCondition(method = "renderItemInHand",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private boolean skyvisuals$handBob(GameRenderer self, CameraRenderState cameraState, PoseStack poseStack) {
		return SkyVisualsClient.cfg().itemAnimation.bobbing;
	}

	/**
	 * Target: {@code render(DeltaTracker, boolean)}, before {@code FogRenderer.endFrame()} — after the level and
	 * vanilla post effects are drawn, before the GUI. Applies motion blur, then the colour grade, to the world image only.
	 */
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
	private void skyvisuals$motionBlur(DeltaTracker deltaTracker, boolean advanceGameTime, CallbackInfo ci) {
		MotionBlurRenderer.afterWorld(advanceGameTime);
		dev.skyvisuals.Guard.run("colour grade", () -> dev.skyvisuals.blur.ColorGradeRenderer.afterWorld(true));
	}

	/**
	 * Target: private {@code bobHurt(CameraRenderState, PoseStack)}, local {@code tiltAmount}. Scales the damage tilt
	 * (0 = none) and optionally uses a softer ease-in-out curve. The camera only; nothing about damage changes.
	 */
	@ModifyVariable(method = "bobHurt", at = @At("STORE"), name = "tiltAmount")
	private float skyvisuals$hurtTilt(float tilt, @Local(argsOnly = true) CameraRenderState camera) {
		dev.skyvisuals.config.SkyVisualsConfig.Combat c = SkyVisualsClient.cfg().combat;
		if (c.hurtTilt == 1.0F && !c.smoothHurtTilt) return tilt;
		if (c.smoothHurtTilt) {
			var e = camera.entityRenderState;
			float t = e.hurtDuration <= 0 ? 0 : Math.max(0, e.hurtTime) / e.hurtDuration;
			float curve = (float) Math.sin(t * Math.PI) * (float) Math.sin(t * Math.PI);
			tilt = -curve * 14.0F * net.minecraft.client.Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
		}
		return tilt * c.hurtTilt;
	}

	/** Target: {@code renderLevel(DeltaTracker)}, local {@code portalIntensity}: no portal warp when it is hidden. */
	@ModifyVariable(method = "renderLevel", at = @At("STORE"), name = "portalIntensity")
	private float skyvisuals$portalWarp(float intensity) {
		return SkyVisualsClient.cfg().camera.hidePortalSwirl ? 0.0F : intensity;
	}

	/** Target: {@code renderLevel(DeltaTracker)}, local {@code nauseaIntensity}: no nausea warp when it is hidden. */
	@ModifyVariable(method = "renderLevel", at = @At("STORE"), name = "nauseaIntensity")
	private float skyvisuals$nauseaWarp(float intensity) {
		return SkyVisualsClient.cfg().camera.hideNausea ? 0.0F : intensity;
	}
}
