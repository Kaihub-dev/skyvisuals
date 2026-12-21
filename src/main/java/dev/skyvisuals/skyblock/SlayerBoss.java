package dev.skyvisuals.skyblock;

import dev.skyvisuals.chat.ChatText;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Server-facing text only. Never infer SkyBlock HP from vanilla mob health. */
public enum SlayerBoss {
	ZOMBIE("Revenant Horror", "Atoned Horror"),
	SPIDER("Tarantula Broodfather", "Primordial Broodfather", "Conjoined Brood"),
	WOLF("Sven Packmaster", "Packmaster Soul"),
	ENDERMAN("Voidgloom Seraph", "Enderman Boss"),
	BLAZE("Inferno Demonlord"),
	VAMPIRE("Riftstalker Bloodfiend");

	private static final String AMOUNT = "([0-9][0-9,]*(?:\\.\\d+)?[kmb]?)";
	private static final Pattern HP = Pattern.compile(AMOUNT + "\\s*[❤♥]?\\s*/\\s*" + AMOUNT + "(?![\\w.])", Pattern.CASE_INSENSITIVE);
	private static final Pattern SINGLE = Pattern.compile(AMOUNT + "\\s*(?:[❤♥]|HP\\b)", Pattern.CASE_INSENSITIVE);
	private static final Pattern HITS = Pattern.compile("(\\d{1,3})(?:\\s*/\\s*\\d{1,3})?\\s*Hits?\\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern CLOCK = Pattern.compile("(?<!\\d)(\\d{1,2}:[0-5]\\d)(?!\\d)");
	private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}\\p{Cf}]+");
	private static final SlayerBoss[] ALL = values();
	private final String[] names;
	private final Pattern pattern;

	SlayerBoss(String... names) {
		this.names = names;
		pattern = Pattern.compile("\\b(" + String.join("|", names) + ")\\b(?:\\s+(IV|V|III|II|I)\\b)?", Pattern.CASE_INSENSITIVE);
	}

	public String title() { return names[0]; }

	public record Reading(SlayerBoss boss, String name, String tier, double hp, double max, String phase) {
		public String title() { return tier.isEmpty() ? name : name + " " + tier; }
		public double fraction() { return hp < 0 || max <= 0 ? -1 : Math.clamp(hp / max, 0, 1); }
		public double shieldFraction() {
			if (boss != ENDERMAN) return -1;
			Matcher m = HITS.matcher(phase);
			if (!m.find()) return -1;
			int total = switch (tier) {
				case "I" -> 15;
				case "II" -> 30;
				case "III" -> 60;
				case "IV" -> 100;
				default -> 0;
			};
			return total == 0 ? -1 : Math.clamp(Double.parseDouble(m.group(1)) / total, 0, 1);
		}
		public Reading supplement(Reading other) {
			if (other == null || boss != other.boss || (!tier.isEmpty() && !other.tier.isEmpty() && !tier.equals(other.tier))) return this;
			return new Reading(boss, name, tier.isEmpty() ? other.tier : tier, hp < 0 ? other.hp : hp,
				max <= 0 ? other.max : max, phase.isEmpty() ? other.phase : phase);
		}
	}

	public static String clean(String text) {
		String plain = text.indexOf('§') < 0 ? text : ChatText.plain(text);
		return SPACES.matcher(plain).replaceAll(" ").strip();
	}

	public static Reading parse(String text) {
		if (text == null || text.length() < 12 || text.length() > 1024) return null;
		return parseClean(clean(text));
	}

	static Reading parseClean(String line) {
		if (line.length() < 12 || line.length() > 1024) return null;
		for (SlayerBoss boss : ALL) {
			Matcher m = boss.pattern.matcher(line);
			if (!m.find()) continue;
			String name = boss.names[0];
			for (String alias : boss.names) if (alias.equalsIgnoreCase(m.group(1))) name = alias;
			String tier = m.group(2) == null ? "" : m.group(2).toUpperCase(Locale.ROOT);
			if (tier.isEmpty() && !name.equals(boss.title()) && boss != ENDERMAN) tier = "V";
			String stats = line.substring(m.end());
			Matcher pair = HP.matcher(stats);
			double current = -1, max = -1;
			if (pair.find() && !stats.substring(pair.end()).stripLeading().toLowerCase(Locale.ROOT).startsWith("hit")) {
				current = amount(pair.group(1));
				max = amount(pair.group(2));
			} else {
				Matcher single = SINGLE.matcher(stats);
				if (single.find()) current = amount(single.group(1));
			}
			return new Reading(boss, name, tier, current, max, boss.signal(line));
		}
		return null;
	}

	private static double amount(String s) {
		String v = s.replace(",", "").toUpperCase(Locale.ROOT);
		if (v.length() > 20) return -1;
		int power = "KMB".indexOf(v.charAt(v.length() - 1)) + 1;
		return Double.parseDouble(power == 0 ? v : v.substring(0, v.length() - 1)) * Math.pow(1000, power);
	}

	public static String clock(String line) {
		Matcher m = CLOCK.matcher(line);
		return m.find() ? m.group(1) : "";
	}

	/** Observed cues take precedence over upcoming mechanics. */
	public String signal(String text) {
		String s = text.toUpperCase(Locale.ROOT);
		return switch (this) {
			case ZOMBIE -> s.contains("BOOM!") || s.contains("THERMONUCLEAR") ? "Blast! Move away"
				: s.contains("ENRAGED") ? "Enraged" : s.contains("TNT") ? "Dodge TNT" : "";
			case SPIDER -> s.contains("EGG SAC") || s.contains("WEB OF LIES") ? "Break egg sacs"
				: s.contains("BAT BARRAGE") ? "Bat barrage" : s.contains("CONJOINED BROOD") ? "Conjoined" : "";
			case WOLF -> s.contains("POSSESSED") ? "Possession" : s.contains("ALPHA PUP") || s.contains("ALPHA CHIEF")
				? "Focus pups" : s.contains("MAUL!") ? "Maul!" : "";
			case ENDERMAN -> {
				Matcher hits = HITS.matcher(s);
				if (hits.find()) yield "Shield • " + hits.group(1) + " hits";
				if (s.contains("HITSHIELD")) yield "Hit shield";
				if (s.contains("RADIATION") || s.contains("LASER")) yield "Dodge beams";
				if (s.contains("YANG GLYPH") || s.contains("BEACON")) yield "Beacon!";
				yield "";
			}
			case BLAZE -> {
				for (String element : new String[]{"ASHEN", "AURIC", "CRYSTAL", "SPIRIT"})
					if (s.contains(element)) yield "Match " + element;
				yield s.contains("QUAZII") || s.contains("TYPHOEUS") || s.contains("DEMONSPLIT") ? "Demon split"
					: s.contains("PILLAR") ? "Pillar!" : "";
			}
			case VAMPIRE -> s.contains("TWINCLAWS") ? "Twinclaws!" : s.contains("MANIA") ? "Mania • green ring"
				: s.contains("IMPEL") ? "Impel!" : s.contains("STONEWRATH") ? "Stonewrath"
				: s.contains("BLOOD ICHOR") ? "Break ichor" : s.contains("KILLER SPRING") ? "Spring!" : "";
		};
	}

	public String addSignal(String line) {
		String s = line.toUpperCase(Locale.ROOT);
		return switch (this) {
			case SPIDER -> s.contains("EGG SAC") ? "Break egg sacs" : s.contains("PRIMORDIAL BAT") ? "Bat barrage" : "";
			case WOLF -> s.contains("ALPHA PUP") || s.contains("ALPHA CHIEF") ? "Focus pups" : "";
			case BLAZE -> s.contains("QUAZII") || s.contains("TYPHOEUS") || s.contains("FIRE PILLAR") ? signal(s) : "";
			case VAMPIRE -> s.contains("BLOOD ICHOR") || s.contains("KILLER SPRING") ? signal(s) : "";
			default -> "";
		};
	}

	/** Only label a threshold as upcoming. Percent alone cannot establish that an ability is active. */
	public String hint(Reading r) {
		double f = r.fraction();
		boolean high = r.tier.equals("III") || r.tier.equals("IV") || r.tier.equals("V");
		return switch (this) {
			case ZOMBIE -> r.tier.equals("V") ? "Watch for TNT" : "Watch for enrage";
			case SPIDER -> !high || f < 0 ? "Watch for webs" : f > 2.0/3 ? "Webs at 67%" : f > 1.0/3 ? "Webs at 33%" : "Final third";
			case WOLF -> r.tier.equals("V") ? "Watch possession" : f > .5 ? "Pups at 50%" : "Watch for pups";
			case ENDERMAN -> {
				boolean beams = r.tier.equals("IV");
				if (beams && f > 5.0/6) yield "Beams at 83%";
				if (f > 2.0/3) yield "Shield at 67%";
				if (beams && f > .5) yield "Beams at 50%";
				if (f > 1.0/3) yield "Shield at 33%";
				if (beams && f > 1.0/6) yield "Beams at 17%";
				yield f < 0 ? "Watch for shield" : "Final stretch";
			}
			case BLAZE -> high && f > 2.0/3 ? "Split at 67%" : high && f > 1.0/3 ? "Split at 33%"
				: !high && f > .5 ? "Split at 50%" : "Match attunement";
			case VAMPIRE -> f >= 0 && f <= .2 ? "Steak Stake!" : "Stake at 20%";
		};
	}
}
