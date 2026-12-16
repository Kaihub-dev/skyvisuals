package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Hides spam lines from chat. The line still arrives (and other features still see it); it is only not added to the
 * chat window. Patterns match Hypixel's wording as of 2026-11, on plain text without color codes.
 */
public final class ChatFilters {
	static final Pattern AFK = Pattern.compile("^You are (?:now )?AFK\\.?.*$");
	static final Pattern LOBBY_JOIN = Pattern.compile("^(?:\\[[^\\]]+\\] )?[A-Za-z0-9_]{1,16} (?:joined|slid into|spooked into|entered|fell into|stepped into|jumped into) the lobby!.*$");
	static final Pattern ABILITY_COOLDOWN = Pattern.compile("^This ability is (?:on cooldown for \\d+s|currently on cooldown)\\.?$");
	static final Pattern ABILITY_DAMAGE = Pattern.compile("^Your .+ hit [\\d,]+ (?:enemy|enemies) for [\\d,.]+ damage\\.$");
	static final Pattern BLOCKS_IN_WAY = Pattern.compile("^There are blocks in the way!$");

	private static String cachedCustom;
	private static Pattern customPattern;
	/** Lines hidden this session (read by the client game test). */
	public static int hidden;

	private ChatFilters() {}

	/** True when the line should not be shown. */
	public static boolean hide(String rawText) {
		SkyVisualsConfig.Chat c = SkyVisualsClient.cfg().chat;
		String plain = ChatText.plain(rawText).strip();
		boolean drop = matches(c, plain);
		if (drop) hidden++;
		return drop;
	}

	public static boolean matches(SkyVisualsConfig.Chat c, String plain) {
		if (c.filterAfk && AFK.matcher(plain).matches()) return true;
		if (c.filterLobbyJoins && LOBBY_JOIN.matcher(plain).matches()) return true;
		if (c.filterAbilityCooldown && ABILITY_COOLDOWN.matcher(plain).matches()) return true;
		if (c.filterAbilityDamage && ABILITY_DAMAGE.matcher(plain).matches()) return true;
		if (c.filterBlocksInWay && BLOCKS_IN_WAY.matcher(plain).matches()) return true;
		Pattern custom = custom(c.customFilter);
		return custom != null && custom.matcher(plain).find();
	}

	private static Pattern custom(String regex) {
		if (regex == null || regex.isBlank()) return null;
		if (!regex.equals(cachedCustom)) {
			cachedCustom = regex;
			try {
				customPattern = Pattern.compile(regex);
			} catch (PatternSyntaxException e) {
				customPattern = null;
			}
		}
		return customPattern;
	}
}
