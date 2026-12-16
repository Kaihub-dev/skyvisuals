package dev.skyvisuals.anim;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;

/**
 * Drives a purely visual copy of the local player's swing. It only reads {@code swinging}/{@code swingTime} to notice
 * that the game started (or restarted) a swing; the real swing, attack cooldown, reach, damage, mining speed and
 * every packet stay vanilla.
 */
public final class SwingTracker {
	private static final SwingStateMachine MACHINE = new SwingStateMachine();
	private static boolean lastSwinging;
	private static int lastSwingTime;

	private SwingTracker() {}

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) {
			MACHINE.reset();
			lastSwinging = false;
			return;
		}
		SkyVisualsConfig.ItemAnimation cfg = SkyVisualsClient.cfg().itemAnimation;
		float speed = swingSpeed(cfg, player);
		MACHINE.tick(speed);
		boolean newSwing = player.swinging && (!lastSwinging || player.swingTime < lastSwingTime);
		if (newSwing) MACHINE.trigger(visualDuration(player, cfg.ignoreHaste), speed);
		lastSwinging = player.swinging;
		lastSwingTime = player.swingTime;
	}

	/** Swing progress for the first-person renderer. Returns the vanilla value untouched when every option is off. */
	public static float visualAttackAnim(float vanilla, float partialTick) {
		SkyVisualsConfig cfg = SkyVisualsClient.cfg();
		SkyVisualsConfig.ItemAnimation a = cfg.itemAnimation;
		LocalPlayer player = Minecraft.getInstance().player;
		float speed = player == null ? a.swingSpeedMultiplier : swingSpeed(a, player);
		if (!cfg.animations.smoothSwing && speed == 1.0F && !a.ignoreHaste) return vanilla;
		return MACHINE.progress(partialTick, speed);
	}

	/** Visual swing speed for the held item (its per-item profile when that is on). */
	private static float swingSpeed(SkyVisualsConfig.ItemAnimation a, LocalPlayer player) {
		return a.profile(ItemKinds.of(player.getMainHandItem())).swingSpeed;
	}

	private static int visualDuration(LocalPlayer player, boolean ignoreHaste) {
		InteractionHand hand = player.swingingArm != null ? player.swingingArm : InteractionHand.MAIN_HAND;
		int base = player.getItemInHand(hand).getSwingAnimation().duration();
		int haste = MobEffectUtil.hasDigSpeed(player) ? MobEffectUtil.getDigSpeedAmplification(player) : -1;
		MobEffectInstance fatigue = player.getEffect(MobEffects.MINING_FATIGUE);
		return SwingMath.visualDurationTicks(base, haste, fatigue == null ? -1 : fatigue.getAmplifier(), ignoreHaste);
	}
}
