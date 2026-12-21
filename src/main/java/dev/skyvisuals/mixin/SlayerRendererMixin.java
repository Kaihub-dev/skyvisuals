package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.skyblock.SlayerEncounter;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class SlayerRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void skyvisuals$bossSize(LivingEntity mob, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (SkyVisualsClient.configManager() == null) return;
		float factor = SkyVisualsClient.cfg().world.slayerBossScale;
		if (factor == 1 || !SlayerEncounter.isBoss(mob)) return;
		state.scale *= factor;
		if (state.nameTagAttachment != null) state.nameTagAttachment = state.nameTagAttachment.multiply(1, factor, 1);
	}
}
