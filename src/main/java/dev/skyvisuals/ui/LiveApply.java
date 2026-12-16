package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.Fonts;
import dev.skyvisuals.settings.LiveEffect;
import dev.skyvisuals.sky.SkyboxManager;
import net.minecraft.client.Minecraft;

/** Makes a changed setting visible immediately. The bridge between the pure settings model and the game. */
public final class LiveApply {
	private LiveApply() {}

	public static void apply(LiveEffect effect) {
		Fonts.invalidate();
		Minecraft mc = Minecraft.getInstance();
		dev.skyvisuals.combat.HitEffects.applyHitColor();
		switch (effect) {
			case CHAT_REFLOW -> {
				if (mc.gui != null) mc.gui.hud.getChat().rescaleChat();
			}
			case SKY_RELOAD -> SkyboxManager.invalidate();
			case THEME -> Draw.applyTheme(ThemePalette.byName(SkyVisualsClient.cfg().theme.name));
			case FONT_RELOAD, NONE -> { }
		}
	}

	/** Everything at once, e.g. after "discard changes" or a reset. */
	public static void applyAll() {
		apply(LiveEffect.CHAT_REFLOW);
		apply(LiveEffect.SKY_RELOAD);
		apply(LiveEffect.THEME);
	}

	/** Reloads the fonts so a newly chosen custom TTF is read (fonts only, no full resource reload). */
	public static void reloadFonts() {
		dev.skyvisuals.render.FontQuality.reloadFonts();
	}
}
