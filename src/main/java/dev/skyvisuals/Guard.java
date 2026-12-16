package dev.skyvisuals;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Runs Sky Visuals code that reacts to server messages (chat, action bar, sounds) so that a bug in it can never
 * disconnect you: the game drops the connection when handling a packet throws. The error is logged once per feature
 * with its stack trace, and the game carries on as if Sky Visuals had done nothing.
 */
public final class Guard {
	private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

	private Guard() {}

	public static void run(String feature, Runnable action) {
		try {
			action.run();
		} catch (RuntimeException | LinkageError e) {
			report(feature, e);
		}
	}

	public static <T> T call(String feature, Supplier<T> action, T fallback) {
		try {
			return action.get();
		} catch (RuntimeException | LinkageError e) {
			report(feature, e);
			return fallback;
		}
	}

	private static void report(String feature, Throwable e) {
		if (REPORTED.add(feature)) {
			SkyVisualsClient.LOGGER.error("Sky Visuals: {} failed and was skipped (the game continues). Please report this.", feature, e);
		}
	}
}
