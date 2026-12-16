package dev.skyvisuals.commands;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The !stats result as a small card in your chat: name and profile, Catacombs level and skill average coloured by how
 * high they are, every averaged skill, armor and equipment. Hovering the skills line shows the full skill names.
 */
public final class StatsCard {
	static final String RULE = "━".repeat(26);

	private StatsCard() {}

	public static Component of(SkyblockStats.Result r, List<String> armor, List<String> equipment) {
		MutableComponent card = Component.empty();
		card.append(Component.literal(RULE).withStyle(ChatFormatting.DARK_GRAY)).append("\n");
		card.append(Component.literal(" " + r.name()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
			.append(Component.literal("  " + r.profile()).withStyle(ChatFormatting.GRAY)).append("\n");
		card.append(label(" ☠ Catacombs "))
			.append(Component.literal(String.format(Locale.ROOT, "%.1f", r.catacombs())).withStyle(cataColor(r.catacombs()), ChatFormatting.BOLD))
			.append(label("   ✦ Skill avg "))
			.append(Component.literal(String.format(Locale.ROOT, "%.1f", r.skillAverage())).withStyle(skillColor(r.skillAverage()), ChatFormatting.BOLD))
			.append("\n");
		if (!r.skills().isEmpty()) {
			card.append(Component.literal(" " + skillLine(r.skills())).withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(skillHover(r.skills())))))).append("\n");
		}
		if (!armor.isEmpty()) card.append(label(" ⚔ Armor ")).append(Component.literal(String.join(", ", armor)).withStyle(ChatFormatting.AQUA)).append("\n");
		if (!equipment.isEmpty()) card.append(label(" ✧ Equipment ")).append(Component.literal(String.join(", ", equipment)).withStyle(ChatFormatting.LIGHT_PURPLE)).append("\n");
		if (r.note() != null) card.append(Component.literal(" " + r.note()).withStyle(ChatFormatting.YELLOW)).append("\n");
		card.append(Component.literal(RULE).withStyle(ChatFormatting.DARK_GRAY));
		return card;
	}

	private static MutableComponent label(String s) {
		return Component.literal(s).withStyle(ChatFormatting.GRAY);
	}

	/** Catacombs colour: red at 50, gold from 40, purple from 30, blue from 20, else green. Pure (unit-tested). */
	public static ChatFormatting cataColor(double level) {
		if (level >= 50) return ChatFormatting.RED;
		if (level >= 40) return ChatFormatting.GOLD;
		if (level >= 30) return ChatFormatting.DARK_PURPLE;
		if (level >= 20) return ChatFormatting.BLUE;
		return ChatFormatting.GREEN;
	}

	static ChatFormatting skillColor(double avg) {
		if (avg >= 50) return ChatFormatting.GOLD;
		if (avg >= 40) return ChatFormatting.DARK_PURPLE;
		if (avg >= 30) return ChatFormatting.BLUE;
		return ChatFormatting.GREEN;
	}

	/** "Far 60 · Min 54 · Com 60 ..." in the averaged-skill order. Pure (unit-tested). */
	public static String skillLine(Map<String, Integer> skills) {
		StringBuilder sb = new StringBuilder();
		for (String s : SkyblockStats.AVERAGE_SKILLS) {
			Integer lv = skills.get(s);
			if (lv == null) continue;
			if (!sb.isEmpty()) sb.append(" · ");
			sb.append(s.charAt(0)).append(s.substring(1, 3).toLowerCase(Locale.ROOT)).append(' ').append(lv);
		}
		return sb.toString();
	}

	private static String skillHover(Map<String, Integer> skills) {
		StringBuilder sb = new StringBuilder();
		for (String s : SkyblockStats.AVERAGE_SKILLS) {
			Integer lv = skills.get(s);
			if (lv == null) continue;
			if (!sb.isEmpty()) sb.append('\n');
			sb.append(s.charAt(0)).append(s.substring(1).toLowerCase(Locale.ROOT)).append(": ").append(lv);
		}
		return sb.toString();
	}
}
