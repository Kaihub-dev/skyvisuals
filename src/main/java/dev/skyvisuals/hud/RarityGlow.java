package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Soft glow behind items, colored by the SkyBlock rarity line at the bottom of their lore ("LEGENDARY SWORD"). */
public final class RarityGlow {
	public enum Rarity {
		COMMON(0xFFFFFF), UNCOMMON(0x55FF55), RARE(0x5555FF), EPIC(0xAA00AA), LEGENDARY(0xFFAA00), MYTHIC(0xFF55FF),
		DIVINE(0x55FFFF), SPECIAL(0xFF5555), VERY_SPECIAL(0xFF5555), ULTIMATE(0xAA0000), ADMIN(0xAA0000);

		public final int rgb;

		Rarity(int rgb) {
			this.rgb = rgb;
		}
	}

	/** The rarity word at the start of a lore line, optionally after a short marker (recombobulated items). */
	private static final Pattern LINE = Pattern.compile("^(?:\\S{1,2} )?(VERY SPECIAL|UNCOMMON|COMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)\\b");
	private static final Map<ItemStack, Rarity> CACHE = new WeakHashMap<>();
	private static final Rarity NONE = null;

	private RarityGlow() {}

	/** Rarity from plain lore lines, checking the last three non-empty ones. Pure (unit-tested). */
	public static Rarity fromLore(List<String> plainLines) {
		int checked = 0;
		for (int i = plainLines.size() - 1; i >= 0 && checked < 3; i--) {
			String line = plainLines.get(i).strip();
			if (line.isEmpty()) continue;
			checked++;
			Matcher m = LINE.matcher(line);
			if (m.find()) return Rarity.valueOf(m.group(1).replace(' ', '_'));
		}
		return NONE;
	}

	public static Rarity of(ItemStack stack) {
		if (stack.isEmpty()) return NONE;
		if (CACHE.containsKey(stack)) return CACHE.get(stack);
		ItemLore lore = stack.get(DataComponents.LORE);
		Rarity r = NONE;
		if (lore != null && !lore.lines().isEmpty()) {
			r = fromLore(lore.lines().stream().map(Component::getString).map(ChatText::plain).toList());
		}
		CACHE.put(stack, r);
		return r;
	}

	/** Draws the glow for a 16x16 item at (x, y); call before the item is drawn. */
	public static void draw(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		SkyVisualsConfig.Hud hud = SkyVisualsClient.cfg().hud;
		if (!hud.rarityBackgrounds) return;
		Rarity r = of(stack);
		if (r == null || r == Rarity.COMMON && !hud.rarityIncludeCommon) return;
		int color = 0xFF000000 | r.rgb;
		Draw.roundedRect(g, x - 1, y - 1, 18, 18, 4, Draw.withOpacity(color, hud.rarityOpacity * 0.35F));
		Draw.roundedRect(g, x + 1, y + 1, 14, 14, 4, Draw.withOpacity(color, hud.rarityOpacity * 0.55F));
	}

	public static void drawInHotbar(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (SkyVisualsClient.cfg().hud.rarityInHotbar) draw(g, stack, x, y);
	}
}
