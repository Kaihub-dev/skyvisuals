package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.view.Freelook;
import dev.skyvisuals.view.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zoom, freelook and the blindness/darkness sky switch. Camera only. Target: {@link Camera} (26.2). */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	private Entity entity;

	/** Target: private {@code calculateFov(float)}, RETURN. Divides the field of view while zooming. */
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float skyvisuals$zoom(float fov, @Local(argsOnly = true) float partialTicks) {
		float d = Zoom.divisor(partialTicks);
		return d > 1.0F ? fov / d : fov;
	}

	/** Target: private {@code alignWithEntity(float)}, {@code Entity.getViewYRot(float)}: the freelook yaw. */
	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float skyvisuals$freelookYaw(Entity e, float partial, Operation<Float> original) {
		return Freelook.active() && e == Minecraft.getInstance().player ? Freelook.yaw() : original.call(e, partial);
	}

	/** Target: private {@code alignWithEntity(float)}, {@code Entity.getViewXRot(float)}: the freelook pitch. */
	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float skyvisuals$freelookPitch(Entity e, float partial, Operation<Float> original) {
		return Freelook.active() && e == Minecraft.getInstance().player ? Freelook.pitch() : original.call(e, partial);
	}

	/** Target: {@code extractRenderState(CameraRenderState, float)}, TAIL. Keeps the sky when blindness/darkness are hidden. */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void skyvisuals$effectSky(CameraRenderState state, float partial, CallbackInfo ci) {
		SkyVisualsConfig.Camera c = SkyVisualsClient.cfg().camera;
		if (!state.entityRenderState.doesMobEffectBlockSky || !(entity instanceof LivingEntity living)) return;
		state.entityRenderState.doesMobEffectBlockSky = living.hasEffect(MobEffects.BLINDNESS) && !c.hideBlindness
			|| living.hasEffect(MobEffects.DARKNESS) && !c.hideDarkness;
	}
}
