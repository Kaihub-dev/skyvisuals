package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Boss helpers (off by default; Hypixel may not allow them). They only show the answer:
 * <ul>
 * <li>Livid finder (F5 / M5): the Livid whose colour matches the wool block in the arena glows.</li>
 * <li>Simon Says (F7 / M7 device): the buttons numbered in the order the lanterns flashed.</li>
 * <li>Arrow alignment (F7 / M7 device): the path from the lime to the red wool and clicks needed per frame.</li>
 * </ul>
 * Positions come from community solvers, not checked by us.
 */
public final class BossHelpers {
	/** The block whose colour names the real Livid. */
	static final BlockPos LIVID_BLOCK = new BlockPos(5, 109, 42);
	/** Simon Says: the lantern wall (x 111, y 120..123, z 92..95) and its buttons one block west. */
	static final int SIMON_X = 111, SIMON_Y = 120, SIMON_Z = 92;
	/** Arrow alignment device: the frames' wall area. */
	static final AABB ARROW_AREA = new AABB(-3, 119, 74, 1, 126, 80);

	private static int lividId = -1;
	private static final List<BlockPos> simon = new ArrayList<>();
	private static final boolean[] lit = new boolean[16];
	private static long lastFlash;
	private static Level seenIn;

	private BossHelpers() {}

	public static void register() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() && !simon.isEmpty() && hit.getBlockPos().equals(simon.getFirst().west())) simon.removeFirst();
			return InteractionResult.PASS;
		});
	}

	/** The outline colour for an entity, or null. */
	public static Integer glowColor(Entity e) {
		return e.getId() == lividId ? 0xFF55FF55 : null;
	}

	public static void tick(Minecraft mc) {
		if (mc.level != seenIn) {
			seenIn = mc.level;
			simon.clear();
			lividId = -1;
		}
		var d = SkyVisualsClient.cfg().dungeons;
		if (mc.level == null || mc.player == null || !(d.lividFinder || d.deviceHelper) || !DungeonFloor.inDungeon(mc)) {
			lividId = -1;
			return;
		}
		DungeonFloor.Floor floor = DungeonFloor.floor(mc);
		if (d.lividFinder && floor != null && floor.number() == 5) livid(mc);
		else lividId = -1;
		if (d.deviceHelper && floor != null && floor.number() == 7) {
			simonSays(mc);
			arrows(mc);
		}
	}

	// ---- Livid ----

	private static void livid(Minecraft mc) {
		String color = colorOf(BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(LIVID_BLOCK).getBlock()).getPath());
		String name = lividName(color);
		lividId = -1;
		if (name == null) return;
		for (Player p : mc.level.players()) {
			if (ChatText.plain(p.getName().getString()).contains(name)) {
				lividId = p.getId();
				Gizmos.billboardText("Real Livid", p.position().add(0, p.getBbHeight() + 0.8, 0), TextGizmo.Style.forColorAndCentered(0xFF55FF55)).setAlwaysOnTop();
				return;
			}
		}
	}

	/** The dye colour in a block id ("red_wool" -> "red"), or "". Pure (unit-tested). */
	static String colorOf(String blockId) {
		for (String suffix : new String[] {"_wool", "_stained_glass", "_terracotta", "_concrete", "_carpet"}) {
			if (blockId.endsWith(suffix)) return blockId.substring(0, blockId.length() - suffix.length());
		}
		return "";
	}

	/** The Livid a colour belongs to, or null. Pure (unit-tested). */
	static String lividName(String color) {
		return switch (color) {
			case "white" -> "Vendetta Livid";
			case "magenta", "pink" -> "Crossed Livid";
			case "red" -> "Hockey Livid";
			case "gray" -> "Doctor Livid";
			case "green" -> "Frog Livid";
			case "lime" -> "Smile Livid";
			case "blue" -> "Scream Livid";
			case "purple" -> "Purple Livid";
			case "yellow" -> "Arcade Livid";
			default -> null;
		};
	}

	// ---- Simon Says ----

	private static void simonSays(Minecraft mc) {
		if (mc.player.distanceToSqr(SIMON_X, SIMON_Y + 2, SIMON_Z + 2) > 15 * 15) return;
		long now = mc.level.getGameTime();
		for (int i = 0; i < 16; i++) {
			BlockPos p = new BlockPos(SIMON_X, SIMON_Y + i / 4, SIMON_Z + i % 4);
			boolean on = mc.level.getBlockState(p).is(Blocks.SEA_LANTERN);
			if (on && !lit[i]) {
				if (now - lastFlash > 30) simon.clear(); // a new showing of the sequence starts
				if (!simon.contains(p)) simon.add(p);
				lastFlash = now;
			}
			lit[i] = on;
		}
		for (int i = 0; i < simon.size(); i++) {
			BlockPos button = simon.get(i).west();
			int color = i == 0 ? 0xFF55FF55 : i == 1 ? 0xFFFFD24A : 0xFFFF5555;
			Gizmos.cuboid(new AABB(button).deflate(0.3), GizmoStyle.strokeAndFill(color, 2, (color & 0xFFFFFF) | 0x40000000)).setAlwaysOnTop();
			Gizmos.billboardText(String.valueOf(i + 1), Vec3.atCenterOf(button).add(-0.6, 0, 0), TextGizmo.Style.forColorAndCentered(color)).setAlwaysOnTop();
		}
	}

	// ---- Arrow alignment ----

	private static void arrows(Minecraft mc) {
		if (!mc.player.getBoundingBox().inflate(12).intersects(ARROW_AREA)) return;
		List<ItemFrame> frames = mc.level.getEntitiesOfClass(ItemFrame.class, ARROW_AREA);
		if (frames.isEmpty()) return;
		Direction facing = frames.getFirst().getDirection();
		if (facing.getAxis().isVertical()) return;
		Direction right = facing.getCounterClockWise();
		Map<Long, ItemFrame> grid = new HashMap<>();
		long start = Long.MIN_VALUE, end = Long.MIN_VALUE;
		for (ItemFrame f : frames) {
			if (f.getDirection() != facing) continue;
			BlockPos pos = f.blockPosition();
			long key = key(pos.getY(), along(pos, right));
			String behind = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos.relative(facing.getOpposite())).getBlock()).getPath();
			if (behind.equals("lime_wool")) start = key;
			else if (behind.equals("red_wool")) end = key;
			if (f.getItem().is(Items.ARROW) || behind.endsWith("_wool")) grid.put(key, f);
		}
		if (start == Long.MIN_VALUE || end == Long.MIN_VALUE) return;
		List<Long> path = path(grid.keySet(), start, end);
		for (int i = 0; i + 1 < path.size(); i++) {
			ItemFrame f = grid.get(path.get(i));
			if (f == null || !f.getItem().is(Items.ARROW)) continue;
			int clicks = clicks(f.getRotation(), rotationFor(path.get(i), path.get(i + 1)));
			int color = clicks == 0 ? 0xFF55FF55 : 0xFFFFD24A;
			Vec3 at = f.position().add(Vec3.atLowerCornerOf(facing.getUnitVec3i()).scale(0.2));
			Gizmos.billboardText(clicks == 0 ? "ok" : String.valueOf(clicks), at, TextGizmo.Style.forColorAndCentered(color)).setAlwaysOnTop();
		}
	}

	static long key(int y, int col) {
		return ((long) y << 32) | (col & 0xFFFFFFFFL);
	}

	private static int along(BlockPos p, Direction d) {
		return p.getX() * d.getStepX() + p.getZ() * d.getStepZ();
	}

	/** Shortest path through cells (4-neighbour, keys from {@link #key}), start to end inclusive; empty if none. Pure (unit-tested). */
	static List<Long> path(java.util.Set<Long> cells, long start, long end) {
		Map<Long, Long> from = new HashMap<>();
		Deque<Long> queue = new ArrayDeque<>();
		queue.add(start);
		from.put(start, start);
		while (!queue.isEmpty()) {
			long c = queue.poll();
			if (c == end) break;
			int y = (int) (c >> 32), col = (int) c;
			for (long n : new long[] {key(y + 1, col), key(y - 1, col), key(y, col + 1), key(y, col - 1)}) {
				if (cells.contains(n) && !from.containsKey(n)) {
					from.put(n, c);
					queue.add(n);
				}
			}
		}
		if (!from.containsKey(end)) return List.of();
		List<Long> out = new ArrayList<>();
		for (long c = end; ; c = from.get(c)) {
			out.addFirst(c);
			if (c == start) break;
		}
		return out;
	}

	/**
	 * Frame rotation (0..7, 45 degrees clockwise each) that points the arrow item from one cell to the next. The arrow
	 * sprite points up-right at rotation 0, so right = 1, down = 3, left = 5, up = 7. Pure (unit-tested).
	 */
	static int rotationFor(long from, long to) {
		int dy = (int) (to >> 32) - (int) (from >> 32);
		int dc = (int) to - (int) from;
		if (dc > 0) return 1;
		if (dy < 0) return 3;
		if (dc < 0) return 5;
		return 7;
	}

	/** Clicks to turn a frame from one rotation to another (each click turns it one step). Pure (unit-tested). */
	static int clicks(int now, int target) {
		return Math.floorMod(target - now, 8);
	}
}
