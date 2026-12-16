package dev.skyvisuals.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * Draws the cosmetics on a player model: cloth cape, wings, halo, accessories and the lore line. The same code serves
 * the world (through the game's submit collector) and the wardrobe and settings previews (straight into buffers), so
 * what you see in the wardrobe is what you wear. All of it is visual only and only for your own player.
 */
public final class CosmeticRender {
	public static final int FULL_BRIGHT = 0xF000F0;
	private static final Identifier HALO = dev.skyvisuals.SkyVisualsClient.id("textures/cosmetics/halo.png");
	/** Cape half width and thickness in blocks (10 and 1 pixels). */
	private static final float CAPE_HALF = 5 / 16F;
	private static final float CAPE_THICK = 1 / 16F;
	/** Designed wings grow from between the shoulder blades (board space). */
	private static final float[] WING_PIVOT = {0, 22, 2};
	/** Designed wings are drawn at this share of their board size (times the wing size setting), so they fit a player. */
	static final float DESIGN_WING_SCALE = 0.75F;

	private CosmeticRender() {}

	/** Where geometry goes: a submit collector (the world, or a GUI picture). */
	public interface Sink {
		void geometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer);

		void part(ModelPart part, PoseStack pose, RenderType type, int light);

		/** A model posed from {@code state} when it is drawn. */
		<S> void model(net.minecraft.client.model.Model<? super S> model, S state, PoseStack pose, RenderType type, int light);

		/** Text centred at the pose origin, drawn in the pose's plane. */
		void text(PoseStack pose, Component text, int color, int light);

		static Sink of(SubmitNodeCollector collector) {
			return new Sink() {
				@Override
				public void geometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
					collector.submitCustomGeometry(pose, type, renderer);
				}

				@Override
				public void part(ModelPart part, PoseStack pose, RenderType type, int light) {
					collector.submitModelPart(part, pose, type, light, OverlayTexture.NO_OVERLAY, null);
				}

				@Override
				public <S> void model(net.minecraft.client.model.Model<? super S> model, S state, PoseStack pose, RenderType type, int light) {
					collector.submitModel(model, state, pose, type, light, OverlayTexture.NO_OVERLAY, 0, null);
				}

				@Override
				public void text(PoseStack pose, Component text, int color, int light) {
					Font font = Minecraft.getInstance().font;
					float x = -font.width(text) / 2F;
					collector.submitText(pose, x, 0, text.getVisualOrderText(), false, Font.DisplayMode.NORMAL, light, color, 0x40000000, 0);
				}
			};
		}

	}

	// ---- cape -------------------------------------------------------------------------------------------------

	/**
	 * A cloth cape along the points {@code p} (body space, from the shoulders down), drawn as a 1-pixel-thick strip with
	 * the cape texture's outside, inside and edges, like the vanilla cape box but bending. The points hang in the world,
	 * so they are drawn from the top of the back without the body's lean; {@code armor} moves the cape out over a
	 * chestplate like the vanilla one.
	 */
	public static void cape(Sink sink, PoseStack poseStack, ModelPart body, Identifier tex, int[] size, float[][] p, boolean armor, int light) {
		// Cape layout in pixels of a 64-wide texture: outside (1..11, 1..17), inside (12..22, 1..17), edges at 0 and 11.
		float k = size[0] / 64F;
		float uScale = k / size[0];
		float vScale = k / size[1];
		int n = p.length - 1;
		poseStack.pushPose();
		body.translateAndRotate(poseStack);
		poseStack.translate(0.0F, 0.0F, 0.125F);
		if (armor) poseStack.translate(0.0F, -0.053125F, 0.06875F);
		poseStack.mulPose(Axis.XP.rotation(-body.xRot));
		sink.geometry(poseStack, RenderTypes.entityCutout(tex), (pose, buffer) -> {
			for (int i = 0; i < n; i++) {
				float[] a = p[i];
				float[] b = p[i + 1];
				// outward normal in the y/z plane (away from the back)
				float ty = b[1] - a[1], tz = b[2] - a[2];
				float len = Math.max(1e-4F, Mth.sqrt(ty * ty + tz * tz));
				float ny = -tz / len, nz = ty / len;
				float va = (1 + 16F * i / n) * vScale;
				float vb = (1 + 16F * (i + 1) / n) * vScale;
				float h = CAPE_THICK / 2;
				// outside: seen from behind, the texture's left (u 1) is on the player's left (+x)
				quad(buffer, pose, light,
					a[0] + CAPE_HALF, a[1] + ny * h, a[2] + nz * h, 1 * uScale, va,
					a[0] - CAPE_HALF, a[1] + ny * h, a[2] + nz * h, 11 * uScale, va,
					b[0] - CAPE_HALF, b[1] + ny * h, b[2] + nz * h, 11 * uScale, vb,
					b[0] + CAPE_HALF, b[1] + ny * h, b[2] + nz * h, 1 * uScale, vb, 0, ny, nz);
				// inside
				quad(buffer, pose, light,
					a[0] - CAPE_HALF, a[1] - ny * h, a[2] - nz * h, 12 * uScale, va,
					a[0] + CAPE_HALF, a[1] - ny * h, a[2] - nz * h, 22 * uScale, va,
					b[0] + CAPE_HALF, b[1] - ny * h, b[2] - nz * h, 22 * uScale, vb,
					b[0] - CAPE_HALF, b[1] - ny * h, b[2] - nz * h, 12 * uScale, vb, 0, -ny, -nz);
				// edges
				for (int side = -1; side <= 1; side += 2) {
					float x = side * CAPE_HALF;
					float u0 = (side > 0 ? 0 : 11) * uScale;
					float u1 = u0 + uScale;
					quad(buffer, pose, light,
						a[0] + x, a[1] + ny * h, a[2] + nz * h, u0, va,
						a[0] + x, a[1] - ny * h, a[2] - nz * h, u1, va,
						b[0] + x, b[1] - ny * h, b[2] - nz * h, u1, vb,
						b[0] + x, b[1] + ny * h, b[2] + nz * h, u0, vb, side, 0, 0);
				}
			}
			// top edge
			float[] t = p[0];
			quad(buffer, pose, light,
				t[0] + CAPE_HALF, t[1], t[2] + CAPE_THICK / 2, 1 * uScale, 0,
				t[0] - CAPE_HALF, t[1], t[2] + CAPE_THICK / 2, 11 * uScale, 0,
				t[0] - CAPE_HALF, t[1], t[2] - CAPE_THICK / 2, 11 * uScale, vScale,
				t[0] + CAPE_HALF, t[1], t[2] - CAPE_THICK / 2, 1 * uScale, vScale, 0, -1, 0);
		});
		poseStack.popPose();
	}

	/** A resting cape for previews: hangs down and a little back, with a gentle sway. */
	public static float[][] restingCape(float time) {
		int n = CapePhysics.SEGMENTS;
		float[][] p = new float[n + 1][3];
		for (int i = 0; i <= n; i++) {
			float k = i / (float) n;
			p[i][1] = (float) (k * CapePhysics.LENGTH * 0.98);
			p[i][2] = k * k * 0.12F + Mth.sin(time * 2.2F - k * 3) * 0.025F * k;
		}
		return p;
	}

	/** One quad drawn from both sides (so winding never hides it). */
	static void quad(VertexConsumer b, PoseStack.Pose pose, int light,
			float x0, float y0, float z0, float u0, float v0, float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2, float x3, float y3, float z3, float u3, float v3,
			float nx, float ny, float nz) {
		vertex(b, pose, x0, y0, z0, u0, v0, light, nx, ny, nz, -1);
		vertex(b, pose, x1, y1, z1, u1, v1, light, nx, ny, nz, -1);
		vertex(b, pose, x2, y2, z2, u2, v2, light, nx, ny, nz, -1);
		vertex(b, pose, x3, y3, z3, u3, v3, light, nx, ny, nz, -1);
		vertex(b, pose, x3, y3, z3, u3, v3, light, -nx, -ny, -nz, -1);
		vertex(b, pose, x2, y2, z2, u2, v2, light, -nx, -ny, -nz, -1);
		vertex(b, pose, x1, y1, z1, u1, v1, light, -nx, -ny, -nz, -1);
		vertex(b, pose, x0, y0, z0, u0, v0, light, -nx, -ny, -nz, -1);
	}

	private static void vertex(VertexConsumer b, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light,
			float nx, float ny, float nz, int color) {
		b.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
	}

	// ---- wings ------------------------------------------------------------------------------------------------

	/**
	 * How far the wings fold for what you are doing (0 spread .. 1 folded flat along the back): standing they rest half
	 * open, walking and running tuck them further back, flying and falling spread them. Pure (unit-tested).
	 */
	public static float wingFold(boolean flying, boolean falling, boolean sprinting, boolean moving) {
		if (flying || falling) return 0.0F;
		if (sprinting) return 0.8F;
		if (moving) return 0.6F;
		return 0.4F;
	}

	/** Slow rise and fall of the resting fold, like breathing. */
	static final float BREATHE = 0.06F;

	/**
	 * Designed wings ({@link DesignModels}): boned models moving as designed, blended from their idle to their flying
	 * motion by {@code fly} (0..1) and folded by {@code fold}.
	 */
	public static void wings(Sink sink, PoseStack poseStack, ModelPart body, String id, float size, float speed, boolean glow,
			float fly, float fold, float ageInTicks, int light) {
		DesignModels.Model design = DesignModels.get(id);
		if (design == null || design.slot() != DesignModels.Slot.WINGS) return;
		poseStack.pushPose();
		body.translateAndRotate(poseStack);
		float breathe = BREATHE * Mth.sin(ageInTicks * 0.07F * speed) * (1 - fly);
		float[][] bones = DesignModels.pose(design, ageInTicks / 20.0 * speed, fly, Mth.clamp(fold + breathe, 0, 1));
		DesignModels.draw(sink, poseStack, design, bones, size * DESIGN_WING_SCALE, WING_PIVOT, glow ? FULL_BRIGHT : light);
		poseStack.popPose();
	}

	// ---- halo -------------------------------------------------------------------------------------------------

	/** A glowing ring floating above the head, slowly turning. */
	public static void halo(Sink sink, PoseStack poseStack, ModelPart head, float ageInTicks) {
		float bob = Mth.sin(ageInTicks * 0.08F) * 0.03F;
		poseStack.pushPose();
		head.translateAndRotate(poseStack);
		poseStack.translate(0.0F, -0.72F + bob, 0.0F);
		poseStack.mulPose(Axis.YP.rotationDegrees(ageInTicks * 2.0F));
		float r = 0.32F;
		sink.geometry(poseStack, RenderTypes.entityTranslucentEmissive(HALO), (pose, buffer) ->
			quad(buffer, pose, FULL_BRIGHT, -r, 0, -r, 0, 0, -r, 0, r, 0, 1, r, 0, r, 1, 1, r, 0, -r, 1, 0, 0, -1, 0));
		poseStack.popPose();
	}

	// ---- accessories ------------------------------------------------------------------------------------------

	/**
	 * An accessory on its model part: a designed one moves as designed, with its in-air motion added by {@code air}
	 * (0..1) on the clock {@code spin} (see {@link DesignModels#airPose}); built-in shoulder buddies bob gently. A
	 * designed shoulder buddy sits on top of the shoulder ({@code armor}: on top of a chestplate) and far enough out to
	 * clear the head and a helmet. The vanilla fox ({@link NeckFox}) lies around your neck.
	 */
	public static void accessory(Sink sink, PoseStack poseStack, PlayerModel model, String id, float ageInTicks, double spin, float air,
			boolean armor, int light) {
		Accessories.Accessory a = Accessories.get(id);
		if (a == null) return;
		poseStack.pushPose();
		(a.slot() == Accessories.Slot.HEAD ? model.head : model.body).translateAndRotate(poseStack);
		if (NeckFox.ID.equals(a.id())) {
			NeckFox.draw(sink, poseStack, ageInTicks, air, armor, light);
		} else if (a.design() != null) {
			if (a.slot() == Accessories.Slot.SHOULDER) {
				float[] seat = shoulderSeat(a.design().reach(), armor);
				poseStack.translate(seat[0] / 16, seat[1] / 16, 0);
			}
			DesignModels.draw(sink, poseStack, a.design(), DesignModels.airPose(a.design(), ageInTicks / 20.0, spin, air), 1, null, light);
		} else {
			if (a.slot() == Accessories.Slot.SHOULDER) poseStack.translate(0, Mth.sin(ageInTicks * 0.12F) * 0.02F, 0);
			sink.part(Accessories.model(a), poseStack, RenderTypes.entityCutout(Accessories.palette(a)), light);
		}
		poseStack.popPose();
	}

	/**
	 * How far an accessory's in-air motion is on (0..1) {@code seconds} later: it picks up within a few ticks of leaving
	 * the ground and winds down over about a second after landing. Pure (unit-tested).
	 */
	public static float airShare(float share, boolean airborne, float seconds) {
		float target = airborne ? 1 : 0;
		return target + (share - target) * (float) Math.exp(-seconds / (airborne ? 0.12F : 0.5F));
	}

	/** Head side with the hat layer and with a helmet, shoulder top over the sleeve and over a chestplate (pixels). */
	static final float HEAD_SIDE = 4.5F, HELMET_SIDE = 5, SLEEVE = 0.25F, CHESTPLATE = 1;

	/**
	 * How far a designed buddy reaching {@code reach} pixels to each side moves from the middle of the left shoulder:
	 * {outwards, down} in body pixels, so it stands on the sleeve or chestplate and clears the head or helmet by a
	 * quarter pixel. Pure (unit-tested).
	 */
	public static float[] shoulderSeat(float reach, boolean armor) {
		float out = Math.max(0, (armor ? HELMET_SIDE : HEAD_SIDE) + 0.25F + reach - 6);
		return new float[] {out, -(armor ? CHESTPLATE : SLEEVE)};
	}

	// ---- lore -------------------------------------------------------------------------------------------------

	/** The lore line above the head, turned to face the camera like a name tag (world only; previews draw it flat). */
	public static void lore(Sink sink, PoseStack poseStack, ModelPart head, String text, int color, Quaternionf camera, boolean hat, int light) {
		if (text == null || text.isBlank()) return;
		poseStack.pushPose();
		poseStack.translate(head.x / 16F, head.y / 16F - (hat ? 1.25F : 0.8F), head.z / 16F);
		// undo the player's own turn (the pose holds a pure rotation and uniform scale here), then face the camera
		Quaternionf own = poseStack.last().pose().getNormalizedRotation(new Quaternionf());
		poseStack.mulPose(own.conjugate());
		poseStack.mulPose(camera);
		poseStack.scale(0.025F, -0.025F, 0.025F);
		sink.text(poseStack, Component.literal(text), color, light);
		poseStack.popPose();
	}
}
