package dev.skyvisuals.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;

/**
 * Your cosmetics on your own player in the world (render only; other players are untouched): cloth cape, wings, halo,
 * accessories and the lore line. The drawing itself is in {@link CosmeticRender}, shared with the wardrobe preview.
 */
public final class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private final double[] point = new double[3];
	/** How far the designed wings have switched to their flying motion (0..1), eased over a quarter second. */
	private float fly;
	/** How far the designed wings are folded (see {@link CosmeticRender#wingFold}), eased over half a second. */
	private float fold = 0.4F;
	/** How far the accessories' in-air motion is on (see {@link CosmeticRender#airShare}) and its clock in seconds. */
	private float air;
	private double airSeconds;
	private long lastAt;

	public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible || !Cosmetics.isLocalPlayer(state.id)) return;
		SkyVisualsConfig.Cosmetics c = Cosmetics.cfg();
		CosmeticRender.Sink sink = CosmeticRender.Sink.of(collector);
		PlayerModel model = getParentModel();
		var player = Minecraft.getInstance().player;
		long now = net.minecraft.util.Util.getMillis();
		float seconds = Math.min(0.25F, (now - lastAt) / 1000F);
		lastAt = now;
		if (Cosmetics.clothCape() && state.showCape && !state.chestEquipment.is(Items.ELYTRA) && Cosmetics.CAPE.started()) {
			Identifier tex = Cosmetics.capeTexture();
			if (tex != null) CosmeticRender.cape(sink, poseStack, model.body, tex, Cosmetics.capeTextureSize(), capePoints(state), chestArmor(state), light);
		}
		if (!Cosmetics.NONE.equals(c.wings) && Cosmetics.WINGS.contains(c.wings)) {
			boolean flying = player != null && (player.getAbilities().flying || player.isFallFlying());
			boolean falling = player != null && !player.onGround() && player.getDeltaMovement().y < -0.45;
			boolean sprinting = player != null && player.isSprinting();
			boolean moving = player != null && player.getDeltaMovement().horizontalDistanceSqr() > 0.002;
			float step = seconds * 4;
			fly += ((flying || falling ? 1 : 0) - fly) * step;
			fold += (CosmeticRender.wingFold(flying, falling, sprinting, moving) - fold) * step * 0.5F;
			CosmeticRender.wings(sink, poseStack, model.body, c.wings, c.wingSize, c.wingSpeed, c.wingsGlow, fly, fold,
				state.ageInTicks, light);
		}
		if (c.halo) CosmeticRender.halo(sink, poseStack, model.head, state.ageInTicks);
		boolean airborne = player != null && !player.onGround() && !player.isInWater() && !player.isPassenger() && !player.onClimbable();
		air = CosmeticRender.airShare(air, airborne, seconds);
		airSeconds += seconds * air;
		for (String id : new String[] {c.hat, c.back, c.shoulder})
			CosmeticRender.accessory(sink, poseStack, model, id, state.ageInTicks, airSeconds, air, chestArmor(state), light);
		CosmeticRender.lore(sink, poseStack, model.head, c.lore, c.loreColor, Minecraft.getInstance().gameRenderer.mainCamera().rotation(), Accessories.get(c.hat) != null, light);
	}

	/** True when a chestplate is drawn on the body (an equippable chest item with an armour model, not an elytra). */
	private static boolean chestArmor(AvatarRenderState state) {
		var equippable = state.chestEquipment.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
		return equippable != null && equippable.slot() == net.minecraft.world.entity.EquipmentSlot.CHEST && equippable.assetId().isPresent()
			&& !state.chestEquipment.is(Items.ELYTRA);
	}

	/** The cloth cape's points this frame, with a travelling wave while you move (drawn only, never in the simulation). */
	private float[][] capePoints(AvatarRenderState state) {
		float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		int n = CapePhysics.SEGMENTS;
		float[][] p = new float[n + 1][3];
		for (int i = 0; i <= n; i++) {
			Cosmetics.CAPE.local(i, partial, state.bodyRot, point);
			p[i][0] = (float) point[0];
			p[i][1] = (float) point[1];
			p[i][2] = (float) point[2];
		}
		var player = Minecraft.getInstance().player;
		double speed = player == null ? 0 : player.getDeltaMovement().horizontalDistance();
		float amp = (float) Math.min(1, speed * 4) * 0.035F;
		if (amp > 0) {
			float age = state.ageInTicks;
			for (int i = n; i >= 1; i--) {
				float ty = p[i][1] - p[i - 1][1], tz = p[i][2] - p[i - 1][2];
				float len = Math.max(1e-4F, Mth.sqrt(ty * ty + tz * tz));
				float wave = amp * i / n * Mth.sin(age * 0.6F - i * 0.8F);
				p[i][1] += -tz / len * wave;
				p[i][2] += ty / len * wave;
			}
		}
		return p;
	}
}
