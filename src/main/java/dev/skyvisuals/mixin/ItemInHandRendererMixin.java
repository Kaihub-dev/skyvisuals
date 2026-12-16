package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.anim.ItemKinds;
import dev.skyvisuals.anim.SwingTracker;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionfc;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First-person held item animation. Render path only: nothing here affects attack timing, reach, damage, mining
 * speed or networking.
 * <p>
 * Target class: {@link ItemInHandRenderer} (net.minecraft.client.renderer.ItemInHandRenderer, 26.2 official names).
 */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	/**
	 * Target: {@code renderHandsWithItems(float, PoseStack, SubmitNodeCollector, LocalPlayer, int)},
	 * call {@code LocalPlayer.getAttackAnim(float)}. Swaps the swing progress for the visual one (speed / haste).
	 */
	@ModifyExpressionValue(method = "submitHandsWithItems",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackAnim(F)F"))
	private float skyvisuals$visualSwing(float original, @Local(argsOnly = true) float frameInterp) {
		return SwingTracker.visualAttackAnim(original, frameInterp);
	}

	/**
	 * Target: {@code submitHandsWithItems}, first {@code PoseStack.mulPose(Quaternionfc)} — the X-axis camera sway
	 * {@code (viewXRot - xBob) * 0.1}.
	 */
	@WrapWithCondition(method = "submitHandsWithItems",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V", ordinal = 0))
	private boolean skyvisuals$swayX(PoseStack poseStack, Quaternionfc rotation) {
		return SkyVisualsClient.cfg().itemAnimation.sway;
	}

	/** Target: {@code submitHandsWithItems}, second {@code PoseStack.mulPose(Quaternionfc)} — the Y-axis sway. */
	@WrapWithCondition(method = "submitHandsWithItems",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V", ordinal = 1))
	private boolean skyvisuals$swayY(PoseStack poseStack, Quaternionfc rotation) {
		return SkyVisualsClient.cfg().itemAnimation.sway;
	}

	/**
	 * Target: {@code renderArmWithItem(AbstractClientPlayer, float, float, InteractionHand, float, ItemStack, float,
	 * PoseStack, SubmitNodeCollector, int)}, right after its {@code PoseStack.pushPose()}. Applies the position
	 * offset in view space (X mirrored for the left arm). The matching popPose keeps it local to this hand.
	 */
	@Inject(method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
	private void skyvisuals$offset(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand, float attack,
			ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (itemStack.isEmpty()) return;
		SkyVisualsConfig.ItemProfile cfg = SkyVisualsClient.cfg().itemAnimation.profile(ItemKinds.of(itemStack));
		if (cfg.x == 0 && cfg.y == 0 && cfg.z == 0) return;
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		float invert = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
		poseStack.translate(cfg.x * invert, cfg.y, cfg.z);
	}

	/**
	 * Target: {@code submitArmWithItem}, before each {@code ItemInHandRenderer.renderItem(...)} call (crossbow and
	 * generic branches). Scales the item model about its own origin.
	 */
	@Inject(method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
	private void skyvisuals$scale(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand, float attack,
			ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		float s = SkyVisualsClient.cfg().itemAnimation.profile(ItemKinds.of(itemStack)).scale;
		if (s != 1.0F) poseStack.scale(s, s, s);
	}

	@Shadow
	protected abstract void swingArm(float attack, PoseStack poseStack, int invert, HumanoidArm arm);

	/**
	 * The minimal swing: vanilla's swing rotation (applyItemArmAttackTransform) without the arm movement, with the
	 * tip angle scaled by the strength setting. The item turns about the hand.
	 */
	@Unique
	private static void skyvisuals$minimalSwing(PoseStack poseStack, HumanoidArm arm, float attack) {
		float strength = SkyVisualsClient.cfg().itemAnimation.minimalSwingStrength;
		int invert = arm == HumanoidArm.RIGHT ? 1 : -1;
		float y = Mth.sin(attack * attack * Mth.PI);
		poseStack.mulPose(Axis.YP.rotationDegrees(invert * (45.0F + y * -20.0F * strength)));
		float xz = Mth.sin(Mth.sqrt(attack) * Mth.PI);
		poseStack.mulPose(Axis.ZP.rotationDegrees(invert * xz * -20.0F * strength));
		poseStack.mulPose(Axis.XP.rotationDegrees(xz * -80.0F * strength));
		poseStack.mulPose(Axis.YP.rotationDegrees(invert * -45.0F));
	}

	@Unique
	private boolean skyvisuals$swingDone;

	/**
	 * Target: {@code submitArmWithItem}, HEAD (cancellable). Skips drawing the empty main hand or the off-hand item
	 * when those options are on. Render only.
	 */
	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$hideHands(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand, float attack,
			ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		SkyVisualsConfig.ItemAnimation a = SkyVisualsClient.cfg().itemAnimation;
		if (hand == InteractionHand.OFF_HAND ? a.hideOffhand && !itemStack.isEmpty() : a.hideEmptyHand && itemStack.isEmpty()) ci.cancel();
	}

	/** Target: {@code submitArmWithItem}, HEAD. Clears the per-hand blockhit flag. */
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void skyvisuals$resetBlockhit(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand, float attack,
			ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		skyvisuals$swingDone = false;
	}

	/**
	 * Target: {@code submitArmWithItem}, after the 5th {@code applyItemArmTransform} call (ordinal 4: the plain
	 * "not using an item" branch). With the blockhit option, holding use with a sword shows the old block pose: the
	 * swing is applied first and the block rotation after it, like the 1.7/1.8 client. Render only.
	 */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;applyItemArmTransform(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/HumanoidArm;F)V",
		ordinal = 4, shift = At.Shift.AFTER))
	private void skyvisuals$blockhit(AbstractClientPlayer player, float frameInterp, float xRot, InteractionHand hand, float attack,
			ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (!SkyVisualsClient.cfg().itemAnimation.blockhit || hand != InteractionHand.MAIN_HAND) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null || !mc.options.keyUse.isDown() || !itemStack.is(ItemTags.SWORDS)) return;
		HumanoidArm arm = player.getMainArm();
		int invert = arm == HumanoidArm.RIGHT ? 1 : -1;
		if (SkyVisualsClient.cfg().itemAnimation.minimalSwing) skyvisuals$minimalSwing(poseStack, arm, attack);
		else swingArm(attack, poseStack, invert, arm);
		poseStack.translate(invert * -0.14142136F, 0.08F, 0.14142136F);
		poseStack.mulPose(Axis.XP.rotationDegrees(-102.25F));
		poseStack.mulPose(Axis.YP.rotationDegrees(invert * 13.365F));
		poseStack.mulPose(Axis.ZP.rotationDegrees(invert * 78.05F));
		skyvisuals$swingDone = true;
	}

	/**
	 * Target: {@code itemUsed(InteractionHand)}, HEAD (cancellable). Holding use re-triggers vanilla's "item used" dip
	 * every few ticks, which keeps the hand lowered; with the blockhit look the sword stays up instead. Visual only.
	 */
	@Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$keepBlockingSwordUp(InteractionHand hand, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (hand == InteractionHand.MAIN_HAND && SkyVisualsClient.cfg().itemAnimation.blockhit && mc.player != null
				&& mc.player.getMainHandItem().is(ItemTags.SWORDS)) {
			ci.cancel();
		}
	}

	/**
	 * Target: {@code submitArmWithItem}, every {@code swingArm} call: skipped once the blockhit pose applied the swing.
	 * With the minimal swing only its rotation is applied (no arm movement), so the item tips forward in the hand.
	 */
	@WrapWithCondition(method = "submitArmWithItem", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V"))
	private boolean skyvisuals$skipSwing(ItemInHandRenderer self, float attack, PoseStack poseStack, int invert, HumanoidArm arm) {
		if (skyvisuals$swingDone) return false;
		if (!SkyVisualsClient.cfg().itemAnimation.minimalSwing) return true;
		skyvisuals$minimalSwing(poseStack, arm, attack);
		return false;
	}

	/**
	 * Target: {@code tick()}, float constant {@code 0.4F} — the per-tick step of the equip (raise/lower) animation
	 * height. Only changes how fast the hand visually moves.
	 */
	/**
	 * Target: {@code tick()}, {@code LocalPlayer.getItemSwapScale(float)}: the attack cooldown that lowers the hand
	 * after a hit. Reported as full when the dip is turned off. The real cooldown is unchanged.
	 */
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
	private float skyvisuals$noCooldownDip(float scale) {
		return SkyVisualsClient.cfg().itemAnimation.noCooldownDip ? 1.0F : scale;
	}

	@ModifyConstant(method = "tick", constant = @Constant(floatValue = 0.4F), require = 0)
	private float skyvisuals$equipStep(float original) {
		return original * SkyVisualsClient.cfg().itemAnimation.equipSpeedMultiplier;
	}

	/** Target: {@code tick()}, float constant {@code -0.4F} — the negative clamp bound of the same step. */
	@ModifyConstant(method = "tick", constant = @Constant(floatValue = -0.4F), require = 0)
	private float skyvisuals$equipStepNeg(float original) {
		return original * SkyVisualsClient.cfg().itemAnimation.equipSpeedMultiplier;
	}
}
