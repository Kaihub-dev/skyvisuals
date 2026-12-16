package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dungeon helpers that show through walls (both off by default; Hypixel may not allow them):
 * <ul>
 * <li>Key mobs: starred mobs glow orange, Shadow Assassins red, secret bats purple; Wither and Blood keys get a box.</li>
 * <li>Secret helper: chests, levers, skulls (essence, redstone key) and dropped items near you get a box until you
 * use them.</li>
 * </ul>
 * Nothing is clicked for you. Boxes are per-tick gizmos drawn always on top.
 */
public final class DungeonEsp {
	static final int STARRED = 0xFFFFAA00, ASSASSIN = 0xFFFF4040, BAT = 0xFFC060FF, KEY = 0xFF50E0FF;
	static final int CHEST = 0xFFFFD24A, LEVER = 0xFF60FF80, SKULL = 0xFFB070FF, ITEM = 0xFF60D0FF;
	static final int RANGE = 16;
	private static final Map<Integer, Integer> glow = new HashMap<>();
	private static final Set<BlockPos> used = new HashSet<>();
	private static final List<BlockPos> levers = new ArrayList<>();
	private static Level usedIn;

	private DungeonEsp() {}

	public static void register() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() && SkyVisualsClient.cfg().dungeons.secretHelper) used.add(hit.getBlockPos().immutable());
			return InteractionResult.PASS;
		});
	}

	/** The outline colour for an entity, or null for none. Read by the glow mixins every frame. */
	public static Integer glowColor(Entity e) {
		return glow.isEmpty() ? null : glow.get(e.getId());
	}

	/** Called every client tick (inside the tick's gizmo collection). */
	public static void tick(Minecraft mc) {
		boolean mobs = SkyVisualsClient.cfg().dungeons.highlightMobs;
		boolean secrets = SkyVisualsClient.cfg().dungeons.secretHelper;
		if (mc.level != usedIn) {
			usedIn = mc.level;
			used.clear();
			levers.clear();
		}
		if (mc.level == null || mc.player == null || !(mobs || secrets) || !DungeonFloor.inDungeon(mc)) {
			glow.clear();
			return;
		}
		if (mobs) mobs(mc);
		else glow.clear();
		if (secrets) secrets(mc);
	}

	private static void mobs(Minecraft mc) {
		if (mc.level.getGameTime() % 5 == 0) {
			glow.clear();
			AABB near = mc.player.getBoundingBox().inflate(48);
			for (ArmorStand stand : mc.level.getEntitiesOfClass(ArmorStand.class, near, s -> s.hasCustomName())) {
				String name = ChatText.plain(stand.getCustomName().getString());
				if (!name.contains("✯")) continue;
				LivingEntity mob = mobUnder(mc, stand);
				if (mob != null) glow.put(mob.getId(), STARRED);
			}
			for (Player p : mc.level.getEntitiesOfClass(Player.class, near, p -> p != mc.player)) {
				if (ChatText.plain(p.getName().getString()).contains("Shadow Assassin")) glow.put(p.getId(), ASSASSIN);
			}
			for (Bat bat : mc.level.getEntitiesOfClass(Bat.class, near)) glow.put(bat.getId(), BAT);
		}
		for (ArmorStand stand : mc.level.getEntitiesOfClass(ArmorStand.class, mc.player.getBoundingBox().inflate(64), s -> s.hasCustomName())) {
			String name = ChatText.plain(stand.getCustomName().getString());
			if (name.contains("Wither Key") || name.contains("Blood Key")) {
				box(new AABB(stand.blockPosition()).inflate(0.1), KEY, name.contains("Blood") ? "Blood Key" : "Wither Key");
			}
		}
	}

	/** The mob a starred nametag belongs to: the closest non-stand living entity just below it. */
	static LivingEntity mobUnder(Minecraft mc, ArmorStand stand) {
		AABB below = new AABB(stand.getX() - 1, stand.getY() - 3, stand.getZ() - 1, stand.getX() + 1, stand.getY() + 0.5, stand.getZ() + 1);
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, below, e -> !(e instanceof ArmorStand) && e != mc.player && e.isAlive())) {
			double d = e.distanceToSqr(stand);
			if (d < bestD) {
				bestD = d;
				best = e;
			}
		}
		return best;
	}

	private static void secrets(Minecraft mc) {
		BlockPos at = mc.player.blockPosition();
		if (mc.level.getGameTime() % 20 == 0) {
			levers.clear();
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-RANGE, -8, -RANGE), at.offset(RANGE, 8, RANGE))) {
				if (mc.level.getBlockState(p).is(Blocks.LEVER)) levers.add(p.immutable());
			}
		}
		for (BlockPos p : levers) if (!used.contains(p)) box(new AABB(p).deflate(0.25), LEVER, null);
		int cx = at.getX() >> 4, cz = at.getZ() >> 4;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (BlockEntity be : mc.level.getChunk(cx + dx, cz + dz).getBlockEntities().values()) {
					BlockPos p = be.getBlockPos();
					if (used.contains(p) || p.distManhattan(at) > RANGE * 2) continue;
					if (be instanceof ChestBlockEntity) box(new AABB(p).deflate(0.06), CHEST, null);
					else if (be instanceof SkullBlockEntity) box(new AABB(p).deflate(0.25), SKULL, null);
				}
			}
		}
		for (ItemEntity item : mc.level.getEntitiesOfClass(ItemEntity.class, mc.player.getBoundingBox().inflate(RANGE))) {
			box(item.getBoundingBox().inflate(0.15), ITEM, null);
		}
	}

	private static void box(AABB box, int color, String label) {
		Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, 2, (color & 0x00FFFFFF) | 0x30000000)).setAlwaysOnTop();
		if (label != null) {
			Vec3 top = new Vec3(box.getCenter().x, box.maxY + 0.6, box.getCenter().z);
			Gizmos.billboardText(label, top, TextGizmo.Style.forColorAndCentered(color)).setAlwaysOnTop();
		}
	}
}
