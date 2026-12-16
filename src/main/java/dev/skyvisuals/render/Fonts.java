package dev.skyvisuals.render;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.FontPresets;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Maps font presets to the font definitions shipped in {@code assets/skyvisuals/font/} (TTF providers loaded by
 * Minecraft's own font manager). Resolution results are cached; call {@link #invalidate()} after settings change.
 */
public final class Fonts {
	private static final Map<String, FontDescription> CACHE = new HashMap<>();
	private static final Set<String> WARNED = new HashSet<>();

	private Fonts() {}

	public static FontDescription description(String family) {
		return CACHE.computeIfAbsent(family, f -> {
			FontPresets.Resolution r = FontPresets.resolve(f, SkyVisualsClient.configManager().assetDir(),
				SkyVisualsClient.cfg().chat.customFontPath);
			if (r.warning() != null && WARNED.add(r.warning())) SkyVisualsClient.LOGGER.warn(r.warning());
			return r.isVanilla() ? FontDescription.DEFAULT : new FontDescription.Resource(SkyVisualsClient.id(r.fontId()));
		});
	}

	public static MutableComponent literal(String text, String family) {
		FontDescription d = description(family);
		MutableComponent c = Component.literal(text);
		return d == FontDescription.DEFAULT ? c : c.withStyle(s -> s.withFont(d));
	}

	public static MutableComponent wrap(Component component, String family) {
		FontDescription d = description(family);
		MutableComponent c = Component.empty().append(component);
		return d == FontDescription.DEFAULT ? c : c.withStyle(s -> s.withFont(d));
	}

	public static void invalidate() {
		CACHE.clear();
		WARNED.clear();
	}
}
