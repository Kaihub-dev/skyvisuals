package dev.skyvisuals.mixin;

import dev.skyvisuals.combat.CustomSounds;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mutes vanilla player attack sounds when a custom hit sound replaces them. Target: {@link SoundManager#play} (26.2). */
@Mixin(SoundManager.class)
abstract class SoundManagerMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$muteAttack(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (dev.skyvisuals.Guard.call("custom sounds", () -> CustomSounds.muted(sound), false)) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
	}
}
