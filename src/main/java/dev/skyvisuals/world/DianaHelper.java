package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Risky. Mythological Ritual (Diana): each use of the Ancestral Spade sends a trail of lava drip particles toward the
 * next burrow. The trail is fitted to a line and drawn as a guess arrow; when two lines from different spots cross,
 * the crossing is marked as the burrow guess. Digging a burrow clears the lines.
 */
public final class DianaHelper {
	/** How long after a spade use its particles are collected. */
	private static final long LISTEN_MS = 3000;
	/** Particles further than this from where the spade was used are someone else's. */
	private static final double REACH = 40;
	private static final double RAY_LENGTH = 160;
	/** Two lines from spots closer than this cross too unreliably. */
	private static final double MIN_SPREAD = 4;
	private static final int ARROW = 0xFFFFAA00;
	private static final int GUESS = 0xFF55FFFF;

	/** A guess line: where it starts (x, y, z) and its direction on the ground (dx, dz, unit length). */
	public record Ray(double x, double y, double z, double dx, double dz) {}

	private static final List<double[]> points = new ArrayList<>();
	private static final List<Ray> rays = new ArrayList<>();
	private static @Nullable Vec3 usedAt;
	private static long usedTime;
	private static @Nullable ClientLevel lastLevel;

	private DianaHelper() {}

	private static boolean enabled() {
		return SkyVisualsClient.cfg().skyblock.dianaHelper;
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide()) spadeUsed(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) spadeUsed(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
	}

	public static void spadeUsed(Player player, ItemStack stack) {
		if (!enabled() || !isSpade(stack)) return;
		long now = Util.getMillis();
		if (usedAt != null && now - usedTime < 500) return;
		finishRay();
		usedAt = player.position();
		usedTime = now;
		points.clear();
	}

	/** The SkyBlock id ANCESTRAL_SPADE (a local rename does not matter). */
	static boolean isSpade(ItemStack stack) {
		net.minecraft.world.item.component.CustomData data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		return data != null && "ANCESTRAL_SPADE".equals(data.copyTag().getStringOr("id", ""));
	}

	/** Every particle the client makes (ParticleEngineMixin). */
	public static void onParticle(ParticleOptions options, double x, double y, double z) {
		Vec3 from = usedAt;
		if (from == null || options.getType() != ParticleTypes.DRIPPING_LAVA || !enabled()) return;
		if (Util.getMillis() - usedTime > LISTEN_MS) return;
		double ddx = x - from.x, ddz = z - from.z;
		if (ddx * ddx + ddz * ddz > REACH * REACH) return;
		points.add(new double[] {x, y, z});
	}

	public static void onChat(Component message) {
		String line = ChatText.plain(message.getString());
		if (line.startsWith("You dug out a Griffin Burrow") || line.startsWith("You finished the Griffin burrow chain")) clear();
	}

	public static void clear() {
		rays.clear();
		points.clear();
		usedAt = null;
	}

	/** Turns the collected particles into a line, keeping the last two lines. */
	private static void finishRay() {
		Vec3 from = usedAt;
		if (from == null) return;
		Ray ray = fit(points, from.x, from.y, from.z);
		points.clear();
		usedAt = null;
		if (ray == null) return;
		if (!rays.isEmpty()) {
			Ray last = rays.getLast();
			if (Math.hypot(last.x - ray.x, last.z - ray.z) < MIN_SPREAD) rays.removeLast();
		}
		rays.add(ray);
		while (rays.size() > 2) rays.removeFirst();
	}

	/**
	 * Fits a line through particle points on the ground plane (principal axis), pointing away from where the spade
	 * was used. Null with fewer than 3 points or no clear direction.
	 */
	public static @Nullable Ray fit(List<double[]> pts, double sx, double sy, double sz) {
		if (pts.size() < 3) return null;
		double mx = 0, mz = 0;
		for (double[] p : pts) {
			mx += p[0];
			mz += p[2];
		}
		mx /= pts.size();
		mz /= pts.size();
		double xx = 0, xz = 0, zz = 0;
		for (double[] p : pts) {
			double a = p[0] - mx, b = p[2] - mz;
			xx += a * a;
			xz += a * b;
			zz += b * b;
		}
		if (xx + zz < 1e-6) return null;
		double angle = 0.5 * Math.atan2(2 * xz, xx - zz);
		double dx = Math.cos(angle), dz = Math.sin(angle);
		if ((mx - sx) * dx + (mz - sz) * dz < 0) {
			dx = -dx;
			dz = -dz;
		}
		return new Ray(sx, sy, sz, dx, dz);
	}

	/** Where two lines cross ahead of both starts, as {x, z}, or null when they are near parallel or cross behind. */
	public static double @Nullable [] intersect(Ray a, Ray b) {
		double cross = a.dx * b.dz - a.dz * b.dx;
		if (Math.abs(cross) < 0.05) return null;
		double ox = b.x - a.x, oz = b.z - a.z;
		double t = (ox * b.dz - oz * b.dx) / cross;
		double u = (ox * a.dz - oz * a.dx) / cross;
		if (t < 0 || u < 0) return null;
		return new double[] {a.x + a.dx * t, a.z + a.dz * t};
	}

	public static List<Ray> rays() {
		return List.copyOf(rays);
	}

	/** The label grows with distance so it stays readable far away. */
	private static TextGizmo.Style guessStyle(int dist) {
		TextGizmo.Style style = TextGizmo.Style.forColorAndCentered(GUESS);
		return style.withScale(style.scale() * (float) Math.max(1.0, dist / 8.0));
	}

	public static void tick(Minecraft mc) {
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			clear();
		}
		if (!enabled() || mc.level == null || mc.player == null) return;
		if (usedAt != null && Util.getMillis() - usedTime > LISTEN_MS) finishRay();
		for (Ray r : rays) {
			Vec3 start = new Vec3(r.x, r.y + 1.2, r.z);
			Gizmos.line(start, start.add(r.dx * RAY_LENGTH, 0, r.dz * RAY_LENGTH), ARROW, 2.5F).setAlwaysOnTop();
		}
		if (rays.size() == 2) {
			double[] at = intersect(rays.get(0), rays.get(1));
			if (at != null) {
				int bx = (int) Math.floor(at[0]), bz = (int) Math.floor(at[1]);
				int y = mc.level.hasChunk(bx >> 4, bz >> 4) ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) : (int) mc.player.getY();
				AABB box = new AABB(bx, y, bz, bx + 1, y + 1, bz + 1);
				Gizmos.cuboid(box, GizmoStyle.strokeAndFill(GUESS, 2, 0x4055FFFF)).setAlwaysOnTop();
				Gizmos.line(new Vec3(bx + 0.5, y + 1, bz + 0.5), new Vec3(bx + 0.5, y + 40, bz + 0.5), GUESS, 3F).setAlwaysOnTop();
				int dist = (int) Math.round(mc.player.position().distanceTo(new Vec3(bx + 0.5, y, bz + 0.5)));
				Gizmos.billboardText("Burrow guess (" + dist + "m)", new Vec3(bx + 0.5, y + 2.5, bz + 0.5),
					guessStyle(dist)).setAlwaysOnTop();
			}
		}
	}
}
