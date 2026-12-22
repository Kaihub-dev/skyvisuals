package dev.skyvisuals.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.skyvisuals.SkyVisualsClient;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /calccata <level>}: looks up your own Catacombs XP with your Hypixel API key and shows how much XP and how
 * many runs of each floor are left to the level you want. Only you see the result.
 */
public final class CataCalc {
	public static final String COMMAND = "calccata";
	static final int MAX_LEVEL = 100;
	/** Every level past 50 costs the same. */
	static final double OVERFLOW_XP = 200_000_000;
	/** Each earlier clear of a floor adds this much of its base XP, up to the floor's cap. */
	private static final double CLEAR_BONUS = 0.02;
	private static final int SHOWN = 5;

	/** A floor: base Catacombs XP of an S+ run and the highest bonus from earlier clears of that floor. */
	record Floor(String name, int xp, double cap) {}

	/**
	 * Measured in game by players: hypixel.net thread 6018498 (2025-11), the 2% per clear from NamuWiki's "The
	 * Catacombs". Ordered by XP.
	 */
	static final List<Floor> FLOORS = List.of(
		new Floor("E", 55, 1.5), new Floor("F1", 110, 1.5), new Floor("F2", 220, 1.5), new Floor("F3", 560, 1.5),
		new Floor("F4", 1_420, 1.5), new Floor("F5", 2_400, 1.5), new Floor("F6", 4_880, 1), new Floor("M1", 15_000, 0.5),
		new Floor("M2", 20_000, 0.5), new Floor("F7", 28_000, 0.5), new Floor("M3", 35_000, 0.5), new Floor("M4", 55_000, 0.5),
		new Floor("M5", 70_000, 0.5), new Floor("M6", 100_000, 0.5), new Floor("M7", 300_000, 0.5));

	private static boolean busy;

	private CataCalc() {}

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(ClientCommands.literal(COMMAND)
			.executes(c -> {
				PartyCommands.local("Usage: /" + COMMAND + " <level>, for example /" + COMMAND + " 30", ChatFormatting.GRAY);
				return 1;
			})
			.then(ClientCommands.argument("level", IntegerArgumentType.integer(1, MAX_LEVEL)).executes(c -> {
				start(IntegerArgumentType.getInteger(c, "level"));
				return 1;
			})));
	}

	private static void start(int target) {
		String key = SkyVisualsClient.cfg().commands.hypixelApiKey;
		if (key.isBlank()) {
			PartyCommands.local("/" + COMMAND + " needs your own Hypixel API key. Get one at developer.hypixel.net and paste it in /visuals > Commands > Hypixel API key.", ChatFormatting.RED);
			return;
		}
		if (busy) return;
		busy = true;
		Minecraft mc = Minecraft.getInstance();
		PartyCommands.local("Checking your Catacombs level...", ChatFormatting.GRAY);
		HypixelApi.lookup(mc.getUser().getName(), key).whenComplete((res, err) -> mc.execute(() -> {
			busy = false;
			if (err != null) {
				PartyCommands.local("Catacombs lookup failed: " + PartyCommands.rootMessage(err), ChatFormatting.RED);
			} else if (res.stats().dungeons() == null) {
				PartyCommands.local("Catacombs lookup failed: " + res.stats().note(), ChatFormatting.RED);
			} else {
				mc.gui.hud.getChat().addClientSystemMessage(card(res.stats().profile(), res.stats().dungeons(), target));
			}
		}));
	}

	/** Total XP a level needs. Pure (unit-tested). */
	static double totalXp(int level) {
		double sum = 0;
		for (int i = 0; i < level; i++) sum += i < SkyblockStats.CATACOMBS_XP.length ? SkyblockStats.CATACOMBS_XP[i] : OVERFLOW_XP;
		return sum;
	}

	/** Fractional level that keeps counting past 50. Pure (unit-tested). */
	static double level(double xp) {
		int max = SkyblockStats.CATACOMBS_XP.length;
		double over = xp - totalXp(max);
		return over >= 0 ? max + over / OVERFLOW_XP : SkyblockStats.catacombsLevel(xp);
	}

	/** S+ runs of a floor to earn {@code need} XP; the clear bonus grows with each of them. Pure (unit-tested). */
	static long runs(Floor floor, int clears, double need) {
		long runs = 0;
		while (need > 0 && clears * CLEAR_BONUS < floor.cap()) {
			need -= floor.xp() * (1 + clears * CLEAR_BONUS);
			clears++;
			runs++;
		}
		return need > 0 ? runs + (long) Math.ceil(need / (floor.xp() * (1 + floor.cap()))) : runs;
	}

	/** The chat card. Lists the best floors you have cleared; hovering it shows every floor. */
	public static Component card(String profile, SkyblockStats.Dungeons dungeons, int target) {
		double now = level(dungeons.xp());
		double need = totalXp(target) - dungeons.xp();
		if (need <= 0) {
			return Component.literal(String.format(Locale.ROOT, "You already reached Catacombs %d (you are %.2f on %s).", target, floor2(now), profile))
				.withStyle(ChatFormatting.GREEN);
		}
		MutableComponent card = Component.empty();
		card.append(Component.literal(StatsCard.RULE + "\n").withStyle(ChatFormatting.DARK_GRAY));
		card.append(gray(" ☠ Catacombs "))
			.append(Component.literal(String.format(Locale.ROOT, "%.2f", floor2(now))).withStyle(StatsCard.cataColor(now), ChatFormatting.BOLD))
			.append(gray(" ➜ "))
			.append(Component.literal(String.valueOf(target)).withStyle(StatsCard.cataColor(target), ChatFormatting.BOLD))
			.append(gray("  " + profile + "\n"));
		card.append(Component.literal(String.format(Locale.ROOT, " %,d", (long) Math.ceil(need))).withStyle(ChatFormatting.AQUA)).append(gray(" XP to go\n"));
		for (Floor f : shown(dungeons.clears())) {
			card.append(Component.literal(" " + f.name()).withStyle(f.name().startsWith("M") ? ChatFormatting.RED : ChatFormatting.GREEN, ChatFormatting.BOLD))
				.append(Component.literal("  " + runsText(f, dungeons.clears(), need) + "\n").withStyle(ChatFormatting.WHITE));
		}
		card.append(Component.literal(" S+ runs without ring, daily or mayor boosts.\n Hover to see every floor.\n").withStyle(ChatFormatting.DARK_GRAY));
		card.append(Component.literal(StatsCard.RULE).withStyle(ChatFormatting.DARK_GRAY));

		StringBuilder all = new StringBuilder("Runs to Catacombs " + target);
		for (Floor f : FLOORS.reversed()) {
			all.append('\n').append(f.name()).append(": ").append(runsText(f, dungeons.clears(), need))
				.append(String.format(Locale.ROOT, " (%,d clears so far)", dungeons.clears().getOrDefault(f.name(), 0)));
		}
		return card.withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(Component.literal(all.toString()))));
	}

	/** The cleared floors worth the most XP, best first; the Entrance and Floor 1 for a new player. Pure (unit-tested). */
	static List<Floor> shown(Map<String, Integer> clears) {
		List<Floor> out = new ArrayList<>();
		for (Floor f : FLOORS.reversed()) if (out.size() < SHOWN && clears.getOrDefault(f.name(), 0) > 0) out.add(f);
		return out.isEmpty() ? List.of(FLOORS.get(1), FLOORS.get(0)) : out;
	}

	private static String runsText(Floor f, Map<String, Integer> clears, double need) {
		long runs = runs(f, clears.getOrDefault(f.name(), 0), need);
		return String.format(Locale.ROOT, "%,d %s", runs, runs == 1 ? "run" : "runs");
	}

	/** Cut to two decimals, so 29.999 never reads as 30.00. */
	private static double floor2(double level) {
		return Math.floor(level * 100) / 100;
	}

	private static MutableComponent gray(String s) {
		return Component.literal(s).withStyle(ChatFormatting.GRAY);
	}
}
