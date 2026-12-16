package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.skyvisuals.perf.Culling;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Performance: distance limits for armor stands and other non-player entities. Target: {@link EntityRenderDispatcher} (26.2). */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	/** Target: {@code shouldRender(Entity, Frustum, double, double, double)}, RETURN. Can only turn a draw off. */
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean skyvisuals$cull(boolean render, @Local(argsOnly = true) Entity entity,
			@Local(argsOnly = true, ordinal = 0) double camX, @Local(argsOnly = true, ordinal = 1) double camY,
			@Local(argsOnly = true, ordinal = 2) double camZ) {
		return render && !Culling.hideEntity(entity, camX, camY, camZ);
	}
}
