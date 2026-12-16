package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

/**
 * Floor 6 / Master Mode 6 (Sadan), following Odin's terracotta timer (made for current Minecraft): in the boss room,
 * any flower pot that appears marks a terracotta that died there, and it comes back {@link #FLOOR_MS} later
 * ({@link #MASTER_MS} in Master Mode). A countdown floats where its head will be, turning from green to red as the
 * respawn gets close. Each new timer writes one line to the game log, to check it against Hypixel.
 */
public final class TerracottaTimers {
	static final long FLOOR_MS = 15_000, MASTER_MS = 12_000;
	static final float LABEL = 1.6F;
	/** Above the head of a terracotta standing on the pot (they are about two blocks tall). */
	static final double HEAD_HEIGHT = 2.6;
	private static final Map<BlockPos, Long> RESPAWN = new HashMap<>();
	private static @Nullable ClientLevel lastLevel;
	/** One "skipped" line per world, so the log says why if a pot never gets a timer. */
	private static boolean skipLogged;

	private TerracottaTimers() {}

	/** Every block change of the client's world, with the block that was there before. */
	public static void onBlockChanged(BlockPos pos, BlockState old, BlockState state) {
		if (!(state.getBlock() instanceof FlowerPotBlock) || !SkyVisualsClient.cfg().skyblock.terracottaTimers) return;
		Minecraft mc = Minecraft.getInstance();
		DungeonFloor.Floor floor = DungeonFloor.floor(mc);
		if (floor == null || floor.number() != 6 || mc.player == null || !inBoss(mc.player.getX(), mc.player.getZ())) {
			if (!skipLogged && DungeonFloor.inDungeon(mc)) {
				skipLogged = true;
				SkyVisualsClient.LOGGER.info("Terracotta timer skipped a flower pot at {}: floor {}, you at {}", pos.toShortString(), floor,
					mc.player == null ? "?" : String.format(Locale.ROOT, "%.0f, %.0f", mc.player.getX(), mc.player.getZ()));
			}
			return;
		}
		if (potPlaced(pos, floor.master(), Util.getMillis())) {
			SkyVisualsClient.LOGGER.info("Terracotta timer started at {} ({} -> {}, {})", pos.toShortString(), old.getBlock(), state.getBlock(), floor.master() ? "M6" : "F6");
		}
	}

	/** The Floor 5 and 6 boss rooms, the same bounds Odin uses. Pure. */
	static boolean inBoss(double x, double z) {
		return x > -39 && z > -7;
	}

	/** Starts the countdown for a pot, unless it is already counting. Pure apart from the state. */
	static boolean potPlaced(BlockPos pos, boolean master, long now) {
		Long running = RESPAWN.get(pos);
		if (running != null && running > now) return false;
		RESPAWN.put(pos.immutable(), now + (master ? MASTER_MS : FLOOR_MS));
		return true;
	}

	/** Label size: name-tag size up close, growing past 10 blocks so it stays readable across the arena. Pure. */
	static float scale(double dist) {
		return LABEL * (float) Math.max(1.0, dist / 10.0);
	}

	/** "12.3s". Pure (unit-tested). */
	static String label(long respawnAt, long now) {
		return String.format(Locale.ROOT, "%.1fs", Math.max(0, respawnAt - now) / 1000.0);
	}

	/** Green just after the pot appears, yellow half way, red when the terracotta is about to come back. Pure. */
	static int color(long respawnAt, long now, boolean master) {
		float left = Math.max(0, respawnAt - now) / (float) (master ? MASTER_MS : FLOOR_MS);
		int r = (int) (255 * Math.min(1, 2 * (1 - left))), g = (int) (255 * Math.min(1, 2 * left));
		return 0xFF000000 | r << 16 | g << 8 | 0x40;
	}

	public static int active() {
		return RESPAWN.size();
	}

	static void clear() {
		RESPAWN.clear();
	}

	static void emitGizmos() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			skipLogged = false;
			clear();
		}
		if (RESPAWN.isEmpty()) return;
		if (!SkyVisualsClient.cfg().skyblock.terracottaTimers) {
			clear();
			return;
		}
		DungeonFloor.Floor floor = DungeonFloor.floor(mc);
		boolean master = floor != null && floor.master();
		long now = Util.getMillis();
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		for (Iterator<Map.Entry<BlockPos, Long>> it = RESPAWN.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<BlockPos, Long> e = it.next();
			if (now >= e.getValue()) {
				it.remove();
				continue;
			}
			Vec3 at = Vec3.atBottomCenterOf(e.getKey()).add(0, HEAD_HEIGHT, 0);
			WorldDraw.text(at, label(e.getValue(), now), color(e.getValue(), now, master), scale(eye.distanceTo(at)));
		}
	}
}
