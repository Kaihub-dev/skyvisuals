package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Menu button sounds: Minecraft's click, none, or another short sound, at a chosen volume. */
public final class ClickSounds {
	private ClickSounds() {}

	/** Plays the chosen click. Returns false when Minecraft's own click should play unchanged. */
	public static boolean play(SoundManager sounds) {
		SkyVisualsConfig.Visuals v = SkyVisualsClient.cfg().visuals;
		if (v.clickSound == SkyVisualsConfig.ClickSound.VANILLA && v.clickVolume >= 1.0F) return false;
		if (v.clickSound == SkyVisualsConfig.ClickSound.OFF || v.clickVolume <= 0.0F) return true;
		sounds.play(SimpleSoundInstance.forUI(event(v.clickSound), pitch(v.clickSound), v.clickVolume));
		return true;
	}

	static SoundEvent event(SkyVisualsConfig.ClickSound sound) {
		return switch (sound) {
			case SOFT -> SoundEvents.UI_BUTTON_CLICK.value();
			case WOOD -> SoundEvents.WOODEN_BUTTON_CLICK_ON;
			case TICK -> SoundEvents.NOTE_BLOCK_HAT.value();
			case PLING -> SoundEvents.NOTE_BLOCK_PLING.value();
			case BELL -> SoundEvents.NOTE_BLOCK_BELL.value();
			case CHIME -> SoundEvents.AMETHYST_BLOCK_CHIME;
			default -> SoundEvents.UI_BUTTON_CLICK.value();
		};
	}

	static float pitch(SkyVisualsConfig.ClickSound sound) {
		return switch (sound) {
			case SOFT -> 1.6F;
			case TICK, PLING -> 1.5F;
			case BELL -> 1.2F;
			default -> 1.0F;
		};
	}
}
