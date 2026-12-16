package dev.skyvisuals.commands;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Parses party chat lines and {@code !command} requests. Pure Java (unit-tested). Parsing never sends anything. */
public final class PartyCommandParser {
	public enum Type { TPS, WARP, DOWNTIME, FLOOR, MASTER, KUUDRA, STATS }

	/**
	 * @param type    request kind
	 * @param sender  player who typed it
	 * @param key     instance key ("f7", "m3", "k5") for FLOOR/MASTER/KUUDRA, else null
	 * @param argument reason for DOWNTIME, username for STATS (may be empty)
	 */
	public record Request(Type type, String sender, String key, String argument) {}

	public record PartyLine(String sender, String message) {}

	private PartyCommandParser() {}

	/** Matches a chat line against a pattern with named groups {@code name} and {@code msg}. */
	public static PartyLine parseLine(String line, String pattern) {
		if (line == null || pattern == null || pattern.isEmpty()) return null;
		Matcher m;
		try {
			m = Pattern.compile(pattern).matcher(line.strip());
		} catch (PatternSyntaxException e) {
			return null;
		}
		if (!m.matches()) return null;
		try {
			return new PartyLine(m.group("name"), m.group("msg").strip());
		} catch (IllegalArgumentException e) {
			return null; // pattern lacks the named groups
		}
	}

	public static Request parseCommand(String sender, String message) {
		if (message == null || !message.startsWith("!")) return null;
		String[] parts = message.substring(1).strip().split("\\s+", 2);
		String cmd = parts[0].toLowerCase(Locale.ROOT);
		String arg = parts.length > 1 ? parts[1].strip() : "";
		switch (cmd) {
			case "tps":
				return new Request(Type.TPS, sender, null, "");
			case "warp", "w":
				return new Request(Type.WARP, sender, null, "");
			case "dt":
				return new Request(Type.DOWNTIME, sender, null, arg.length() > 80 ? arg.substring(0, 80) : arg);
			case "stats":
				String user = arg.isEmpty() ? sender : arg.split("\\s+")[0];
				return user.matches("[A-Za-z0-9_]{1,16}") ? new Request(Type.STATS, sender, null, user) : null;
			default:
				break;
		}
		if (cmd.length() == 2 && Character.isDigit(cmd.charAt(1))) {
			int n = cmd.charAt(1) - '0';
			switch (cmd.charAt(0)) {
				case 'f':
					if (n >= 1 && n <= 7) return new Request(Type.FLOOR, sender, cmd, "");
					break;
				case 'm':
					if (n >= 1 && n <= 7) return new Request(Type.MASTER, sender, cmd, "");
					break;
				case 'k':
					if (n >= 1 && n <= 5) return new Request(Type.KUUDRA, sender, cmd, "");
					break;
				default:
					break;
			}
		}
		return null;
	}

	public static String displayKey(String key) {
		if (key == null || key.length() != 2) return String.valueOf(key);
		String n = key.substring(1);
		return switch (key.charAt(0)) {
			case 'f' -> "Floor " + n;
			case 'm' -> "Master Mode " + n;
			case 'k' -> "Kuudra tier " + n;
			default -> key;
		};
	}
}
