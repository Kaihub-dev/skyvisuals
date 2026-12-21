package dev.skyvisuals.skyblock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** In-memory coin ledger. Amounts use tenths so repeated decimal purse updates do not accumulate drift. */
public final class SessionStats {
	private static final Pattern PURSE = Pattern.compile("^(Purse|Piggy):\\s*([0-9][0-9,]{0,20})(?:\\.(\\d))?(?:\\s*\\([+-][\\d,.]+\\))?\\s*$");
	private long corrections;
	private long previous = -1, income, expenses, lastChange, elapsed, lastSample = -1;
	private boolean countedRun;
	private int runs, kills;

	public static long purse(List<String> lines) {
		for (String line : lines) {
			Matcher match = PURSE.matcher(DungeonFloor.ascii(line).strip());
			if (!match.matches()) continue;
			String digits = match.group(2).replace(",", "");
			if (digits.length() > 16) continue;
			return Long.parseLong(digits) * 10 + (match.group(3) == null ? 0 : Integer.parseInt(match.group(3)));
		}
		return -1;
	}

	public void newWorld() {
		countedRun = false;
	}

	/** A missing sidebar during an island change pauses time without discarding the last purse reading. */
	public void hide() {
		lastSample = -1;
	}

	public void pause() {
		lastSample = previous = -1;
	}

	public void sample(long balance, long now) {
		if (lastSample >= 0) elapsed += Math.max(0, now - lastSample);
		lastSample = now;
		if (balance < 0) return;
		if (previous >= 0 && balance != previous) {
			lastChange = balance - previous;
			if (lastChange > 0) income += lastChange;
			else expenses -= lastChange;
		}
		previous = balance;
	}

	public void excludeLast() {
		if (lastChange > 0) income -= lastChange;
		else expenses += lastChange;
		lastChange = 0;
	}

	/** Signed adjustments are independent of sampled income and expenses. */
	public boolean correct(String amount) {
		if (!amount.matches("[+-]?\\d{1,14}(?:\\.\\d)?")) return false;
		long delta = new BigDecimal(amount).movePointRight(1).longValueExact();
		if (delta == 0) return false;
		try {
			long updated = Math.addExact(corrections, delta);
			Math.addExact(income - expenses, updated);
			corrections = updated;
			return true;
		} catch (ArithmeticException tooLarge) {
			return false;
		}
	}

	public long corrections() { return corrections; }

	public void message(String line) {
		if (line.equals("NICE! SLAYER BOSS SLAIN!")) kills++;
		if (!countedRun && (line.equals("> EXTRA STATS <") || line.equals("KUUDRA DOWN!"))) {
			countedRun = true;
			runs++;
		}
	}

	public long net() { return income - expenses + corrections; }
	public long lastChange() { return lastChange; }
	public long elapsed() { return elapsed; }
	public int runs() { return runs; }
	public int kills() { return kills; }

	public static String coins(long tenths) {
		double amount = tenths / 10.0;
		if (Math.abs(amount) >= 1e9) return String.format(Locale.ROOT, "%.2fB", amount / 1e9);
		if (Math.abs(amount) >= 1e6) return String.format(Locale.ROOT, "%.2fM", amount / 1e6);
		if (Math.abs(amount) >= 1e4) return String.format(Locale.ROOT, "%.1fk", amount / 1e3);
		return String.format(Locale.ROOT, tenths % 10 == 0 ? "%,.0f" : "%,.1f", amount);
	}

	public String time() {
		long seconds = elapsed / 1000;
		return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
	}

	public String hourly() {
		return elapsed < 60_000 ? "..." : coins(Math.round(net() * 3_600_000.0 / elapsed));
	}

	public String earned() { return coins(income); }
	public String spent() { return coins(expenses); }
}
