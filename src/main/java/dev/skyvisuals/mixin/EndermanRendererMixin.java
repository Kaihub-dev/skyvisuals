package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.skyblock.SlayerHelper;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndermanRenderer.class)
abstract class EndermanRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/EnderMan;Lnet/minecraft/client/renderer/entity/state/EndermanRenderState;F)V", at = @At("TAIL"))
	private void skyvisuals$bossSize(EnderMan mob, EndermanRenderState state, float partialTicks, CallbackInfo ci) {
		if (SkyVisualsClient.configManager() == null) return;
		float factor = SkyVisualsClient.cfg().world.endermanBossScale;
		if (factor == 1 || !SlayerHelper.isEndermanBoss(mob)) return;
		state.scale *= factor;
		if (state.nameTagAttachment != null) state.nameTagAttachment = state.nameTagAttachment.multiply(1, factor, 1);
	}
}
