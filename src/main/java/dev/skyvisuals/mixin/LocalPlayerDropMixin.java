package dev.skyvisuals.mixin;

import dev.skyvisuals.inventory.SlotLocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Locked hotbar slots cannot be dropped with Q. Target class: {@link LocalPlayer} (26.2). */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerDropMixin {
	/** Target: {@code drop(boolean)}, HEAD (cancellable): the drop key in the world, for the selected hotbar slot. */
	@Inject(method = "drop", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$lockedDrop(boolean all, CallbackInfoReturnable<Boolean> cir) {
		if (SlotLocks.blocksDrop(Minecraft.getInstance())) cir.setReturnValue(false);
	}
}
