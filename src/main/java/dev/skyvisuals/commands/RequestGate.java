package dev.skyvisuals.commands;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Spam limits for request cards: one card at a time, a short global cooldown after a card closes, a per-player rate
 * limit and an optional whitelist. Pure Java (unit-tested); times are in milliseconds.
 */
public final class RequestGate {
	private final Map<String, Long> lastByPlayer = new HashMap<>();
	private long lastCardClosed = Long.MIN_VALUE / 2;

	public enum Verdict { ALLOW, CARD_ACTIVE, COOLDOWN, PLAYER_RATE_LIMIT, NOT_WHITELISTED }

	public Verdict check(String sender, long now, boolean cardActive, long cooldownMs, long perPlayerMs,
			boolean whitelistOn, Set<String> whitelist) {
		String key = sender.toLowerCase(Locale.ROOT);
		if (whitelistOn && !whitelist.contains(key)) return Verdict.NOT_WHITELISTED;
		if (cardActive) return Verdict.CARD_ACTIVE;
		if (now - lastCardClosed < cooldownMs) return Verdict.COOLDOWN;
		Long last = lastByPlayer.get(key);
		if (last != null && now - last < perPlayerMs) return Verdict.PLAYER_RATE_LIMIT;
		lastByPlayer.put(key, now);
		return Verdict.ALLOW;
	}

	public void cardClosed(long now) {
		lastCardClosed = now;
	}

	/** "a, B ,c" -> {"a","b","c"} */
	public static Set<String> parseWhitelist(String csv) {
		java.util.HashSet<String> out = new java.util.HashSet<>();
		if (csv == null) return out;
		for (String s : csv.split(",")) {
			String t = s.strip().toLowerCase(Locale.ROOT);
			if (!t.isEmpty()) out.add(t);
		}
		return out;
	}
}
