package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import dev.skyvisuals.perf.Culling;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Performance: FPS cap while the window is in the background. Target: {@link FramerateLimitTracker} (26.2). */
@Mixin(FramerateLimitTracker.class)
abstract class FramerateLimitTrackerMixin {
	@ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
	private int skyvisuals$backgroundFps(int limit) {
		return Culling.framerateLimit(limit);
	}
}
