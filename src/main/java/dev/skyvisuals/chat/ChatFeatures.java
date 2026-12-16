package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Chat extras: duplicate collapsing and keyword highlighting. Display only; received messages are unchanged in the log. */
public final class ChatFeatures {
	private static String lastPlain;
	private static int repeat = 1;
	private static String cachedKeywords;
	private static String cachedName;
	private static Pattern cachedPattern;

	private ChatFeatures() {}

	private static SkyVisualsConfig.Chat cfg() {
		return SkyVisualsClient.cfg().chat;
	}

	/**
	 * Duplicate check for a new message. Returns how many times this exact text has now arrived in a row (1 when it
	 * is new). The caller removes the previous copy when the result is above 1.
	 */
	public static int repeatCount(Component contents) {
		String plain = ChatText.plain(contents.getString());
		if (!cfg().collapseDuplicates || plain.isBlank()) {
			lastPlain = plain;
			repeat = 1;
			return 1;
		}
		repeat = plain.equals(lastPlain) ? repeat + 1 : 1;
		lastPlain = plain;
		return repeat;
	}

	public static void resetRepeat() {
		lastPlain = null;
		repeat = 1;
	}

	public static Component withCounter(Component contents, int count) {
		return Component.empty().append(contents).append(Component.literal(" (x" + count + ")").withStyle(s -> s.withColor(0xFF9A9AA6)));
	}

	/** Keyword pattern from the comma-separated setting; {name} becomes the player's name. Null when empty. */
	static Pattern pattern(String keywords, String playerName) {
		List<String> parts = new ArrayList<>();
		for (String k : keywords.split(",")) {
			String t = k.strip();
			if (t.equalsIgnoreCase("{name}")) t = playerName == null ? "" : playerName;
			if (!t.isEmpty()) parts.add(Pattern.quote(t));
		}
		if (parts.isEmpty()) return null;
		return Pattern.compile("(?<![A-Za-z0-9_])(?:" + String.join("|", parts) + ")(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
	}

	private static Pattern currentPattern() {
		Minecraft mc = Minecraft.getInstance();
		String name = mc.getUser() == null ? "" : mc.getUser().getName();
		String kw = cfg().keywords;
		if (!kw.equals(cachedKeywords) || !name.equals(cachedName)) {
			cachedKeywords = kw;
			cachedName = name;
			cachedPattern = pattern(kw, name);
		}
		return cachedPattern;
	}

	/** Recolors keyword matches and plays the ping sound once. Returns the input unchanged when nothing matches. */
	public static Component highlight(Component contents) {
		if (!cfg().highlightKeywords) return contents;
		Pattern p = currentPattern();
		if (p == null) return contents;
		String plain = ChatText.plain(contents.getString());
		if (!p.matcher(plain).find()) return contents;
		Component out = recolor(contents, p, cfg().highlightColor);
		if (cfg().highlightSound && !sentByMe(plain)) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.6F, 0.6F));
		}
		return out;
	}

	private static boolean sentByMe(String plain) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getUser() == null) return false;
		int colon = plain.indexOf(':');
		return colon > 0 && plain.substring(0, colon).toLowerCase(Locale.ROOT).contains(mc.getUser().getName().toLowerCase(Locale.ROOT));
	}

	/**
	 * Rebuilds the component with matches in {@code color}. Legacy section-sign codes inside a text piece are carried
	 * over to the text after a match so the rest of the line keeps its color.
	 */
	static Component recolor(Component contents, Pattern p, int color) {
		MutableComponent out = Component.empty();
		contents.visit((style, text) -> {
			Matcher m = p.matcher(text);
			int last = 0;
			String carry = "";
			while (m.find()) {
				if (m.start() > last) {
					String part = text.substring(last, m.start());
					out.append(Component.literal(carry + part).setStyle(style));
					carry = activeCodes(carry + part);
				}
				out.append(Component.literal(m.group()).setStyle(style.withColor(TextColor.fromRgb(color & 0xFFFFFF))));
				last = m.end();
			}
			if (last < text.length()) out.append(Component.literal(carry + text.substring(last)).setStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	/** The legacy codes still in effect at the end of {@code s}: the last color code plus format codes after it. */
	static String activeCodes(String s) {
		StringBuilder codes = new StringBuilder();
		for (int i = 0; i + 1 < s.length(); i++) {
			if (s.charAt(i) != '§') continue;
			char c = Character.toLowerCase(s.charAt(i + 1));
			if ("0123456789abcdefr".indexOf(c) >= 0) codes.setLength(0);
			if (c != 'r') codes.append('§').append(c);
			i++;
		}
		return codes.toString();
	}
}
