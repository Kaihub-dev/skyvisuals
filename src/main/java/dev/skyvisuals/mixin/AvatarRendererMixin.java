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

/** Local cape cosmetic and independent player model sizes. Target: {@link AvatarRenderer#extractRenderState} (26.2). */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	/** Target: {@code extractRenderState(AvatarlikeEntity, AvatarRenderState, float)}, TAIL: adjust the visual state. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void skyvisuals$appearance(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		if (SkyVisualsClient.configManager() == null) return;
		boolean self = Cosmetics.isLocalPlayer(state.id);
		if (self) state.skin = Cosmetics.withCape(state.skin);
		if (!(entity instanceof net.minecraft.world.entity.player.Player player)) return;
		if (!self && dev.skyvisuals.skyblock.SlayerEncounter.isBoss(player)) return;
		var world = SkyVisualsClient.cfg().world;
		float factor = self ? world.selfScale : world.playerScale;
		state.scale *= factor;
		if (state.nameTagAttachment != null) state.nameTagAttachment = state.nameTagAttachment.multiply(1, factor, 1);
	}
}
