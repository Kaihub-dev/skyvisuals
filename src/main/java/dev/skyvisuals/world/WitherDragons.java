package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Util;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * Wither King room (Floor 7 / Master Mode 7): an outline around each dragon's statue area in its colour, and a
 * countdown over it while that dragon is spawning. A spawn is announced by flame particles rising at the statue a few
 * seconds before the dragon appears; the first flame inside an area starts its {@link #SPAWN_MS} countdown.
 */
public final class WitherDragons {
	/** Time from the first spawn flames to the dragon appearing. */
	static final long SPAWN_MS = 5_000;
	/** After a countdown, flames in the same area are part of that spawn until this long has passed. */
	static final long SAME_SPAWN_MS = 10_000;
	/** Label size (name-tag scale) and how long "SPAWNED" stays up after the countdown. */
	static final float LABEL = 4;
	static final long SPAWNED_MS = 2_000;

	enum Dragon {
		RED("Red", 0xFFFF5555, new AABB(14.5, 13, 45.5, 39.5, 28, 70.5)),
		ORANGE("Orange", 0xFFFFAA00, new AABB(72, 8, 47, 102, 28, 77)),
		GREEN("Green", 0xFF55FF55, new AABB(7, 8, 80, 37, 28, 110)),
		BLUE("Blue", 0xFF55FFFF, new AABB(71.5, 16, 82.5, 96.5, 26, 107.5)),
		PURPLE("Purple", 0xFFAA00AA, new AABB(45.5, 13, 113.5, 68.5, 23, 136.5));

		final String label;
		final int color;
		final AABB area;
		/** When this dragon appears (ms clock), 0 when it is not spawning. */
		long spawnAt;

		Dragon(String label, int color, AABB area) {
			this.label = label;
			this.color = color;
			this.area = area;
		}
	}

	private WitherDragons() {}

	/** Called for every particle the client creates. */
	public static void onParticle(ParticleOptions options, double x, double y, double z) {
		if (options.getType() != ParticleTypes.FLAME || !(SkyVisualsClient.cfg().skyblock.dragonTimers || SkyVisualsClient.cfg().dungeons.dragonHud)) return;
		if (!DungeonFloor.inWitherKingRoom(Minecraft.getInstance())) return;
		long now = Util.getMillis();
		Dragon before = null;
		for (Dragon d : Dragon.values()) if (d.area.contains(x, y, z)) before = d;
		long wasAt = before == null ? 0 : before.spawnAt;
		Dragon d = flames(x, y, z, now);
		if (d != null && d.spawnAt != wasAt && SkyVisualsClient.cfg().dungeons.dragonHud) announce(d);
	}

	/** Flames at a point: starts that area's countdown unless it is already spawning. Pure apart from the state. */
	static Dragon flames(double x, double y, double z, long now) {
		for (Dragon d : Dragon.values()) {
			if (!d.area.contains(x, y, z)) continue;
			if (d.spawnAt == 0 || now - d.spawnAt > SAME_SPAWN_MS - SPAWN_MS) d.spawnAt = now + SPAWN_MS;
			return d;
		}
		return null;
	}

	/** A big title in the dragon's colour when it starts spawning. */
	private static void announce(Dragon d) {
		var hud = Minecraft.getInstance().gui.hud;
		hud.setTimes(0, 40, 10);
		hud.setSubtitle(net.minecraft.network.chat.Component.literal("spawning in 5 s").withColor(0xFFFFFF));
		hud.setTitle(net.minecraft.network.chat.Component.literal(d.label.toUpperCase(Locale.ROOT) + " DRAGON").withColor(d.color & 0xFFFFFF));
		dev.skyvisuals.hud.Notifications.push(d.label + " dragon spawning", d.color | 0xFF000000);
	}

	/** One line of the dragon HUD list. */
	public record HudLine(String text, int color) {}

	/** Dragons that are spawning (with their countdown) or alive, for the HUD list; empty outside the room. */
	public static java.util.List<HudLine> hudLines(Minecraft mc) {
		if (mc.level == null || !DungeonFloor.inWitherKingRoom(mc)) return java.util.List.of();
		long now = Util.getMillis();
		java.util.List<HudLine> out = new java.util.ArrayList<>();
		for (Dragon d : Dragon.values()) {
			boolean spawning = d.spawnAt != 0 && now < d.spawnAt;
			boolean alive = !mc.level.getEntitiesOfClass(EnderDragon.class, d.area.inflate(20)).isEmpty();
			if (spawning) out.add(new HudLine(label(d, now), d.color));
			else if (alive) out.add(new HudLine(d.label + " alive", d.color));
		}
		return out;
	}

	/** "Red 3.4s" while counting down, "Red SPAWNED" just after, else just the name. Pure (unit-tested). */
	static String label(Dragon d, long now) {
		if (d.spawnAt != 0 && now < d.spawnAt) return String.format(Locale.ROOT, "%s %.1fs", d.label, (d.spawnAt - now) / 1000.0);
		if (d.spawnAt != 0 && now < d.spawnAt + SPAWNED_MS) return d.label + " SPAWNED";
		return d.label;
	}

	static void reset() {
		for (Dragon d : Dragon.values()) d.spawnAt = 0;
	}

	static void emitGizmos() {
		Minecraft mc = Minecraft.getInstance();
		boolean timers = SkyVisualsClient.cfg().skyblock.dragonTimers;
		if (!(timers || SkyVisualsClient.cfg().dungeons.dragonHud) || !DungeonFloor.inWitherKingRoom(mc)) {
			reset();
			return;
		}
		if (!timers) return;
		long now = Util.getMillis();
		for (Dragon d : Dragon.values()) {
			boolean spawning = d.spawnAt != 0 && now < d.spawnAt;
			boolean alive = !mc.level.getEntitiesOfClass(EnderDragon.class, d.area).isEmpty();
			int fill = spawning ? (d.color & 0x00FFFFFF) | 0x30000000 : 0;
			WorldDraw.box(d.area, d.color, alive || spawning ? 4 : 2, fill);
			Vec3 top = new Vec3(d.area.getCenter().x, d.area.maxY + 1, d.area.getCenter().z);
			WorldDraw.text(top, alive && !spawning ? d.label + " ALIVE" : label(d, now), d.color, LABEL);
		}
	}
}
