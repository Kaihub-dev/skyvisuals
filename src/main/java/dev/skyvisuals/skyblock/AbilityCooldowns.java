package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SkyBlock ability cooldowns on the hotbar. An item's ability name and cooldown come from its lore
 * ({@code Ability: Name RIGHT CLICK}, {@code Cooldown: 30s}); a use is seen in the action bar
 * ({@code -150 Mana (Name)}) and corrected by the server's {@code This ability is on cooldown for 3s.} message.
 * Drawn as a sweep over the slot like vanilla item cooldowns. Read-only: it never uses or blocks an ability.
 */
public final class AbilityCooldowns {
	private static final Pattern ABILITY = Pattern.compile("^Ability: (.+?)\\s+(?:RIGHT CLICK|LEFT CLICK|SNEAK RIGHT CLICK|SNEAK LEFT CLICK|SNEAK|RIGHT|LEFT)?\\s*$");
	private static final Pattern COOLDOWN = Pattern.compile("^Cooldown: ([0-9.]+)s");
	private static final Pattern MANA_USE = Pattern.compile("-[0-9,]+ Mana \\(([^)]+)\\)");
	private static final Pattern ON_COOLDOWN = Pattern.compile("This ability is on cooldown for ([0-9.]+)s");
	/** Ability name (lower case) to the time its cooldown ends, in ms. */
	private static final Map<String, Long> READY_AT = new ConcurrentHashMap<>();
	/** Ability name (lower case) to its full cooldown in ms (for the sweep size). */
	private static final Map<String, Long> LENGTH = new ConcurrentHashMap<>();
	private static final Map<ItemStack, Ability> CACHE = new WeakHashMap<>();
	private static final Ability NONE = new Ability("", 0);

	private AbilityCooldowns() {}

	/** An item ability: name and cooldown in seconds (0 when it has none). */
	public record Ability(String name, double cooldown) {}

	/** Reads the ability from plain lore lines. Pure (unit-tested). */
	public static Ability parse(List<String> lore) {
		String name = null;
		double cd = 0;
		for (String raw : lore) {
			String line = raw.trim();
			Matcher a = ABILITY.matcher(line);
			if (name == null && a.find()) name = a.group(1).trim();
			Matcher c = COOLDOWN.matcher(line);
			if (name != null && c.find()) {
				cd = Double.parseDouble(c.group(1));
				break;
			}
		}
		return name == null ? NONE : new Ability(name, cd);
	}

	/** Ability name in an action bar like {@code -150 Mana (Wither Impact)}, or null. Pure (unit-tested). */
	public static String usedAbility(String actionBar) {
		Matcher m = MANA_USE.matcher(actionBar);
		return m.find() ? m.group(1).trim() : null;
	}

	/** Seconds left in the server's cooldown message, or -1. Pure (unit-tested). */
	public static double cooldownMessage(String chat) {
		Matcher m = ON_COOLDOWN.matcher(chat);
		return m.find() ? Double.parseDouble(m.group(1)) : -1;
	}

	public static Ability of(ItemStack stack) {
		if (stack.isEmpty()) return NONE;
		synchronized (CACHE) {
			Ability a = CACHE.get(stack);
			if (a != null) return a;
			ItemLore lore = stack.get(DataComponents.LORE);
			a = lore == null ? NONE : parse(lore.lines().stream().map(Component::getString).map(ChatText::plain).toList());
			CACHE.put(stack, a);
			return a;
		}
	}

	private static boolean enabled() {
		return SkyVisualsClient.cfg().skyblock.abilityCooldowns;
	}

	/** Action bar and chat messages from the server. */
	public static void onMessage(Component message, boolean overlay) {
		if (!enabled()) return;
		String text = ChatText.plain(message.getString());
		long now = Util.getMillis();
		if (overlay) {
			String used = usedAbility(text);
			if (used != null) start(used, now);
			return;
		}
		double left = cooldownMessage(text);
		var player = net.minecraft.client.Minecraft.getInstance().player;
		if (left >= 0 && player != null) {
			Ability held = of(player.getMainHandItem());
			if (!held.name().isEmpty()) {
				String key = held.name().toLowerCase(Locale.ROOT);
				READY_AT.put(key, now + Math.round(left * 1000));
				LENGTH.putIfAbsent(key, Math.round(Math.max(left, held.cooldown()) * 1000));
			}
		}
	}

	/** Starts the cooldown of an ability by name, using the cooldown from a hotbar item that has it. */
	static void start(String ability, long now) {
		var player = net.minecraft.client.Minecraft.getInstance().player;
		if (player == null) return;
		for (int i = 0; i < 9; i++) {
			Ability a = of(player.getInventory().getItem(i));
			if (a.cooldown() > 0 && a.name().equalsIgnoreCase(ability)) {
				long ms = Math.round(a.cooldown() * 1000);
				String key = a.name().toLowerCase(Locale.ROOT);
				READY_AT.put(key, now + ms);
				LENGTH.put(key, ms);
				return;
			}
		}
	}

	/** Remaining fraction 0..1 of an ability's cooldown at a time. Pure apart from the shared map (unit-tested). */
	public static float remaining(String ability, long now) {
		String key = ability.toLowerCase(Locale.ROOT);
		Long end = READY_AT.get(key);
		Long len = LENGTH.get(key);
		if (end == null || len == null || len <= 0 || now >= end) return 0;
		return Math.min(1, (end - now) / (float) len);
	}

	/** Test hook: set a cooldown directly. */
	public static void set(String ability, long now, long lengthMs) {
		String key = ability.toLowerCase(Locale.ROOT);
		READY_AT.put(key, now + lengthMs);
		LENGTH.put(key, lengthMs);
	}

	/** Draws the cooldown sweep over a 16x16 hotbar item at (x, y); call after the item. */
	public static void draw(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (!enabled() || stack.isEmpty()) return;
		Ability a = of(stack);
		if (a.name().isEmpty()) return;
		float left = remaining(a.name(), Util.getMillis());
		if (left <= 0) return;
		int top = y + Math.round(16 * (1 - left));
		g.fill(x, top, x + 16, y + 16, 0x7FFFFFFF);
		if (SkyVisualsClient.cfg().skyblock.abilityCooldownText) {
			long ms = READY_AT.get(a.name().toLowerCase(Locale.ROOT)) - Util.getMillis();
			String s = ms >= 10_000 ? (ms / 1000) + "" : String.format(Locale.ROOT, "%.1f", ms / 1000.0);
			var font = net.minecraft.client.Minecraft.getInstance().font;
			g.text(font, s, x + 8 - font.width(s) / 2, y + 4, 0xFFFFFFFF, true);
		}
	}
}
