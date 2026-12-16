package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.skyvisuals.perf.Culling;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Performance: block entity (heads, signs, chests, banners) distance. Target: {@link BlockEntityRenderDispatcher} (26.2). */
@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherMixin {
	@Shadow
	private Vec3 cameraPos;

	/** Target: {@code tryExtractRenderState}, {@code BlockEntityRenderer.shouldRender(BlockEntity, Vec3)}. Can only turn a draw off. */
	@ModifyExpressionValue(method = "tryExtractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;shouldRender(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/phys/Vec3;)Z"))
	private boolean skyvisuals$cull(boolean render, @Local(argsOnly = true) BlockEntity blockEntity) {
		return render && !Culling.hideBlockEntity(blockEntity, cameraPos);
	}
}
