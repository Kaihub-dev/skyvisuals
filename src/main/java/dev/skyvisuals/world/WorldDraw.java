package dev.skyvisuals.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Small world-space drawing helpers (boxes, lines, billboard text), submitted during Fabric's {@code COLLECT_SUBMITS} level
 * render step with the level's own pose stack and drawn with the world's features. Depth-tested like normal world geometry.
 */
public final class WorldDraw {
	private static PoseStack pose;
	private static SubmitNodeCollector buffers;
	private static CameraRenderState camera;

	private WorldDraw() {}

	static void begin(LevelRenderContext ctx) {
		pose = ctx.poseStack();
		buffers = ctx.submitNodeCollector();
		camera = ctx.levelState().cameraRenderState;
	}

	static void end() {
		pose = null;
		buffers = null;
		camera = null;
	}

	/** Where the camera is this frame, or null outside the level render. */
	static Vec3 cameraPos() {
		return camera == null ? null : camera.pos;
	}

	/** Outline (when stroke alpha is not 0) and translucent fill (when fill alpha is not 0). */
	public static void box(AABB box, int stroke, float width, int fill) {
		if (pose == null) return;
		Vec3 c = camera.pos;
		AABB b = box.move(-c.x, -c.y, -c.z);
		if ((fill >>> 24) != 0) {
			buffers.submitCustomGeometry(pose, RenderTypes.debugFilledBox(), (p, q) -> {
				float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
				float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
				quad(q, p, fill, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
				quad(q, p, fill, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
				quad(q, p, fill, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
				quad(q, p, fill, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
				quad(q, p, fill, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
				quad(q, p, fill, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
			});
		}
		if ((stroke >>> 24) != 0) {
			buffers.submitShapeOutline(pose, Shapes.create(b), RenderTypes.lines(), stroke, width, false);
		}
	}

	private static void quad(VertexConsumer q, PoseStack.Pose p, int color, float... v) {
		for (int i = 0; i < 12; i += 3) q.addVertex(p, v[i], v[i + 1], v[i + 2]).setColor(color);
	}

	public static void line(Vec3 from, Vec3 to, int color, float width) {
		if (pose == null) return;
		Vec3 c = camera.pos;
		float ax = (float) (from.x - c.x), ay = (float) (from.y - c.y), az = (float) (from.z - c.z);
		float bx = (float) (to.x - c.x), by = (float) (to.y - c.y), bz = (float) (to.z - c.z);
		buffers.submitCustomGeometry(pose, RenderTypes.lines(), (p, l) -> {
			l.addVertex(p, ax, ay, az).setColor(color).setNormal(p, bx - ax, by - ay, bz - az).setLineWidth(width);
			l.addVertex(p, bx, by, bz).setColor(color).setNormal(p, bx - ax, by - ay, bz - az).setLineWidth(width);
		});
	}

	/**
	 * A flat picture standing upright, {@code width} by {@code height} blocks, its bottom edge centred on {@code bottom}
	 * and its front facing {@code yawDegrees} (Minecraft yaw: 0 faces +Z). Full bright, unshaded and seen from both sides.
	 */
	public static void image(Identifier texture, Vec3 bottom, float width, float height, float yawDegrees) {
		if (pose == null) return;
		Vec3 c = camera.pos;
		pose.pushPose();
		pose.translate((float) (bottom.x - c.x), (float) (bottom.y - c.y), (float) (bottom.z - c.z));
		pose.mulPose(Axis.YP.rotationDegrees(-yawDegrees));
		float x = width / 2;
		// front faces +Z (seen from there +X is on the right); the back shows it flipped so it reads the right way round from behind too
		buffers.submitCustomGeometry(pose, RenderTypes.text(texture), (p, q) -> {
			picture(q, p, -x, 0, 0, 1, x, 0, 1, 1, x, height, 1, 0, -x, height, 0, 0);
			picture(q, p, -x, height, 1, 0, x, height, 0, 0, x, 0, 0, 1, -x, 0, 1, 1);
		});
		pose.popPose();
	}

	/**
	 * Writing on the front of a picture placed like {@link #image}: {@code (u, v)} is where the text's left end sits, as
	 * fractions across from the picture's left and down from its top (v is the text's middle). {@code size} is the text
	 * height and {@code maxWidth} the room it may take, both in blocks; longer text is cut.
	 */
	public static void imageText(Vec3 bottom, float width, float height, float yawDegrees, float u, float v, String text,
			int color, float size, float maxWidth) {
		if (pose == null) return;
		Font font = Minecraft.getInstance().font;
		Vec3 c = camera.pos;
		pose.pushPose();
		pose.translate((float) (bottom.x - c.x), (float) (bottom.y - c.y), (float) (bottom.z - c.z));
		pose.mulPose(Axis.YP.rotationDegrees(-yawDegrees));
		pose.translate(-width / 2 + u * width, height * (1 - v), 0.02F);
		float s = size / 8;
		pose.scale(s, -s, s);
		String fitted = font.plainSubstrByWidth(text, (int) (maxWidth / s));
		buffers.submitText(pose, 0, -4, Component.literal(fitted).getVisualOrderText(), false, Font.DisplayMode.NORMAL, 0xF000F0, color, 0, 0);
		pose.popPose();
	}

	/** One textured quad, four corners as x, y, u, v. */
	private static void picture(VertexConsumer q, PoseStack.Pose p, float... v) {
		for (int i = 0; i < 16; i += 4) {
			q.addVertex(p, v[i], v[i + 1], 0).setColor(0xFFFFFFFF).setUv(v[i + 2], v[i + 3])
				.setLight(0xF000F0);
		}
	}

	/** Text facing the camera, centered on {@code pos}; {@code scale} 1 is about name-tag size. */
	public static void text(Vec3 pos, String text, int color, float scale) {
		if (pose == null || !camera.initialized) return;
		Font font = Minecraft.getInstance().font;
		Vec3 c = camera.pos;
		pose.pushPose();
		pose.translate((float) (pos.x - c.x), (float) (pos.y - c.y), (float) (pos.z - c.z));
		pose.mulPose(camera.orientation);
		float s = 0.025F * scale;
		pose.scale(s, -s, s);
		buffers.submitText(pose, -font.width(text) / 2.0F, 0, Component.literal(text).getVisualOrderText(), true, Font.DisplayMode.NORMAL, 0xF000F0, color, 0, 0);
		pose.popPose();
	}
}
