package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyvisuals.view.Freelook;
import dev.skyvisuals.view.Zoom;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mouse look for freelook and zoom, and scroll-to-zoom. Target: {@link MouseHandler} (26.2). */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	/**
	 * Target: private {@code turnPlayer(double)}, {@code LocalPlayer.turn(double, double)}. While freelooking the mouse
	 * turns the camera, not the player; while zoomed the turn is scaled down.
	 */
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void skyvisuals$look(LocalPlayer player, double dx, double dy, Operation<Void> original) {
		if (Freelook.active()) {
			Freelook.turn(dx, dy);
			return;
		}
		double s = Zoom.zooming() ? Zoom.sensitivity() : 1.0;
		original.call(player, dx * s, dy * s);
	}

	/** Target: private {@code onScroll(long, double, double)}, HEAD. Scrolling while zooming changes the zoom. */
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$scrollZoom(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if (Zoom.scroll(yoffset)) ci.cancel();
	}
}
