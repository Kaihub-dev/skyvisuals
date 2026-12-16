package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.cosmetics.Cosmetics;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your cape cosmetic on your own player only. Target: {@link AvatarRenderer#extractRenderState} (26.2). */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	/** Target: {@code extractRenderState(AvatarlikeEntity, AvatarRenderState, float)}, TAIL: swap in the chosen cape. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void skyvisuals$cape(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		if (SkyVisualsClient.configManager() != null && Cosmetics.isLocalPlayer(state.id)) state.skin = Cosmetics.withCape(state.skin);
	}
}
