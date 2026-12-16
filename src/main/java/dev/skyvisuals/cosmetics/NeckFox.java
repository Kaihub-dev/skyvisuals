package dev.skyvisuals.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Map;

/**
 * The vanilla fox, model and texture unchanged, worn like a stole around your neck: its body lies across the back of
 * your neck at collar height, its head rests on your left shoulder looking forward with its front paws hanging over
 * your chest, and its tail lies over your right shoulder with the white tip in front. It breathes, now and then turns
 * its head, and its tail flutters while you are in the air. The hind legs are tucked away, and the body is drawn a little
 * longer so that it closes the ring between head and tail behind your neck.
 * <p>
 * Every part is posed here in the fox model's own space (pixels, y down), which is placed on the player's body part
 * scaled by {@link #SCALE}; the body part's origin is the top middle of the shoulders, its back is at +z.
 */
public final class NeckFox {
	public static final String ID = "NECK_FOX";
	private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/fox/fox.png");
	/** Fox size on the player: its body is about as long as your head is wide. */
	static final float SCALE = 0.75F;
	/** One player pixel in fox pixels. */
	private static final float PX = 1 / SCALE;

	private static Model model;

	private NeckFox() {}

	/**
	 * The fox model; its parts take their pose when it is drawn (the world draws later than this code submits). The
	 * tail comes from a second copy of the fox so that it does not hang off the stretched body.
	 */
	private static final class Model extends net.minecraft.client.model.Model<float[]> {
		private final ModelPart head, body, bodyTail, tail;
		private final ModelPart[] legs;

		Model(ModelPart fox, ModelPart tail) {
			super(new ModelPart(List.of(), Map.of("fox", fox, "tail", tail)), RenderTypes::entityCutout);
			head = fox.getChild("head");
			body = fox.getChild("body");
			bodyTail = body.getChild("tail");
			this.tail = tail;
			legs = new ModelPart[] {fox.getChild("left_front_leg"), fox.getChild("right_front_leg"), fox.getChild("left_hind_leg"), fox.getChild("right_hind_leg")};
		}

		@Override
		public void setupAnim(float[] p) {
			super.setupAnim(p);
			// body: on its side behind your neck, head end at your left (+x), belly toward your neck
			body.setPos(p[0], p[1], p[2]);
			body.setRotation(0, 0, Mth.HALF_PI);
			body.yScale = p[17];
			bodyTail.visible = false;
			// head: on the back half of the left shoulder, next to the body's end, nose forward
			head.setPos(p[3], p[4], p[5]);
			head.setRotation(p[6], p[7], p[8]);
			// front paws hang over your chest under the head; the hind legs are tucked away
			legs[0].setPos(6.4F, p[9], p[10]);
			legs[1].setPos(4.4F, p[9], p[10]);
			for (int i = 0; i < 2; i++) legs[i].setRotation(p[11] * (i == 0 ? 1 : -1), 0, 0);
			legs[2].visible = false;
			legs[3].visible = false;
			tail.setPos(p[12], p[13], p[14]);
			tail.setRotation(p[15], p[16], 0);
		}
	}

	/**
	 * Draws the fox. The pose stack is at the player's body part; {@code air} (0..1) is how far you are in the air,
	 * {@code armor} lifts it onto a chestplate and helmet.
	 */
	static void draw(CosmeticRender.Sink sink, PoseStack poseStack, float ageInTicks, float air, boolean armor, int light) {
		if (model == null) {
			var models = Minecraft.getInstance().getEntityModels();
			model = new Model(models.bakeLayer(ModelLayers.FOX), models.bakeLayer(ModelLayers.FOX).getChild("body").getChild("tail"));
		}
		poseStack.pushPose();
		poseStack.scale(SCALE, SCALE, SCALE);
		sink.model(model, pose(ageInTicks, air, armor), poseStack, RenderTypes.entityCutout(TEXTURE), light);
		poseStack.popPose();
	}

	/**
	 * The posed numbers, in fox pixels (one player pixel is {@link #PX}): body pos (3), head pos (3) and turn (3), front
	 * paws y and z, paw swing, tail pos (3) and turn (2), body stretch. Pure (unit-tested).
	 */
	static float[] pose(float ageInTicks, float air, boolean armor) {
		float t = ageInTicks / 20F;
		float breathe = Mth.sin(t * 2.2F) * 0.25F;
		// a chestplate raises the shoulders a pixel; a helmet makes the head half a pixel wider and deeper
		float lift = armor ? PX : 0;
		float helmet = armor ? 0.5F * PX : 0;
		// a slow look to the side every ten seconds, eased in and out
		float look = Mth.sin(Mth.clamp((t % 10F - 7F) / 3F, 0, 1) * Mth.PI) * 0.45F;
		float flutter = Mth.sin(t * 18F) * 0.25F * air;
		// head and tail keep 4.6 px (plus the helmet) to the middle of your head; the body (11 long, starting 4 from its
		// pivot) is stretched to reach half a pixel past them, so there is no gap behind your neck
		float side = 4.6F * PX + helmet;
		float stretch = (side + 0.5F * PX) / 5.5F;
		return new float[] {
			// body (6 thick): centred behind your neck, from 1.1 px above the shoulders to 3.4 px below them, its near
			// side 4.6 px behind the middle of your head so it clears your head and hat
			9.5F * stretch, -1.1F * PX + breathe * 0.3F, 4.6F * PX + 3.5F + helmet,
			// head: its inner side 4.6 px out from the middle of your head, resting on the shoulder, over its back half
			side + 3, -4 - lift + breathe * 0.3F, 0.25F * PX + 5,
			// nose a little down and turned in toward your face
			0.08F + breathe * 0.1F, -0.22F + look, -0.1F,
			// front paws: from the shoulder top down over the front of your chest
			-0.8F - lift, -2.1F * PX - 1 - lift, Mth.sin(t * 1.3F) * 0.06F + flutter * 0.5F,
			// tail: along the right shoulder top from the body's end to just past your chest, white tip in front
			-side - 6, -4 - lift, 4.5F * PX + helmet,
			-Mth.HALF_PI + 0.12F + flutter, Mth.sin(t * 1.7F) * 0.06F + flutter * 0.4F,
			stretch,
		};
	}
}
