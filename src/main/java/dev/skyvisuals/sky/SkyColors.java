package dev.skyvisuals.sky;

import dev.skyvisuals.config.SkyVisualsConfig.SkyPreset;
import dev.skyvisuals.config.ThemePalette;

/** Approximate gradient stops (zenith, upper sky, warm band, horizon) of each built-in sky, for previews, fog and menus. */
public final class SkyColors {
	private SkyColors() {}

	public static int[] stops(SkyPreset p, ThemePalette t) {
		return switch (p) {
			case SUNSET_CLOUDS -> new int[] {t.skyTop, t.skyMid, t.skyWarm, t.skyHorizon};
			case NIGHT_STARFIELD -> new int[] {0xFF03040D, 0xFF080D1F, 0xFF0F142E, 0xFF1A1F3D};
			case AURORA -> new int[] {0xFF03040D, 0xFF3A2266, 0xFF1AB26E, 0xFF1A1F3D};
			case OVERCAST_STORM -> new int[] {0xFF2E3038, 0xFF42454C, 0xFF52555C, 0xFF66686E};
			case DESERT_DUSK -> new int[] {0xFF332E61, 0xFF8C526B, 0xFFE07A50, 0xFFF5C78C};
			case MORNING_MIST -> new int[] {0xFF6B9EE0, 0xFF94BDEB, 0xFFCCDBEB, 0xFFF2F2F0};
			case NEBULA -> new int[] {0xFF050510, 0xFF5C1A6B, 0xFF1F5C8C, 0xFF050510};
		};
	}

	public static int horizon(SkyPreset p, ThemePalette t) {
		return stops(p, t)[3];
	}
}
