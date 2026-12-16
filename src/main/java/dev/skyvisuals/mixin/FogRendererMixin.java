package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skyvisuals.world.FogStyle;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

/**
 * Custom fog distance and color (above water and lava only). Visual only.
 * <p>
 * Target class: {@link FogRenderer} (26.2), method
 * {@code setupFog(Camera, int, DeltaTracker, float, ClientLevel)}, return value.
 */
@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	@ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
	private FogData skyvisuals$fog(FogData fog, @Local(argsOnly = true) Camera camera) {
		return FogStyle.apply(fog, camera);
	}
}
