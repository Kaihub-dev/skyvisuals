package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Enderman slayer beacon helper and the slayer tracker panel. The beacon helper only looks at blocks the client
 * already has loaded around you while a Voidgloom Seraph is nearby, and only draws boxes and an on-screen alert
 * (the boxes are hidden behind walls like normal blocks).
 */
public final class SlayerHelper {
	private static final int RADIUS = 14;
	public static final SlayerTracker TRACKER = new SlayerTracker();
	private static final List<BlockPos> BEACONS = new ArrayList<>();
	private static final Set<UUID> MARKED_BOSSES = new HashSet<>();
	private static int ticks;
	private static boolean seraphNearby;

	private SlayerHelper() {}

	private static SkyVisualsConfig.SkyBlock cfg() {
		return SkyVisualsClient.cfg().skyblock;
	}

	public static void onChat(Component message) {
		if (!cfg().slayerTracker) return;
		TRACKER.onChat(ChatText.plain(message.getString()), Util.getMillis());
	}

	private static boolean bossLabel(Entity e) {
		Component name = e.getCustomName();
		if (name == null) return false;
		String label = ChatText.plain(name.getString()).toLowerCase(Locale.ROOT);
		return label.contains("voidgloom seraph") || label.contains("enderman boss");
	}

	public static boolean isEndermanBoss(EnderMan mob) {
		return MARKED_BOSSES.contains(mob.getUUID()) || bossLabel(mob);
	}

	// SkyBlock can place the boss label on a separate stand above the mob.
	private static void findBossLabels(LocalPlayer player) {
		MARKED_BOSSES.clear();
		var level = player.level();
		for (ArmorStand tag : level.getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(48), SlayerHelper::bossLabel)) {
			EnderMan nearest = null;
			double best = Double.MAX_VALUE;
			for (EnderMan mob : level.getEntitiesOfClass(EnderMan.class, tag.getBoundingBox().inflate(1, 4, 1))) {
				double dy = tag.getY() - mob.getY();
				double dx = tag.getX() - mob.getX(), dz = tag.getZ() - mob.getZ();
				double horizontal = dx * dx + dz * dz;
				if (dy < 1 || dy > 4 || horizontal > 1 || !mob.isAlive()) continue;
				double distance = horizontal + Math.pow(dy - mob.getBbHeight(), 2);
				if (distance < best) {
					nearest = mob;
					best = distance;
				}
			}
			if (nearest != null) MARKED_BOSSES.add(nearest.getUUID());
		}
	}

	public static void tick(Minecraft mc) {
		ticks++;
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null) {
			MARKED_BOSSES.clear();
			BEACONS.clear();
			return;
		}
		if (SkyVisualsClient.cfg().world.endermanBossScale == 1) MARKED_BOSSES.clear();
		else if (ticks % 4 == 0) findBossLabels(player);
		if (cfg().slayerTracker && ticks % 10 == 0) TRACKER.onSidebar(Sidebar.lines(mc), Util.getMillis());
		if (!cfg().beaconHelper) {
			BEACONS.clear();
			return;
		}
		if (ticks % 10 == 0) {
			seraphNearby = false;
			for (Entity e : mc.level.getEntities(player, player.getBoundingBox().inflate(30))) {
				if (e.hasCustomName() && e.getCustomName().getString().contains("Voidgloom")) {
					seraphNearby = true;
					break;
				}
			}
		}
		if (ticks % 4 != 0) return;
		int before = BEACONS.size();
		BEACONS.clear();
		if (!seraphNearby) return;
		BlockPos center = player.blockPosition();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -RADIUS; dx <= RADIUS; dx++) {
			for (int dy = -6; dy <= 6; dy++) {
				for (int dz = -RADIUS; dz <= RADIUS; dz++) {
					p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					if (mc.level.getBlockState(p).is(Blocks.BEACON)) BEACONS.add(p.immutable());
				}
			}
		}
		if (BEACONS.size() > before && cfg().beaconAlert) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 2.0F, 1.0F));
		}
	}

	/** Beacons currently boxed (read by the client game test). */
	public static int beaconCount() {
		return BEACONS.size();
	}

	public static void emitGizmos() {
		if (BEACONS.isEmpty() || !cfg().beaconHelper) return;
		int color = cfg().beaconColor | 0xFF000000;
		for (BlockPos pos : BEACONS) {
			dev.skyvisuals.world.WorldDraw.box(new net.minecraft.world.phys.AABB(pos).inflate(0.02), color, 4.0F, ARGB.multiplyAlpha(color, 0.3F));
			Vec3 c = Vec3.atCenterOf(pos);
			dev.skyvisuals.world.WorldDraw.line(c, c.add(0, 12, 0), color, 3.0F);
		}
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getDebugOverlay().showDebugScreen()) return;
		Font font = mc.font;
		if (cfg().beaconHelper && cfg().beaconAlert && !BEACONS.isEmpty()) alert(g, font, mc.player);
		if (cfg().slayerTracker && TRACKER.sessionStart >= 0) panel(g, font);
	}

	private static void alert(GuiGraphicsExtractor g, Font font, LocalPlayer player) {
		BlockPos nearest = BEACONS.getFirst();
		double best = Double.MAX_VALUE;
		for (BlockPos b : BEACONS) {
			double d = player.distanceToSqr(Vec3.atCenterOf(b));
			if (d < best) {
				best = d;
				nearest = b;
			}
		}
		String text = String.format(Locale.ROOT, "BEACON  %.1fm", Math.sqrt(best));
		int w = font.width(text) * 2 + 20;
		int x = g.guiWidth() / 2 - w / 2;
		int y = g.guiHeight() / 2 - 60;
		boolean blink = (Util.getMillis() / 250) % 2 == 0;
		int color = cfg().beaconColor | 0xFF000000;
		Draw.panel(g, x, y, w, 24, 8, Draw.withOpacity(0xFF000000 | (blink ? color : 0x1E1F24), 0.85F), color);
		g.pose().pushMatrix();
		g.pose().translate(x + 10, y + 4);
		g.pose().scale(2, 2);
		g.text(font, text, 0, 0, 0xFFFFFFFF, true);
		g.pose().popMatrix();
		// direction arrow relative to where you look
		Vec3 to = Vec3.atCenterOf(nearest).subtract(player.position());
		double yawTo = Math.toDegrees(Math.atan2(-to.x, to.z));
		double rel = Math.toRadians(yawTo - player.getYRot());
		float ax = g.guiWidth() / 2f + (float) Math.sin(rel) * 22;
		float ay = y + 40 - (float) Math.cos(rel) * 10;
		Draw.circle(g, ax, ay, 3, color);
	}

	private static void panel(GuiGraphicsExtractor g, Font font) {
		SkyVisualsConfig.Hud hud = SkyVisualsClient.cfg().hud;
		long now = Util.getMillis();
		List<String[]> rows = new ArrayList<>();
		String status = switch (TRACKER.state) {
			case IDLE -> "Idle";
			case GRINDING -> "Grinding " + SlayerTracker.time(now - TRACKER.questStart);
			case BOSS -> "Boss " + SlayerTracker.time(now - TRACKER.bossSpawn);
		};
		rows.add(new String[] {"Status", status});
		rows.add(new String[] {"Last boss", SlayerTracker.time(TRACKER.lastBossMs)});
		rows.add(new String[] {"Last quest", SlayerTracker.time(TRACKER.lastQuestMs)});
		rows.add(new String[] {"Avg boss", SlayerTracker.time(TRACKER.averageBossMs())});
		// per-hour rate only once there is enough time for it to mean something
		boolean rate = now - TRACKER.sessionStart > 5 * 60_000L;
		rows.add(new String[] {"Kills", TRACKER.kills + (rate ? String.format(Locale.ROOT, "  (%.1f/h)", TRACKER.bossesPerHour(now)) : "")});
		if (TRACKER.rngXp >= 0) rows.add(new String[] {"RNG meter", String.format(Locale.ROOT, "%,d XP", TRACKER.rngXp)});
		int shown = 0;
		for (Map.Entry<String, Integer> d : TRACKER.drops.entrySet()) {
			if (shown++ >= 4) break;
			rows.add(new String[] {d.getKey(), "x" + d.getValue()});
		}
		int w = 130;
		int h = 16 + rows.size() * 10 + 4;
		int x = 2;
		int y = 100;
		Draw.panel(g, x, y, w, h, Math.min(hud.cornerRadius, 8), Draw.withOpacity(hud.hotbarBackgroundColor | 0xFF000000, 0.85F), hud.borderColor);
		g.text(font, "Slayer", x + 6, y + 4, Draw.lerpColor(hud.selectedSlotColor | 0xFF000000, 0xFFFFFFFF, 0.5F), false);
		int ry = y + 16;
		for (String[] r : rows) {
			String label = font.plainSubstrByWidth(r[0], 74);
			g.text(font, label, x + 6, ry, Draw.TEXT_DIM, false);
			g.text(font, r[1], x + w - 6 - font.width(r[1]), ry, Draw.TEXT, false);
			ry += 10;
		}
	}
}
