package dev.skyvisuals.config;

import java.util.Locale;

/**
 * Global color themes. A theme drives the settings screen colors directly and, when chosen, copies its colors into
 * the chat, hotbar and info panel options and picks the matching sky preset. Users can then override any color.
 * Pure Java (unit-tested).
 */
public enum ThemePalette {
	SUNSET(0xFF1E1F24, 0x33FFFFFF, 0xFF5B5470, 0xFF8E84B0, 0xFFE6E6EA, 0xFF9A9AA6, 0x55E6E6EA,
		SkyVisualsConfig.SkyPreset.SUNSET_CLOUDS,
		0xFF1A2B6B, 0xFF664A8C, 0xFFDB6B5C, 0xFFFFD773),
	NIGHT(0xFF14182A, 0x3394A8FF, 0xFF34477A, 0xFF6C86D8, 0xFFE2E8F6, 0xFF8C96B4, 0x5594A8FF,
		SkyVisualsConfig.SkyPreset.NIGHT_STARFIELD,
		0xFF060A1C, 0xFF14204A, 0xFF3A3F7A, 0xFF7A86C8),
	MONO(0xFF1C1C1C, 0x33FFFFFF, 0xFF505050, 0xFF9A9A9A, 0xFFEDEDED, 0xFF9C9C9C, 0x55EDEDED,
		SkyVisualsConfig.SkyPreset.OVERCAST_STORM,
		0xFF2E3136, 0xFF575B62, 0xFF8A8E95, 0xFFC4C7CC);

	public final int panel;
	public final int border;
	public final int accent;
	public final int accentBright;
	public final int text;
	public final int textDim;
	public final int hudBorder;
	public final SkyVisualsConfig.SkyPreset skyPreset;
	/** Sky gradient: zenith, upper sky, warm band, horizon. Used by the Sunset Clouds shader. */
	public final int skyTop;
	public final int skyMid;
	public final int skyWarm;
	public final int skyHorizon;

	ThemePalette(int panel, int border, int accent, int accentBright, int text, int textDim, int hudBorder,
			SkyVisualsConfig.SkyPreset skyPreset, int skyTop, int skyMid, int skyWarm, int skyHorizon) {
		this.panel = panel;
		this.border = border;
		this.accent = accent;
		this.accentBright = accentBright;
		this.text = text;
		this.textDim = textDim;
		this.hudBorder = hudBorder;
		this.skyPreset = skyPreset;
		this.skyTop = skyTop;
		this.skyMid = skyMid;
		this.skyWarm = skyWarm;
		this.skyHorizon = skyHorizon;
	}

	public static ThemePalette byName(String name) {
		if (name != null) {
			for (ThemePalette t : values()) if (t.name().equals(name.trim().toUpperCase(Locale.ROOT))) return t;
		}
		return SUNSET;
	}

	/** Copy this theme's colors into every themed option and select its sky preset (does not enable the sky). */
	public void applyTo(SkyVisualsConfig cfg) {
		cfg.theme.custom = false;
		cfg.theme.name = name();
		cfg.chat.backgroundColor = panel;
		cfg.chat.borderColor = border;
		cfg.chat.accentColor = accent;
		cfg.hud.hotbarBackgroundColor = panel;
		cfg.hud.selectedSlotColor = accent;
		cfg.hud.borderColor = hudBorder;
		cfg.skybox.preset = skyPreset;
	}
}
