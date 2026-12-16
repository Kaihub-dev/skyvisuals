package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dungeon puzzle helpers (off by default; Hypixel may not allow them). They only show the answer:
 * <ul>
 * <li>Three Weirdos: the chest of the NPC whose line marks them as having the reward.</li>
 * <li>Higher or Lower (blazes): every blaze numbered by health, lowest green, highest red.</li>
 * <li>Creeper Beams: lines between the sea lantern pairs whose beam passes through the creeper.</li>
 * <li>Tic Tac Toe: the best free square, from the item frame maps.</li>
 * </ul>
 */
public final class PuzzleSolvers {
	/** "[NPC] Name: line". */
	static final Pattern NPC = Pattern.compile("^\\[NPC] ([A-Za-z]+): (.+)$");
	/** Lines from the NPC that has the reward (the community-known answer list). */
	static final List<String> WEIRDO_ANSWERS = List.of(
		"The reward is not in my chest!",
		"At least one of them's lying, and the reward is not in my chest.",
		"My chest doesn't have the reward. We are all telling the truth.",
		"My chest has the reward and I'm telling the truth!",
		"The reward isn't in any of our chests.",
		"Both of them are telling the truth. Also,");
	static final Pattern BLAZE_HP = Pattern.compile("Blaze.*?([\\d,]+)/([\\d,]+)");
	private static String weirdo = "";
	private static Level weirdoIn;
	private static final int[] PAIR_COLORS = {0xFFFF5555, 0xFF55FF55, 0xFF5599FF, 0xFFFFFF55, 0xFFFF55FF, 0xFF55FFFF};

	private PuzzleSolvers() {}

	public static void onChat(Component message) {
		if (!SkyVisualsClient.cfg().dungeons.puzzleSolvers) return;
		String who = weirdoAnswer(ChatText.plain(message.getString()));
		if (who != null) {
			weirdo = who;
			weirdoIn = Minecraft.getInstance().level;
		}
	}

	/** The NPC a chat line marks as having the reward, or null. Pure (unit-tested). */
	static String weirdoAnswer(String line) {
		Matcher m = NPC.matcher(line.strip());
		if (!m.matches()) return null;
		String said = m.group(2).strip();
		for (String a : WEIRDO_ANSWERS) if (said.startsWith(a)) return m.group(1);
		return null;
	}

	/** Called every client tick (inside the tick's gizmo collection). */
	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || !SkyVisualsClient.cfg().dungeons.puzzleSolvers || !DungeonFloor.inDungeon(mc)) return;
		if (weirdoIn != mc.level) weirdo = "";
		threeWeirdos(mc);
		blazes(mc);
		creeperBeams(mc);
		ticTacToe(mc);
		iceFill(mc);
	}

	// ---- Three Weirdos ----

	private static void threeWeirdos(Minecraft mc) {
		if (weirdo.isEmpty()) return;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(24))) {
			if (!ChatText.plain(e.getName().getString()).equals(weirdo) && !(e.hasCustomName() && ChatText.plain(e.getCustomName().getString()).contains(weirdo))) continue;
			BlockPos at = e.blockPosition();
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 1, 2))) {
				if (mc.level.getBlockState(p).is(Blocks.CHEST)) {
					box(new AABB(p).deflate(0.03), 0xFF55FF55, "Reward");
					return;
				}
			}
		}
	}

	// ---- Higher or Lower ----

	private static void blazes(Minecraft mc) {
		record Blaze(ArmorStand stand, int hp) {}
		List<Blaze> list = new ArrayList<>();
		for (ArmorStand s : mc.level.getEntitiesOfClass(ArmorStand.class, mc.player.getBoundingBox().inflate(32), ArmorStand::hasCustomName)) {
			int hp = blazeHp(ChatText.plain(s.getCustomName().getString()));
			if (hp >= 0) list.add(new Blaze(s, hp));
		}
		if (list.size() < 2) return;
		list.sort(Comparator.comparingInt(Blaze::hp));
		for (int i = 0; i < list.size(); i++) {
			ArmorStand s = list.get(i).stand();
			int color = i == 0 ? 0xFF55FF55 : i == list.size() - 1 ? 0xFFFF5555 : 0xFFFFFFFF;
			AABB b = new AABB(s.getX() - 0.4, s.getY() - 2, s.getZ() - 0.4, s.getX() + 0.4, s.getY() - 0.2, s.getZ() + 0.4);
			box(b, color, String.valueOf(i + 1));
		}
	}

	/** Current health from a blaze nametag ("[Lv15] Blaze 1,234/2,000❤"), or -1. Pure (unit-tested). */
	static int blazeHp(String name) {
		Matcher m = BLAZE_HP.matcher(name);
		if (!m.find()) return -1;
		try {
			return Integer.parseInt(m.group(1).replace(",", ""));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	// ---- Creeper Beams ----

	private static void creeperBeams(Minecraft mc) {
		if (mc.level.getGameTime() % 10 != 0 && lastBeams.isEmpty()) return;
		if (mc.level.getGameTime() % 10 == 0) {
			lastBeams = List.of();
			List<Creeper> creepers = mc.level.getEntitiesOfClass(Creeper.class, mc.player.getBoundingBox().inflate(20));
			if (creepers.isEmpty()) return;
			Creeper c = creepers.getFirst();
			BlockPos at = c.blockPosition();
			List<Vec3> lanterns = new ArrayList<>();
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-15, -8, -15), at.offset(15, 12, 15))) {
				if (mc.level.getBlockState(p).is(Blocks.SEA_LANTERN)) lanterns.add(Vec3.atCenterOf(p));
			}
			lastBeams = beamPairs(lanterns, c.getBoundingBox().getCenter(), 0.9);
		}
		for (int i = 0; i < lastBeams.size(); i++) {
			Vec3[] pair = lastBeams.get(i);
			int color = PAIR_COLORS[i % PAIR_COLORS.length];
			Gizmos.line(pair[0], pair[1], color, 3).setAlwaysOnTop();
			box(new AABB(BlockPos.containing(pair[0])).inflate(0.03), color, null);
			box(new AABB(BlockPos.containing(pair[1])).inflate(0.03), color, null);
		}
	}

	private static List<Vec3[]> lastBeams = List.of();

	/** Lantern pairs whose line passes within {@code radius} of the creeper, each lantern used once, best first. Pure (unit-tested). */
	static List<Vec3[]> beamPairs(List<Vec3> lanterns, Vec3 creeper, double radius) {
		record Pair(int a, int b, double d) {}
		List<Pair> pairs = new ArrayList<>();
		for (int i = 0; i < lanterns.size(); i++) {
			for (int j = i + 1; j < lanterns.size(); j++) {
				Vec3 a = lanterns.get(i), b = lanterns.get(j);
				if (a.distanceTo(b) < 6) continue;
				double d = distanceToSegment(creeper, a, b);
				if (d <= radius) pairs.add(new Pair(i, j, d));
			}
		}
		pairs.sort(Comparator.comparingDouble(Pair::d));
		boolean[] used = new boolean[lanterns.size()];
		List<Vec3[]> out = new ArrayList<>();
		for (Pair p : pairs) {
			if (used[p.a()] || used[p.b()]) continue;
			used[p.a()] = used[p.b()] = true;
			out.add(new Vec3[] {lanterns.get(p.a()), lanterns.get(p.b())});
		}
		return out;
	}

	static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double t = Math.clamp(p.subtract(a).dot(ab) / ab.lengthSqr(), 0, 1);
		return p.distanceTo(a.add(ab.scale(t)));
	}

	// ---- Ice Fill ----

	private static List<Vec3> icePath = List.of();
	private static BlockPos iceFrom;

	/** Standing on the ice: a path over every ice block not walked on yet, recomputed when you move a block. */
	private static void iceFill(Minecraft mc) {
		BlockPos under = BlockPos.containing(mc.player.getX(), mc.player.getY() - 0.2, mc.player.getZ());
		var state = mc.level.getBlockState(under);
		if (!state.is(Blocks.ICE) && !state.is(Blocks.PACKED_ICE)) {
			icePath = List.of();
			iceFrom = null;
			return;
		}
		if (!under.equals(iceFrom)) {
			iceFrom = under.immutable();
			int r = 8, size = r * 2 + 1;
			boolean[][] free = new boolean[size][size];
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					free[dx + r][dz + r] = mc.level.getBlockState(under.offset(dx, 0, dz)).is(Blocks.ICE)
						&& mc.level.getBlockState(under.offset(dx, 1, dz)).isAir();
				}
			}
			List<int[]> cells = icePath(free, r, r);
			List<Vec3> out = new ArrayList<>();
			for (int[] c : cells) out.add(new Vec3(under.getX() + c[0] - r + 0.5, under.getY() + 1.05, under.getZ() + c[1] - r + 0.5));
			icePath = out;
		}
		for (int i = 0; i + 1 < icePath.size(); i++) Gizmos.line(icePath.get(i), icePath.get(i + 1), 0xFF55FFFF, 3).setAlwaysOnTop();
	}

	/**
	 * A walk from (sx, sz) that steps once on every free cell (4 directions), or an empty list when there is none. The
	 * start cell need not be free (you may stand on packed ice). Depth-first search, fewest-exits first. Pure (unit-tested).
	 */
	static List<int[]> icePath(boolean[][] free, int sx, int sz) {
		int total = 0;
		for (boolean[] row : free) for (boolean b : row) if (b) total++;
		boolean[][] seen = new boolean[free.length][free[0].length];
		List<int[]> path = new ArrayList<>();
		path.add(new int[] {sx, sz});
		seen[sx][sz] = true;
		int need = free[sx][sz] ? total - 1 : total;
		long[] budget = {300_000};
		return walk(free, seen, path, sx, sz, need, budget) ? path : List.of();
	}

	private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	private static boolean walk(boolean[][] free, boolean[][] seen, List<int[]> path, int x, int z, int left, long[] budget) {
		if (left == 0) return true;
		if (--budget[0] < 0) return false;
		List<int[]> next = new ArrayList<>();
		for (int[] s : STEPS) {
			int nx = x + s[0], nz = z + s[1];
			if (open(free, seen, nx, nz)) next.add(new int[] {nx, nz, exits(free, seen, nx, nz)});
		}
		next.sort(java.util.Comparator.comparingInt(n -> n[2]));
		for (int[] n : next) {
			seen[n[0]][n[1]] = true;
			path.add(new int[] {n[0], n[1]});
			if (walk(free, seen, path, n[0], n[1], left - 1, budget)) return true;
			path.removeLast();
			seen[n[0]][n[1]] = false;
		}
		return false;
	}

	private static boolean open(boolean[][] free, boolean[][] seen, int x, int z) {
		return x >= 0 && z >= 0 && x < free.length && z < free[0].length && free[x][z] && !seen[x][z];
	}

	private static int exits(boolean[][] free, boolean[][] seen, int x, int z) {
		int n = 0;
		for (int[] s : STEPS) if (open(free, seen, x + s[0], z + s[1])) n++;
		return n;
	}

	// ---- Tic Tac Toe ----

	/** The map pixel read for a mark, and its colour ids (X, O). From community solvers, not checked by us. */
	static final int MARK_PIXEL = 8256, X_COLOR = 114, O_COLOR = 33;

	private static void ticTacToe(Minecraft mc) {
		List<ItemFrame> frames = mc.level.getEntitiesOfClass(ItemFrame.class, mc.player.getBoundingBox().inflate(16), f -> f.getItem().is(Items.FILLED_MAP));
		if (frames.isEmpty()) return;
		Direction facing = frames.getFirst().getDirection();
		if (facing.getAxis().isVertical()) return;
		BlockPos ref = frames.getFirst().blockPosition();
		// cells: frame and button spots in the frames' wall plane, keyed by (row from top, column along the wall)
		List<BlockPos> cells = new ArrayList<>();
		List<Character> marks = new ArrayList<>();
		for (ItemFrame f : frames) {
			if (f.getDirection() != facing || !samePlane(f.blockPosition(), ref, facing)) continue;
			cells.add(f.blockPosition());
			marks.add(mark(MapItem.getSavedData(f.getItem(), mc.level)));
		}
		for (BlockPos p : BlockPos.betweenClosed(ref.offset(-4, -4, -4), ref.offset(4, 4, 4))) {
			if (samePlane(p, ref, facing) && mc.level.getBlockState(p).getBlock() instanceof ButtonBlock && !cells.contains(p)) {
				cells.add(p.immutable());
				marks.add(' ');
			}
		}
		if (cells.size() != 9) return;
		Direction along = facing.getClockWise();
		int minRow = Integer.MAX_VALUE, minCol = Integer.MAX_VALUE;
		for (BlockPos p : cells) {
			minRow = Math.min(minRow, -p.getY());
			minCol = Math.min(minCol, along(p, along));
		}
		char[] board = new char[9];
		BlockPos[] where = new BlockPos[9];
		for (int i = 0; i < 9; i++) {
			int r = -cells.get(i).getY() - minRow, c = along(cells.get(i), along) - minCol;
			if (r < 0 || r > 2 || c < 0 || c > 2 || where[r * 3 + c] != null) return;
			board[r * 3 + c] = marks.get(i);
			where[r * 3 + c] = cells.get(i);
		}
		int move = bestMove(board, playerMark(board));
		if (move >= 0) box(new AABB(where[move]).deflate(0.05), 0xFF55FF55, "Here");
	}

	private static boolean samePlane(BlockPos p, BlockPos ref, Direction facing) {
		return facing.getAxis() == Direction.Axis.X ? p.getX() == ref.getX() : p.getZ() == ref.getZ();
	}

	private static int along(BlockPos p, Direction d) {
		return p.getX() * d.getStepX() + p.getZ() * d.getStepZ();
	}

	private static char mark(MapItemSavedData data) {
		if (data == null) return ' ';
		int c = data.colors[MARK_PIXEL] & 0xFF;
		return c == X_COLOR ? 'X' : c == O_COLOR ? 'O' : ' ';
	}

	/** Whose turn it is: the side with fewer marks (X on a tie). Pure (unit-tested). */
	static char playerMark(char[] b) {
		int x = 0, o = 0;
		for (char c : b) {
			if (c == 'X') x++;
			else if (c == 'O') o++;
		}
		return o < x ? 'O' : 'X';
	}

	/** The best square for {@code me} by minimax, or -1 when the game is over. Pure (unit-tested). */
	static int bestMove(char[] board, char me) {
		if (winner(board) != ' ') return -1;
		int best = -1, bestScore = Integer.MIN_VALUE;
		for (int i = 0; i < 9; i++) {
			if (board[i] != ' ') continue;
			board[i] = me;
			int s = -negamax(board, other(me), 1);
			board[i] = ' ';
			if (s > bestScore) {
				bestScore = s;
				best = i;
			}
		}
		return best;
	}

	private static int negamax(char[] b, char turn, int depth) {
		char w = winner(b);
		if (w != ' ') return w == turn ? 10 - depth : depth - 10;
		int best = Integer.MIN_VALUE;
		boolean any = false;
		for (int i = 0; i < 9; i++) {
			if (b[i] != ' ') continue;
			any = true;
			b[i] = turn;
			best = Math.max(best, -negamax(b, other(turn), depth + 1));
			b[i] = ' ';
		}
		return any ? best : 0;
	}

	private static char other(char c) {
		return c == 'X' ? 'O' : 'X';
	}

	static char winner(char[] b) {
		int[][] lines = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};
		for (int[] l : lines) if (b[l[0]] != ' ' && b[l[0]] == b[l[1]] && b[l[1]] == b[l[2]]) return b[l[0]];
		return ' ';
	}

	private static void box(AABB box, int color, String label) {
		Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, 2, (color & 0x00FFFFFF) | 0x30000000)).setAlwaysOnTop();
		if (label != null) {
			Vec3 top = new Vec3(box.getCenter().x, box.maxY + 0.5, box.getCenter().z);
			Gizmos.billboardText(label, top, TextGizmo.Style.forColorAndCentered(color)).setAlwaysOnTop();
		}
	}
}
