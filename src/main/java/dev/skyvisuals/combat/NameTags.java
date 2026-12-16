package dev.skyvisuals.combat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.DamageStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Name tag changes, applied while the renderer reads an entity:
 * <ul>
 * <li>Damage styles: SkyBlock's floating damage numbers (armor stand names like "✧12,345✧") restyled.</li>
 * <li>Better name tags: players in their tab list colours (rank) with a ping dot.</li>
 * </ul>
 */
public final class NameTags {
	/** A damage tag: optional crit stars around digits and commas, maybe with a symbol after. */
	static final Pattern DAMAGE = Pattern.compile("^(✧)?([\\d,]{1,15})(✧)?[^\\w]{0,3}$");
	private static final int[] CRIT_GRADIENT = {0xFFFFFF, 0xFFF2A0, 0xFFD24A, 0xFFAA00, 0xFF7A1A};

	private NameTags() {}

	/** The name tag to show instead, or null to keep it. */
	public static Component replace(Entity entity, Component tag) {
		if (tag == null) return null;
		SkyVisualsConfig cfg = SkyVisualsClient.cfg();
		if (entity instanceof ArmorStand && cfg.combat.restyleSkyBlockDamage) return damage(ChatText.plain(tag.getString()), cfg.combat.damageStyle);
		if (entity instanceof Player player && cfg.hud.betterNametags) return player(player);
		return null;
	}

	private static Component player(Player player) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() == null) return null;
		PlayerInfo info = mc.getConnection().getPlayerInfo(player.getUUID());
		if (info == null) return null;
		MutableComponent out = mc.gui.hud.getTabList().getNameForDisplay(info).copy();
		int ping = info.getLatency();
		if (ping > 0) out.append(Component.literal(" ●").withColor(pingColor(ping)));
		return out;
	}

	public static int pingColor(int ms) {
		return ms < 100 ? 0x55FF55 : ms < 200 ? 0xFFFF55 : ms < 400 ? 0xFFAA00 : 0xFF5555;
	}

	/** A restyled SkyBlock damage tag, or null when the text is not one. Pure (unit-tested). */
	public static Component damage(String plain, DamageStyle style) {
		Matcher m = DAMAGE.matcher(plain.strip());
		if (!m.matches() || style == DamageStyle.CLASSIC) return null;
		long value;
		try {
			value = Long.parseLong(m.group(2).replace(",", ""));
		} catch (NumberFormatException e) {
			return null;
		}
		boolean crit = m.group(1) != null || m.group(3) != null;
		String number = HitEffects.format(value);
		if (style == DamageStyle.SIZE_COLORS) {
			return Component.literal(crit ? number + "!" : number).withColor(sizeColor(value));
		}
		if (!crit) return Component.literal(number).withColor(0xBBBBBB);
		String text = "✧ " + number + " ✧";
		MutableComponent out = Component.empty();
		for (int i = 0; i < text.length(); i++) {
			out.append(Component.literal(String.valueOf(text.charAt(i))).withColor(CRIT_GRADIENT[i * CRIT_GRADIENT.length / text.length()]));
		}
		return out;
	}

	/** Colour by size: white, yellow, gold, red, pink from under 1k to a million and up. Pure. */
	public static int sizeColor(double value) {
		return value < 1_000 ? 0xFFFFFF : value < 10_000 ? 0xFFFF55 : value < 100_000 ? 0xFFAA00 : value < 1_000_000 ? 0xFF5555 : 0xFF55FF;
	}
}
