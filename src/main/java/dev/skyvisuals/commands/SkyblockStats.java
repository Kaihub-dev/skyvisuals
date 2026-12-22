package dev.skyvisuals.commands;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns Hypixel API v2 responses into a small stats summary. Pure Java (unit-tested with fixture JSON).
 * Field paths (checked against several open-source SkyBlock tools, 2026-11):
 * {@code profiles[].selected}, {@code profiles[].members[uuid].player_data.experience.SKILL_*},
 * {@code members[uuid].dungeons.dungeon_types.catacombs.experience},
 * {@code members[uuid].dungeons.dungeon_types.(master_)catacombs.tier_completions},
 * {@code members[uuid].inventory.inv_armor.data}, {@code members[uuid].inventory.equipment_contents.data}.
 */
public final class SkyblockStats {
	/** Catacombs XP per level 1-50, from the SkyBlock wiki "Dungeoneering/Leveling Rewards" table (2026-11). */
	static final long[] CATACOMBS_XP = {50, 75, 110, 160, 230, 330, 470, 670, 950, 1340, 1890, 2665, 3760, 5260, 7380, 10300,
		14400, 20000, 27600, 38000, 52500, 71500, 97000, 132000, 180000, 243000, 328000, 445000, 600000, 800000, 1065000,
		1410000, 1900000, 2500000, 3300000, 4300000, 5600000, 7200000, 9200000, 12000000, 15000000, 19000000, 24000000,
		30000000, 38000000, 48000000, 60000000, 75000000, 93000000, 116250000};

	/** Skills counted in the usual "skill average". */
	public static final List<String> AVERAGE_SKILLS = List.of("FARMING", "MINING", "COMBAT", "FORAGING", "FISHING",
		"ENCHANTING", "ALCHEMY", "TAMING", "CARPENTRY");

	public record Result(String name, String profile, double catacombs, Map<String, Integer> skills, double skillAverage,
			String armorData, String equipmentData, String note, Dungeons dungeons) {}

	/** Total Catacombs XP and clears per floor ("E", "F1".."F7", "M1".."M7"); null in a result without member data. */
	public record Dungeons(double xp, Map<String, Integer> clears) {}

	private SkyblockStats() {}

	/** Fractional catacombs level from total XP (e.g. 25.4). */
	public static double catacombsLevel(double xp) {
		double remaining = xp;
		for (int i = 0; i < CATACOMBS_XP.length; i++) {
			if (remaining < CATACOMBS_XP[i]) return i + remaining / CATACOMBS_XP[i];
			remaining -= CATACOMBS_XP[i];
		}
		return CATACOMBS_XP.length;
	}

	/**
	 * Skill level from XP using the cumulative table from {@code /v2/resources/skyblock/skills}.
	 * @param cumulative total XP needed for level 1, 2, ... (ascending)
	 */
	public static int skillLevel(double xp, double[] cumulative, int maxLevel) {
		int level = 0;
		for (int i = 0; i < cumulative.length && i < maxLevel; i++) {
			if (xp >= cumulative[i]) level = i + 1;
			else break;
		}
		return level;
	}

	/** Parses {@code /v2/resources/skyblock/skills} into skill -> cumulative XP table. */
	public static Map<String, double[]> parseSkillTables(JsonObject resources) {
		Map<String, double[]> out = new LinkedHashMap<>();
		JsonObject skills = resources.getAsJsonObject("skills");
		if (skills == null) return out;
		for (Map.Entry<String, JsonElement> e : skills.entrySet()) {
			JsonArray levels = e.getValue().getAsJsonObject().getAsJsonArray("levels");
			if (levels == null) continue;
			double[] table = new double[levels.size()];
			for (int i = 0; i < levels.size(); i++) table[i] = levels.get(i).getAsJsonObject().get("totalExpRequired").getAsDouble();
			out.put(e.getKey(), table);
		}
		return out;
	}

	public static Result parse(String name, String uuid, JsonObject profiles, Map<String, double[]> skillTables) {
		if (profiles == null || !profiles.has("profiles") || profiles.get("profiles").isJsonNull()) {
			return new Result(name, "-", 0, Map.of(), 0, null, null, "No SkyBlock profiles", null);
		}
		JsonArray list = profiles.getAsJsonArray("profiles");
		JsonObject chosen = null;
		for (JsonElement el : list) {
			JsonObject p = el.getAsJsonObject();
			if (chosen == null || (p.has("selected") && p.get("selected").getAsBoolean())) chosen = p;
		}
		if (chosen == null) return new Result(name, "-", 0, Map.of(), 0, null, null, "No SkyBlock profiles", null);
		String profileName = chosen.has("cute_name") ? chosen.get("cute_name").getAsString() : "?";
		JsonObject members = chosen.getAsJsonObject("members");
		JsonObject member = members == null ? null : members.getAsJsonObject(uuid.replace("-", "").toLowerCase(Locale.ROOT));
		if (member == null) return new Result(name, profileName, 0, Map.of(), 0, null, null, "Player not in selected profile", null);

		double cataXp = number(member, "dungeons", "dungeon_types", "catacombs", "experience");
		Map<String, Integer> skills = new LinkedHashMap<>();
		JsonObject exp = object(member, "player_data", "experience");
		boolean skillsApi = exp != null;
		double sum = 0;
		for (String skill : AVERAGE_SKILLS) {
			double xp = exp != null && exp.has("SKILL_" + skill) ? exp.get("SKILL_" + skill).getAsDouble() : 0;
			double[] table = skillTables.get(skill);
			int lvl = table == null ? 0 : skillLevel(xp, table, table.length);
			skills.put(skill, lvl);
			sum += lvl;
		}
		String armor = string(member, "inventory", "inv_armor", "data");
		String equipment = string(member, "inventory", "equipment_contents", "data");
		String note = !skillsApi ? "Skills API is off for this player" : (armor == null ? "Inventory API is off for this player" : null);
		return new Result(name, profileName, catacombsLevel(cataXp), skills, sum / AVERAGE_SKILLS.size(), armor, equipment, note, new Dungeons(cataXp, clears(member)));
	}

	private static Map<String, Integer> clears(JsonObject member) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (int floor = 0; floor <= 7; floor++) {
			String tier = String.valueOf(floor);
			int normal = (int) number(member, "dungeons", "dungeon_types", "catacombs", "tier_completions", tier);
			int master = (int) number(member, "dungeons", "dungeon_types", "master_catacombs", "tier_completions", tier);
			if (normal > 0) out.put(floor == 0 ? "E" : "F" + floor, normal);
			if (master > 0 && floor > 0) out.put("M" + floor, master);
		}
		return out;
	}

	private static JsonObject object(JsonObject root, String... path) {
		JsonElement e = root;
		for (String p : path) {
			if (e == null || !e.isJsonObject() || !e.getAsJsonObject().has(p)) return null;
			e = e.getAsJsonObject().get(p);
		}
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
	}

	private static double number(JsonObject root, String... path) {
		JsonObject parent = object(root, java.util.Arrays.copyOf(path, path.length - 1));
		String last = path[path.length - 1];
		return parent != null && parent.has(last) && parent.get(last).isJsonPrimitive() ? parent.get(last).getAsDouble() : 0;
	}

	private static String string(JsonObject root, String... path) {
		JsonObject parent = object(root, java.util.Arrays.copyOf(path, path.length - 1));
		String last = path[path.length - 1];
		return parent != null && parent.has(last) && parent.get(last).isJsonPrimitive() ? parent.get(last).getAsString() : null;
	}

	/** "{name}: Catacombs {cata} | Skill avg {skillAvg}" style formatting. */
	public static String format(String template, Result r) {
		return template.replace("{name}", r.name())
			.replace("{cata}", String.format(Locale.ROOT, "%.1f", r.catacombs()))
			.replace("{skillAvg}", String.format(Locale.ROOT, "%.1f", r.skillAverage()))
			.replace("{profile}", r.profile());
	}

	/** Strips legacy formatting codes (section sign + char) from item names. */
	public static String stripFormatting(String s) {
		return s == null ? "" : s.replaceAll("§.", "");
	}

	public static List<String> nonEmpty(List<String> names) {
		List<String> out = new ArrayList<>();
		for (String n : names) if (n != null && !n.isBlank()) out.add(n);
		return out;
	}
}
