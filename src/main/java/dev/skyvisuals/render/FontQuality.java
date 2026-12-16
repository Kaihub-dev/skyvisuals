package dev.skyvisuals.render;

import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.FontPresets;
import dev.skyvisuals.mixin.MinecraftAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.Util;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/**
 * Keeps the bundled TTF fonts sharp. Minecraft hints and rasterizes a TTF at {@code size x oversample} pixels; when
 * the oversample equals the GUI scale every glyph texel lands on exactly one screen pixel, so hinting is kept and
 * nothing is resampled. When the GUI scale changes, only the fonts are reloaded (not all resources).
 */
public final class FontQuality {
	/** TTF providers created from Sky Visuals font definitions (their glyphs get a 1-pixel shadow). */
	public static final Set<TrueTypeGlyphProvider> OURS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
	private static volatile int loadedScale;
	private static boolean reloading;

	private FontQuality() {}

	/** Oversample for our fonts: the current GUI scale (at least 2 so text stays smooth at GUI scale 1). */
	public static int oversample() {
		int s = Math.max(2, Minecraft.getInstance().getWindow().getGuiScale());
		loadedScale = s;
		return s;
	}

	public static int lastOversample() {
		return loadedScale == 0 ? 2 : loadedScale;
	}

	/** Snap a shift so it moves glyphs by whole screen pixels. */
	public static float snap(float shift, float oversample) {
		return Math.round(shift * oversample) / oversample;
	}

	/** Called every client tick: reload fonts if the GUI scale changed while a bundled font is in use. */
	public static void tick(Minecraft mc) {
		if (reloading || loadedScale == 0 || mc.gui.overlay() != null) return;
		int now = Math.max(2, mc.getWindow().getGuiScale());
		if (now == loadedScale) return;
		boolean inUse = !FontPresets.DEFAULT.equals(SkyVisualsClient.cfg().chat.fontFamily)
			|| !FontPresets.DEFAULT.equals(SkyVisualsClient.cfg().hud.hudFontFamily);
		if (!inUse) return;
		reloadFonts();
	}

	/** Reloads only the font manager (fast, no loading screen). Also used by the "Reload fonts" button. */
	public static void reloadFonts() {
		Minecraft mc = Minecraft.getInstance();
		if (reloading) return;
		reloading = true;
		PreparableReloadListener.PreparationBarrier barrier = new PreparableReloadListener.PreparationBarrier() {
			@Override
			public <T> CompletableFuture<T> wait(T t) {
				return CompletableFuture.completedFuture(t);
			}
		};
		((MinecraftAccessor) mc).skyvisuals$fontManager()
			.reload(new PreparableReloadListener.SharedState(mc.getResourceManager()), Util.backgroundExecutor(), barrier, mc)
			.whenComplete((v, err) -> mc.execute(() -> {
				reloading = false;
				Fonts.invalidate();
				if (mc.gui != null) mc.gui.hud.getChat().rescaleChat();
				if (err != null) SkyVisualsClient.LOGGER.warn("Font reload failed", err);
			}));
	}
}
