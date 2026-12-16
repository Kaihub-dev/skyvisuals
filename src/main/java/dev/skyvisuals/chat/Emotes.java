package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Chat emotes: shortcuts like {@code o/} or {@code :shrug:} in a message you send are replaced with the same text art
 * Hypixel shows for MVP++ emotes, plus your own custom ones. Only the text you type is changed, right before it is
 * sent; nothing else is sent. A shortcut is replaced only as a whole word (spaces or the start/end around it), so links
 * and words that happen to contain {@code o/} stay as they are.
 */
public final class Emotes {
	/** The Hypixel MVP++ emote shortcuts and the text they become (colors are added by the server, not here). */
	public static final Map<String, String> BUILT_IN = new LinkedHashMap<>();

	static {
		BUILT_IN.put("<3", "❤");
		BUILT_IN.put(":star:", "✮");
		BUILT_IN.put(":yes:", "✔");
		BUILT_IN.put(":no:", "✖");
		BUILT_IN.put(":java:", "☕");
		BUILT_IN.put(":arrow:", "➜");
		BUILT_IN.put(":shrug:", "¯\\_(ツ)_/¯");
		BUILT_IN.put(":tableflip:", "(╯°□°）╯︵ ┻━┻");
		BUILT_IN.put("o/", "( ﾟ◡ﾟ)/");
		BUILT_IN.put(":123:", "123");
		BUILT_IN.put(":totem:", "☉_☉");
		BUILT_IN.put(":typing:", "✎...");
		BUILT_IN.put(":maths:", "√(π+x)=L");
		BUILT_IN.put(":snail:", "@'-'");
		BUILT_IN.put(":thinking:", "(0.o?)");
		BUILT_IN.put(":gimme:", "༼つ◕_◕༽つ");
		BUILT_IN.put(":wizard:", "('-')⊃━☆ﾟ.*･｡ﾟ");
		BUILT_IN.put(":pvp:", "⚔");
		BUILT_IN.put(":peace:", "✌");
		BUILT_IN.put(":oof:", "OOF");
		BUILT_IN.put(":puffer:", "<('O')>");
		BUILT_IN.put(":snow:", "☃");
		BUILT_IN.put(":dog:", "(ᵔᴥᵔ)");
		BUILT_IN.put(":sloth:", "(・⊝・)");
		BUILT_IN.put(":yey:", "ヽ (◕◡◕) ﾉ");
		BUILT_IN.put(":cat:", "= ＾● ⋏ ●＾ =");
		BUILT_IN.put(":cute:", "(✿◠‿◠)");
		BUILT_IN.put(":dj:", "ヽ(⌐■_■)ノ♬");
		BUILT_IN.put("h/", "ヽ(^◇^*)/");
		BUILT_IN.put("<o/", "<o/");
	}

	/** Commands whose text is a chat message (party, guild, all, officer, co-op, private messages). */
	private static final Set<String> CHAT_COMMANDS = Set.of("pc", "pchat", "ac", "achat", "gc", "gchat", "oc", "ochat", "cc", "coopchat",
		"msg", "w", "tell", "whisper", "r", "reply", "message", "ec", "shout");
	/** Chat messages longer than this are refused by the game, so a conversion that would pass it is skipped. */
	public static final int MAX_LENGTH = 256;

	private Emotes() {}

	private static SkyVisualsConfig.Chat cfg() {
		return SkyVisualsClient.cfg().chat;
	}

	/** Built-in emotes plus custom ones ({@code shortcut=text; shortcut=text}); custom ones win on a clash. Pure (unit-tested). */
	public static Map<String, String> table(boolean builtIn, String custom) {
		Map<String, String> out = new LinkedHashMap<>();
		if (builtIn) out.putAll(BUILT_IN);
		if (custom != null) {
			for (String entry : custom.split(";")) {
				int eq = entry.indexOf('=');
				if (eq <= 0) continue;
				String key = entry.substring(0, eq).trim();
				String value = entry.substring(eq + 1).trim();
				if (!key.isEmpty() && !value.isEmpty() && key.indexOf(' ') < 0) out.put(key, value);
			}
		}
		return out;
	}

	/** Replaces whole-word shortcuts in {@code text}. Returns the text unchanged if the result would be too long. Pure (unit-tested). */
	public static String convert(String text, Map<String, String> emotes) {
		if (text.isEmpty() || emotes.isEmpty()) return text;
		StringBuilder out = new StringBuilder(text.length() + 16);
		int i = 0;
		boolean changed = false;
		while (i < text.length()) {
			int end = i;
			while (end < text.length() && !Character.isWhitespace(text.charAt(end))) end++;
			if (end == i) {
				out.append(text.charAt(i++));
				continue;
			}
			String word = text.substring(i, end);
			String replacement = emotes.get(word);
			if (replacement != null) {
				out.append(replacement);
				changed = true;
			} else {
				out.append(word);
			}
			i = end;
		}
		if (!changed || out.length() > MAX_LENGTH) return text;
		return out.toString();
	}

	/** Chat message about to be sent (Fabric MODIFY_CHAT). */
	public static String onChat(String message) {
		SkyVisualsConfig.Chat c = cfg();
		if (!c.emotes) return message;
		return convert(message, table(true, c.customEmotes));
	}

	/** Command about to be sent, without the slash. Only chat commands (/pc, /gc, /msg ...) get emotes. Pure apart from config. */
	public static String onCommand(String command) {
		SkyVisualsConfig.Chat c = cfg();
		if (!c.emotes) return command;
		return convertCommand(command, table(true, c.customEmotes));
	}

	/** Converts only the message part of a chat command ({@code pc o/}, {@code msg Steve <3}). Pure (unit-tested). */
	public static String convertCommand(String command, Map<String, String> emotes) {
		int space = command.indexOf(' ');
		if (space < 0) return command;
		String name = command.substring(0, space).toLowerCase(Locale.ROOT);
		if (!CHAT_COMMANDS.contains(name)) return command;
		int start = space + 1;
		if (Set.of("msg", "w", "tell", "whisper", "message").contains(name)) {
			int next = command.indexOf(' ', start);
			if (next < 0) return command;
			start = next + 1; // skip the player name
		}
		// The command line has its own length limit; the message part keeps the same rule as chat.
		String converted = convert(command.substring(start), emotes);
		String result = command.substring(0, start) + converted;
		return result.length() > MAX_LENGTH ? command : result;
	}

	/** "shortcut → text" lines for the settings page. */
	public static List<String> describe(String custom) {
		List<String> out = new ArrayList<>();
		table(true, custom).forEach((k, v) -> out.add(k + "  →  " + v));
		return out;
	}
}
