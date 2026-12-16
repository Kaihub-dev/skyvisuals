package dev.skyvisuals.mixin;

import dev.skyvisuals.Guard;
import dev.skyvisuals.ui.ClickSounds;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menu click sound ({@link ClickSounds}).
 * <p>
 * Target class: {@link AbstractWidget} (26.2), static {@code playButtonClickSound(SoundManager)}, HEAD: every button,
 * slider and tab click goes through it.
 */
@Mixin(AbstractWidget.class)
abstract class AbstractWidgetMixin {
	@Inject(method = "playButtonClickSound", at = @At("HEAD"), cancellable = true)
	private static void skyvisuals$clickSound(SoundManager sounds, CallbackInfo ci) {
		if (Guard.call("click sound", () -> ClickSounds.play(sounds), false)) ci.cancel();
	}
}
