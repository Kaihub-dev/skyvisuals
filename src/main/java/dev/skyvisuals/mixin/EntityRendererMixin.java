package dev.skyvisuals.mixin;

import dev.skyvisuals.perf.Culling;
import dev.skyvisuals.world.DungeonEsp;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Performance: name tag distance; dungeon key-mob outlines. Target: {@link EntityRenderer} (26.2). */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	/** Target: final {@code extractNameTags(T, S, float, double, double)}, the name tag distance in blocks (vanilla 64). */
	@ModifyVariable(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
		at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double skyvisuals$nameTagDistance(double blocks) {
		return Math.sqrt(Culling.nameTagDistanceSq(blocks * blocks));
	}

	/** Target: {@code extractRenderState(T, S, float)}, TAIL: a glow outline (seen through walls) on highlighted dungeon mobs. */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void skyvisuals$keyMobGlow(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
		Integer color = DungeonEsp.glowColor(entity);
		if (color == null) color = dev.skyvisuals.world.BossHelpers.glowColor(entity);
		if (color != null) state.outlineColor = color | 0xFF000000;
		if (state.nameTag != null) {
			net.minecraft.network.chat.Component tag = dev.skyvisuals.combat.NameTags.replace(entity, state.nameTag);
			if (tag != null) state.nameTag = tag;
		}
	}
}
