package dev.skyvisuals.cosmetics;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Cloth cape: a strip of {@link #SEGMENTS} links simulated in world space with Verlet integration, gravity and air drag,
 * pinned at your shoulders. Walking makes it trail behind, jumping and falling make it lift, turning makes it swing.
 * <p>
 * It hangs over a body profile: behind the back (leaning with it when you crouch) down to the hips, then behind the
 * legs as far as they swing. Touching the body stops the cloth there instead of bouncing it off, and it never lifts
 * above the shoulders, so it neither jitters against the back nor flips over the head. Stepped once per client tick; drawn
 * interpolated between the last two ticks. Pure Java apart from {@link Vec3}
 * (unit-tested).
 */
public final class CapePhysics {
	public static final int SEGMENTS = 12;
	/** Cape length in blocks (16 pixels). */
	public static final double LENGTH = 1.0;
	static final double LINK = LENGTH / SEGMENTS;
	/** Gravity in blocks per tick squared, and the share of velocity kept each tick (air drag). */
	static final double GRAVITY = 0.016;
	static final double KEEP = 0.92;
	/** Constraint passes per tick. */
	static final int ITERATIONS = 10;
	/** How far behind the anchor (on the back surface) every point must stay, in blocks, so it never cuts into the body. */
	static final double BACK = 0.03;
	/** Shoulders to hips, in blocks: below this the cape hangs behind the legs instead of the back. */
	public static final double TORSO = 0.75;
	/** At rest the cape leans out like the vanilla one (about 6 degrees): extra distance behind per block below the top. */
	public static final double REST_FLARE = 0.1;
	/** How far a crouching back leans out per block down (tan of its 0.5 radian tilt). */
	public static final double CROUCH_LEAN = 0.55;
	/** Furthest a point may swing sideways, per block below the top. */
	static final double SIDEWAYS = 0.45;

	private final double[] x = new double[SEGMENTS + 1];
	private final double[] y = new double[SEGMENTS + 1];
	private final double[] z = new double[SEGMENTS + 1];
	private final double[] px = new double[SEGMENTS + 1];
	private final double[] py = new double[SEGMENTS + 1];
	private final double[] pz = new double[SEGMENTS + 1];
	/** Positions at the previous tick, for drawing between ticks. */
	private final double[] ox = new double[SEGMENTS + 1];
	private final double[] oy = new double[SEGMENTS + 1];
	private final double[] oz = new double[SEGMENTS + 1];
	private boolean started;
	/** The body profile of the last tick (see {@link #behind}), reused when drawing. */
	private double lean = REST_FLARE, legs = REST_FLARE;

	/** One step standing upright and still: {@code stiffness} 0..1 is how much the cape resists folding. */
	public void tick(Vec3 anchor, float yawDegrees, double stiffness) {
		tick(anchor, yawDegrees, stiffness, REST_FLARE, REST_FLARE);
	}

	/**
	 * One step. {@code anchor} is the top of the cape in the world, {@code yawDegrees} the body rotation (Minecraft yaw:
	 * 0 faces +Z), {@code stiffness} 0..1 how much the cape resists folding, {@code lean} how far the back leans out per
	 * block down and {@code legs} how far the legs swing back per block below the hips.
	 */
	public void tick(Vec3 anchor, float yawDegrees, double stiffness, double lean, double legs) {
		this.lean = lean;
		this.legs = legs;
		double yaw = Math.toRadians(yawDegrees);
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		if (!started || anchor.distanceToSqr(x[0], y[0], z[0]) > 16) reset(anchor, fx, fz);
		System.arraycopy(x, 0, ox, 0, x.length);
		System.arraycopy(y, 0, oy, 0, y.length);
		System.arraycopy(z, 0, oz, 0, z.length);
		for (int i = 1; i <= SEGMENTS; i++) {
			double vx = (x[i] - px[i]) * KEEP, vy = (y[i] - py[i]) * KEEP, vz = (z[i] - pz[i]) * KEEP;
			px[i] = x[i];
			py[i] = y[i];
			pz[i] = z[i];
			x[i] += vx;
			y[i] += vy - GRAVITY;
			z[i] += vz;
		}
		x[0] = px[0] = anchor.x;
		y[0] = py[0] = anchor.y;
		z[0] = pz[0] = anchor.z;
		for (int pass = 0; pass < ITERATIONS; pass++) {
			links();
			bend(stiffness);
			collide(fx, fz);
		}
		followTheLeader();
		collide(fx, fz);
	}

	/** Links pulled back to their length, both ends sharing the move (the top end is pinned). */
	private void links() {
		for (int i = 0; i < SEGMENTS; i++) {
			double dx = x[i + 1] - x[i], dy = y[i + 1] - y[i], dz = z[i + 1] - z[i];
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d < 1e-9) continue;
			double diff = (d - LINK) / d;
			double share = i == 0 ? 1 : 0.5;
			x[i + 1] -= dx * diff * share;
			y[i + 1] -= dy * diff * share;
			z[i + 1] -= dz * diff * share;
			if (i > 0) {
				x[i] += dx * diff * share;
				y[i] += dy * diff * share;
				z[i] += dz * diff * share;
			}
		}
	}

	/** Bending: points two apart may not come much closer than the straight length. */
	private void bend(double stiffness) {
		double min = 2 * LINK * (0.55 + 0.4 * stiffness);
		for (int i = 0; i + 2 <= SEGMENTS; i++) {
			double dx = x[i + 2] - x[i], dy = y[i + 2] - y[i], dz = z[i + 2] - z[i];
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d >= min || d < 1e-6) continue;
			double push = (min - d) / d * 0.5;
			if (i == 0) {
				x[2] += dx * push * 2;
				y[2] += dy * push * 2;
				z[2] += dz * push * 2;
			} else {
				x[i] -= dx * push;
				y[i] -= dy * push;
				z[i] -= dz * push;
				x[i + 2] += dx * push;
				y[i + 2] += dy * push;
				z[i + 2] += dz * push;
			}
		}
	}

	/**
	 * Keeps every point on the body profile's far side, at most level with the shoulders and within its sideways reach.
	 * A point that is moved is moved with its previous position too, so the contact takes its speed instead of
	 * throwing it back (no bouncing).
	 */
	private void collide(double fx, double fz) {
		double lx = fz, lz = -fx;
		for (int i = 1; i <= SEGMENTS; i++) {
			double down = y[0] - y[i];
			if (down < 0) {
				y[i] = y[0];
				py[i] = Math.min(py[i], y[i]);
				down = 0;
			}
			double rx = x[i] - x[0], rz = z[i] - z[0];
			double back = -(rx * fx + rz * fz);
			double need = behind(down, lean, legs);
			if (back < need) {
				double push = need - back;
				x[i] -= fx * push;
				z[i] -= fz * push;
				px[i] -= fx * push;
				pz[i] -= fz * push;
			}
			double side = rx * lx + rz * lz;
			double reach = SIDEWAYS * (down + LINK);
			if (Math.abs(side) > reach) {
				double cut = side - Math.copySign(reach, side);
				x[i] -= lx * cut;
				z[i] -= lz * cut;
			}
		}
	}

	/**
	 * How far behind the anchor a point {@code down} blocks below it must stay: the back's lean down to the hips, then
	 * the legs' swing. Pure (unit-tested).
	 */
	public static double behind(double down, double lean, double legs) {
		return BACK + lean * Math.min(down, TORSO) + legs * Math.max(0, down - TORSO);
	}

	/**
	 * Top-down: each point is put exactly one link below the one above it, so the cloth never stretches. The leftover
	 * stretch it removes is small, and is taken out of the previous positions too so it adds no speed (that would make
	 * the cloth whip and crumple).
	 */
	private void followTheLeader() {
		for (int i = 0; i < SEGMENTS; i++) {
			double dx = x[i + 1] - x[i], dy = y[i + 1] - y[i], dz = z[i + 1] - z[i];
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d < 1e-9) continue;
			double diff = (d - LINK) / d;
			x[i + 1] -= dx * diff;
			y[i + 1] -= dy * diff;
			z[i + 1] -= dz * diff;
			px[i + 1] -= dx * diff;
			py[i + 1] -= dy * diff;
			pz[i + 1] -= dz * diff;
		}
	}

	/** Hang straight down just behind the back. */
	public void reset(Vec3 anchor, double fx, double fz) {
		for (int i = 0; i <= SEGMENTS; i++) {
			double back = behind(i * LINK, REST_FLARE, REST_FLARE);
			x[i] = px[i] = ox[i] = anchor.x - fx * back;
			y[i] = py[i] = oy[i] = anchor.y - i * LINK;
			z[i] = pz[i] = oz[i] = anchor.z - fz * back;
		}
		x[0] = px[0] = ox[0] = anchor.x;
		z[0] = pz[0] = oz[0] = anchor.z;
		started = true;
	}

	/**
	 * Point {@code i} relative to the top point, interpolated, in the player model's space for a body yaw: x = the
	 * player's left, y = down, z = backwards (blocks). {@code out} receives {x, y, z}. The body may have turned since
	 * the last tick, so the point is kept behind the body profile here too.
	 */
	public void local(int i, float partial, float yawDegrees, double[] out) {
		double yaw = Math.toRadians(yawDegrees);
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		double lx = Math.cos(yaw), lz = Math.sin(yaw);
		double dx = Mth.lerp(partial, ox[i] - ox[0], x[i] - x[0]);
		double dy = Mth.lerp(partial, oy[i] - oy[0], y[i] - y[0]);
		double dz = Mth.lerp(partial, oz[i] - oz[0], z[i] - z[0]);
		out[0] = dx * lx + dz * lz;
		out[1] = -dy;
		out[2] = -(dx * fx + dz * fz);
		if (i > 0) out[2] = Math.max(out[2], behind(Math.max(0, out[1]), lean, legs));
	}

	public boolean started() {
		return started;
	}
}
