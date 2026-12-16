package dev.skyvisuals.settings;

import dev.skyvisuals.config.FontPresets;
import dev.skyvisuals.config.SkyVisualsConfig;

/** The "Sky Visuals look" from the style reference, applied in one click from the About page. */
public final class StylePreset {
	private StylePreset() {}

	public static void apply(SkyVisualsConfig cfg) {
		SkyVisualsConfig.Chat c = cfg.chat;
		c.backgroundEnabled = true;
		c.backgroundColor = 0xFF1E1F24;
		c.backgroundOpacity = 0.85F;
		c.borderColor = 0x33FFFFFF;
		c.accentColor = 0xFF5B5470;
		c.cornerRadius = 10;
		c.fontFamily = FontPresets.SANS;
		c.roundedInput = true;
		c.tabsEnabled = true;

		SkyVisualsConfig.Hud h = cfg.hud;
		h.hotbarStyle = SkyVisualsConfig.HotbarStyle.ROUNDED;
		h.hotbarBackgroundColor = 0xFF1E1F24;
		h.hotbarOpacity = 0.85F;
		h.selectedSlotColor = 0xFF5B5470;
		h.borderColor = 0x55E6E6EA;
		h.cornerRadius = 10;
		h.hudFontFamily = FontPresets.SANS;

		cfg.skybox.enabled = true;
		cfg.skybox.mode = SkyVisualsConfig.SkyboxMode.PRESET;
		cfg.skybox.preset = SkyVisualsConfig.SkyPreset.SUNSET_CLOUDS;
	}
}
