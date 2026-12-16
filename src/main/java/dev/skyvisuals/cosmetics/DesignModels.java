package dev.skyvisuals.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The designed cosmetics (hats, back items, shoulder buddies and wings) from {@code assets/skyvisuals/cosmetics/models.json},
 * each painted into its own atlas {@code textures/cosmetics/models/<id>.png}. A model is boxes (centre, size, a turn about
 * the centre) hung on optional bones whose animation channels move them; it is drawn exactly as the design board draws
 * it, in the board's space (pixels, Y up), placed on the player by its slot. The pose math is pure Java (unit-tested
 * against poses sampled from the board).
 */
public final class DesignModels {
	/** Where a model is worn, and how its board space sits on that model part. */
	public enum Slot { HEAD, BACK, SHOULDER, WINGS }

	/** Face order of {@link Box#faces} and {@link #CORNERS}. */
	static final String[] FACES = {"north", "east", "south", "west", "up", "down"};
	/** Unit-box corners of each face, top-left first, clockwise, as Blockbench lays face textures out. */
	static final float[][][] CORNERS = {
		{{1, 1, -1}, {-1, 1, -1}, {-1, -1, -1}, {1, -1, -1}},
		{{1, 1, 1}, {1, 1, -1}, {1, -1, -1}, {1, -1, 1}},
		{{-1, 1, 1}, {1, 1, 1}, {1, -1, 1}, {-1, -1, 1}},
		{{-1, 1, -1}, {-1, 1, 1}, {-1, -1, 1}, {-1, -1, -1}},
		{{-1, 1, -1}, {1, 1, -1}, {1, 1, 1}, {-1, 1, 1}},
		{{-1, -1, 1}, {1, -1, 1}, {1, -1, -1}, {-1, -1, -1}}};
	static final float[][] NORMALS = {{0, 0, -1}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

	public enum Shape { SIN, PULSE, SAW, CONST }

	/** An animation channel: a rotation (degrees) or offset (pixels) on one axis. */
	public record Channel(boolean rotation, int axis, float amplitude, float period, float phase, Shape shape) {}

	/**
	 * A bone: parent (-1 for none), pivot, rest turn (degrees), its motions, and how it turns when folded (see
	 * {@link #fold}).
	 */
	public record Bone(int parent, float[] pivot, float[] rot, Channel[] idle, Channel[] fly, float[] fold) {}

	/**
	 * Resting wings fold. Each shoulder (a root bone) turns about its pivot in body space: it drops {droop}, sweeps back
	 * {sweep} and tilts its tip down {pitch} degrees. A shoulder already swept back by its design sweeps only up to
	 * {@link #MAX_SWEEP} in all (butterflies), so it never crosses behind the back. Each joint along the wing (a child
	 * pivot more than {@link #JOINT} pixels from its parent's) bends back {sweep} more and lifts its tip {droop}
	 * (negative). Mirrored by the side the bone is on.
	 */
	static final float[] SHOULDER_FOLD = {50, 5, 15};
	static final float MAX_SWEEP = 65;
	static final float[] JOINT_FOLD = {10, -5};
	static final float JOINT = 3;

	/** A box: centre, half size, its fixed turn (row-major matrix), bone (-1 for none), unlit, and atlas rect per face. */
	public record Box(float[] pos, float[] half, float[] turn, int bone, boolean glow, float[][] faces) {}

	/** A model; {@code reach} is how far its boxes stick out sideways from its origin at rest (pixels). */
	public record Model(String id, String name, Slot slot, int[] palette, Identifier texture, List<Bone> bones, List<Box> boxes, float reach) {}

	public static final Map<String, Model> ALL = new LinkedHashMap<>();

	static {
		String file = "/assets/skyvisuals/cosmetics/models.json";
		try (var in = DesignModels.class.getResourceAsStream(file)) {
			if (in == null) throw new java.io.FileNotFoundException(file);
			for (var e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
				Model m = parse(e.getAsJsonObject());
				ALL.put(m.id(), m);
			}
		} catch (Exception e) {
			SkyVisualsClient.LOGGER.warn("Sky Visuals: designed cosmetics could not be loaded", e);
		}
	}

	private DesignModels() {}

	public static Model get(String id) {
		return id == null ? null : ALL.get(id);
	}

	/** Ids of the models for a slot, in design order. */
	public static List<String> ids(Slot slot) {
		List<String> out = new ArrayList<>();
		for (Model m : ALL.values()) if (m.slot() == slot) out.add(m.id());
		return out;
	}

	static Model parse(JsonObject o) {
		String id = o.get("id").getAsString();
		JsonArray pal = o.getAsJsonArray("palette");
		int[] palette = new int[pal.size()];
		for (int i = 0; i < palette.length; i++) palette[i] = Integer.parseUnsignedInt(pal.get(i).getAsString(), 16);
		Slot slot = Slot.valueOf(o.get("slot").getAsString());
		List<Bone> bones = new ArrayList<>();
		for (var be : o.getAsJsonArray("bones")) {
			JsonObject b = be.getAsJsonObject();
			JsonObject anim = b.getAsJsonObject("anim");
			int parent = b.get("parent").getAsInt();
			float[] pivot = floats(b.getAsJsonArray("pivot"));
			float[] rot = floats(b.getAsJsonArray("rot"));
			Channel[] idle = channels(anim, "idle");
			float[] fold = new float[3];
			if (slot == Slot.WINGS) {
				float sweep = rot[1];
				for (Channel c : idle) if (c.rotation() && c.axis() == 1 && c.shape() == Shape.CONST) sweep += c.amplitude();
				fold = fold(pivot, parent < 0 ? null : bones.get(parent).pivot(), sweep);
			}
			bones.add(new Bone(parent, pivot, rot, idle, channels(anim, "fly"), fold));
		}
		List<Box> boxes = new ArrayList<>();
		for (var xe : o.getAsJsonArray("boxes")) {
			JsonObject b = xe.getAsJsonObject();
			float[] size = floats(b.getAsJsonArray("size"));
			JsonObject f = b.getAsJsonObject("faces");
			float[][] faces = new float[6][];
			for (int i = 0; i < 6; i++) if (f.has(FACES[i])) faces[i] = floats(f.getAsJsonArray(FACES[i]));
			boxes.add(new Box(floats(b.getAsJsonArray("pos")), new float[] {size[0] / 2, size[1] / 2, size[2] / 2},
				matrix(floats(b.getAsJsonArray("rot"))), b.get("bone").getAsInt(), b.get("glow").getAsBoolean(), faces));
		}
		float reach = 0;
		float[] corner = new float[3];
		for (Box b : boxes) for (float[][] face : CORNERS) for (float[] c : face) {
			place(b, null, c, corner);
			reach = Math.max(reach, Math.abs(corner[0]));
		}
		return new Model(id, o.get("name").getAsString(), slot, palette,
			SkyVisualsClient.id("textures/cosmetics/models/" + id.toLowerCase(Locale.ROOT) + ".png"), List.copyOf(bones), List.copyOf(boxes), reach);
	}

	/**
	 * The folded turn of a wing bone at {@code pivot} whose parent pivots at {@code parent} (null for a shoulder) and
	 * that rests swept by {@code sweep} degrees: for a shoulder the {x, y, z} degrees of a body-space turn applied
	 * Z, then Y, then X; for a joint degrees added to its own turn.
	 */
	static float[] fold(float[] pivot, float[] parent, float sweep) {
		float side = Math.signum(pivot[0]);
		if (parent == null) {
			float back = Math.max(0, Math.min(SHOULDER_FOLD[0], MAX_SWEEP - Math.abs(sweep)));
			return new float[] {SHOULDER_FOLD[2], -side * back, -side * SHOULDER_FOLD[1]};
		}
		if (Math.hypot(pivot[0] - parent[0], pivot[1] - parent[1]) <= JOINT) return new float[3];
		return new float[] {0, -side * JOINT_FOLD[0], -side * JOINT_FOLD[1]};
	}

	private static Channel[] channels(JsonObject anim, String mode) {
		if (anim == null || !anim.has(mode)) return new Channel[0];
		JsonArray list = anim.getAsJsonArray(mode);
		Channel[] out = new Channel[list.size()];
		for (int i = 0; i < out.length; i++) {
			JsonArray c = list.get(i).getAsJsonArray();
			String ch = c.get(0).getAsString();
			out[i] = new Channel(ch.charAt(0) == 'r', "xyz".indexOf(ch.charAt(1)), c.get(1).getAsFloat(), c.get(2).getAsFloat(),
				c.get(3).getAsFloat(), Shape.valueOf(c.get(4).getAsString().toUpperCase(Locale.ROOT)));
		}
		return out;
	}

	static float[] floats(JsonArray a) {
		float[] out = new float[a.size()];
		for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
		return out;
	}

	// ---- pose -------------------------------------------------------------------------------------------------

	/** One channel's value at t seconds (the board's chanVal). */
	static double value(Channel c, double t) {
		return switch (c.shape()) {
			case CONST -> c.amplitude();
			case SAW -> c.amplitude() * (((t / c.period() + c.phase()) % 1 + 1) % 1);
			case PULSE -> {
				double q = ((t / c.period() + c.phase() / (2 * Math.PI)) % 1 + 1) % 1;
				yield c.amplitude() * Math.exp(-Math.pow((q - 0.5) * c.period() / 0.09, 2));
			}
			case SIN -> c.amplitude() * Math.sin(2 * Math.PI * t / c.period() + c.phase());
		};
	}

	/** Adds a bone's motion to its turn (degrees) and offset (pixels). */
	private interface Motion {
		void add(Bone b, double[] rot, double[] pos);
	}

	private static void add(Channel[] list, double t, double weight, double[] rot, double[] pos) {
		for (Channel c : list) (c.rotation() ? rot : pos)[c.axis()] += weight * value(c, t);
	}

	/**
	 * World transforms of all bones at t seconds: per bone a row-major rotation (9) then a translation (3), children
	 * after their parents (the board's bonePose).
	 */
	public static float[][] pose(Model m, double t, float fly) {
		return pose(m, t, fly, 0);
	}

	/** {@link #pose(Model, double, float)} with wings folded by {@code fold} (0 spread as designed, 1 folded). */
	public static float[][] pose(Model m, double t, float fly, float fold) {
		return pose(m, fold, (b, rot, pos) -> {
			if (fly < 1) add(b.idle(), t, 1 - fly, rot, pos);
			if (fly > 0) add(b.fly(), t, fly, rot, pos);
		});
	}

	/**
	 * An accessory's pose: its idle motion at t seconds with its flying motion added on top while you are in the air.
	 * Turns (saw channels) run on the clock {@code spin}, which only advances in the air, so a spinning part keeps its
	 * place and winds down; every other flying channel is weighted by {@code air} (0..1).
	 */
	public static float[][] airPose(Model m, double t, double spin, float air) {
		return pose(m, 0, (b, rot, pos) -> {
			add(b.idle(), t, 1, rot, pos);
			for (Channel c : b.fly()) {
				if (c.shape() == Shape.SAW) (c.rotation() ? rot : pos)[c.axis()] += value(c, spin);
				else (c.rotation() ? rot : pos)[c.axis()] += air * value(c, t);
			}
		});
	}

	private static float[][] pose(Model m, float fold, Motion motion) {
		List<Bone> bones = m.bones();
		float[][] out = new float[bones.size()][];
		double[] rot = new double[3], pos = new double[3];
		for (int i = 0; i < out.length; i++) {
			Bone b = bones.get(i);
			for (int k = 0; k < 3; k++) {
				rot[k] = b.rot()[k] + (b.parent() >= 0 ? fold * b.fold()[k] : 0);
				pos[k] = 0;
			}
			motion.add(b, rot, pos);
			float[] r = matrix(new float[] {(float) rot[0], (float) rot[1], (float) rot[2]});
			if (b.parent() < 0 && fold > 0) r = times(folded(b.fold(), fold), r);
			float[] pv = b.pivot();
			float[] tr = new float[3];
			for (int k = 0; k < 3; k++) tr[k] = (float) (pv[k] + pos[k] - (r[k * 3] * pv[0] + r[k * 3 + 1] * pv[1] + r[k * 3 + 2] * pv[2]));
			float[] o = new float[12];
			if (b.parent() >= 0) {
				float[] p = out[b.parent()];
				for (int a = 0; a < 3; a++) {
					for (int c = 0; c < 3; c++) o[a * 3 + c] = p[a * 3] * r[c] + p[a * 3 + 1] * r[3 + c] + p[a * 3 + 2] * r[6 + c];
					o[9 + a] = p[a * 3] * tr[0] + p[a * 3 + 1] * tr[1] + p[a * 3 + 2] * tr[2] + p[9 + a];
				}
			} else {
				System.arraycopy(r, 0, o, 0, 9);
				System.arraycopy(tr, 0, o, 9, 3);
			}
			out[i] = o;
		}
		return out;
	}

	/** A shoulder's fold turn at share {@code k}: Z, then Y, then X (body space). */
	private static float[] folded(float[] f, float k) {
		return times(matrix(new float[] {f[0] * k, 0, 0}), times(matrix(new float[] {0, f[1] * k, 0}), matrix(new float[] {0, 0, f[2] * k})));
	}

	/** Row-major 3x3 product a·b. */
	static float[] times(float[] a, float[] b) {
		float[] o = new float[9];
		for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) o[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
		return o;
	}

	/** Rotation matrix (row-major) of Euler degrees applied Z·Y·X, as on the design board. */
	static float[] matrix(float[] e) {
		double x = Math.toRadians(e[0]), y = Math.toRadians(e[1]), z = Math.toRadians(e[2]);
		double cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
		return new float[] {
			(float) (cz * cy), (float) (-sz * cx + cz * sy * sx), (float) (sz * sx + cz * sy * cx),
			(float) (sz * cy), (float) (cz * cx + sz * sy * sx), (float) (-cz * sx + sz * sy * cx),
			(float) -sy, (float) (cy * sx), (float) (cy * cx)};
	}

	// ---- drawing ----------------------------------------------------------------------------------------------

	/**
	 * Moves the pose from the model part the slot hangs on (head for hats, body otherwise) into board space: pixels,
	 * Y up. Each is a half turn plus an offset: hats sit on top of the head facing -Z, back items on the back, buddies
	 * on the left shoulder and wings on the shoulder blades (the board places them on a whole player).
	 */
	static void toBoardSpace(PoseStack poseStack, Slot slot) {
		poseStack.scale(1 / 16F, 1 / 16F, 1 / 16F);
		switch (slot) {
			case HEAD -> {
				poseStack.translate(0, -8, 0);
				poseStack.mulPose(Axis.XP.rotationDegrees(180));
			}
			case BACK -> {
				poseStack.translate(0, 6, 2);
				poseStack.mulPose(Axis.ZP.rotationDegrees(180));
			}
			case SHOULDER -> {
				poseStack.translate(6, 0, 0);
				poseStack.mulPose(Axis.XP.rotationDegrees(180));
			}
			case WINGS -> {
				poseStack.translate(0, 24, 0);
				poseStack.mulPose(Axis.ZP.rotationDegrees(180));
			}
		}
	}

	/**
	 * Draws a model on a part already placed on the pose stack, its bones posed as {@code bones} (see {@link #pose}),
	 * scaled by {@code scale} about {@code scalePivot} in board space.
	 */
	public static void draw(CosmeticRender.Sink sink, PoseStack poseStack, Model m, float[][] bones, float scale, float[] scalePivot, int light) {
		poseStack.pushPose();
		toBoardSpace(poseStack, m.slot());
		if (scale != 1) {
			poseStack.translate(scalePivot[0], scalePivot[1], scalePivot[2]);
			poseStack.scale(scale, scale, scale);
			poseStack.translate(-scalePivot[0], -scalePivot[1], -scalePivot[2]);
		}
		sink.geometry(poseStack, RenderTypes.entityTranslucent(m.texture()), (pose, buffer) -> {
			float[][] c = new float[4][3];
			float[] n = new float[3];
			for (Box b : m.boxes()) {
				float[] bone = b.bone() >= 0 && b.bone() < bones.length ? bones[b.bone()] : null;
				int boxLight = b.glow() ? CosmeticRender.FULL_BRIGHT : light;
				for (int f = 0; f < 6; f++) {
					float[] uv = b.faces()[f];
					if (uv == null) continue;
					for (int k = 0; k < 4; k++) place(b, bone, CORNERS[f][k], c[k]);
					turn(b, bone, NORMALS[f], n);
					CosmeticRender.quad(buffer, pose, boxLight,
						c[0][0], c[0][1], c[0][2], uv[0], uv[1],
						c[1][0], c[1][1], c[1][2], uv[2], uv[1],
						c[2][0], c[2][1], c[2][2], uv[2], uv[3],
						c[3][0], c[3][1], c[3][2], uv[0], uv[3], n[0], n[1], n[2]);
				}
			}
		});
		poseStack.popPose();
	}

	/** A unit-box corner of a box in board space: turned and moved to its centre, then carried by its bone. */
	static void place(Box b, float[] bone, float[] corner, float[] out) {
		float hx = corner[0] * b.half()[0], hy = corner[1] * b.half()[1], hz = corner[2] * b.half()[2];
		float[] r = b.turn();
		float x = b.pos()[0] + r[0] * hx + r[1] * hy + r[2] * hz;
		float y = b.pos()[1] + r[3] * hx + r[4] * hy + r[5] * hz;
		float z = b.pos()[2] + r[6] * hx + r[7] * hy + r[8] * hz;
		if (bone == null) {
			out[0] = x;
			out[1] = y;
			out[2] = z;
		} else {
			out[0] = bone[0] * x + bone[1] * y + bone[2] * z + bone[9];
			out[1] = bone[3] * x + bone[4] * y + bone[5] * z + bone[10];
			out[2] = bone[6] * x + bone[7] * y + bone[8] * z + bone[11];
		}
	}

	private static void turn(Box b, float[] bone, float[] v, float[] out) {
		float[] r = b.turn();
		float x = r[0] * v[0] + r[1] * v[1] + r[2] * v[2];
		float y = r[3] * v[0] + r[4] * v[1] + r[5] * v[2];
		float z = r[6] * v[0] + r[7] * v[1] + r[8] * v[2];
		if (bone == null) {
			out[0] = x;
			out[1] = y;
			out[2] = z;
		} else {
			out[0] = bone[0] * x + bone[1] * y + bone[2] * z;
			out[1] = bone[3] * x + bone[4] * y + bone[5] * z;
			out[2] = bone[6] * x + bone[7] * y + bone[8] * z;
		}
	}
}
