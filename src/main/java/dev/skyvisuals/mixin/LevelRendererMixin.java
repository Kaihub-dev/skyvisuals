package dev.skyvisuals.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxSettings;
import dev.skyvisuals.sky.SkyboxManager;
import dev.skyvisuals.sky.SkyboxRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom skybox and block outline. When a custom sky is active and its textures loaded, the vanilla sky pass is replaced by an
 * equivalent frame-graph pass that draws our sky (then optionally the vanilla sun, moon and stars). Anything missing
 * leaves the vanilla pass untouched.
 * <p>
 * Target class: {@link LevelRenderer} (net.minecraft.client.renderer.LevelRenderer, 26.2).
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Shadow
	private @Nullable SkyRenderer skyRenderer;

	@Shadow
	@Final
	private LevelTargetBundle targets;

	@Shadow
	@Final
	private LevelRenderState levelRenderState;

	/** Target: private {@code addSkyPass(FrameGraphBuilder, CameraRenderState, GpuBufferSlice)}, HEAD (cancellable). */
	@Inject(method = "addSkyPass", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$customSky(FrameGraphBuilder frame, CameraRenderState cameraState, GpuBufferSlice skyFog, CallbackInfo ci) {
		FogType fogType = cameraState.fogType;
		if (fogType == FogType.POWDER_SNOW || fogType == FogType.LAVA || cameraState.entityRenderState.doesMobEffectBlockSky) return;
		SkyRenderState state = this.levelRenderState.skyRenderState;
		if (state.skybox == DimensionType.Skybox.NONE || this.skyRenderer == null) return;
		SkyboxSettings settings = SkyboxManager.active();
		if (settings == null || !SkyboxManager.ready(settings)) return;

		SkyRenderer vanilla = this.skyRenderer;
		FramePass pass = frame.addPass("skyvisuals_sky");
		this.targets.main = pass.readsAndWrites(this.targets.main);
		pass.executes(() -> {
			RenderSystem.setShaderFog(skyFog);
			SkyboxRenderer.render(settings, state, vanilla);
		});
		ci.cancel();
	}

	/**
	 * Target: private {@code submitBlockOutline(PoseStack, SubmitNodeCollector, LevelRenderState)}, HEAD (cancellable).
	 * With a custom outline the same shape is submitted with the chosen color and width instead.
	 */
	@Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$outline(PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState state, CallbackInfo ci) {
		SkyVisualsConfig.World w = dev.skyvisuals.SkyVisualsClient.cfg().world;
		if (!w.customOutline) return;
		ci.cancel();
		BlockOutlineRenderState outline = state.blockOutlineRenderState;
		if (outline == null) return;
		Vec3 cam = state.cameraRenderState.pos;
		BlockPos pos = outline.pos();
		poseStack.pushPose();
		poseStack.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
		collector.submitShapeOutline(poseStack, outline.shape(), RenderTypes.lines(), w.outlineColor, w.outlineWidth, outline.isTranslucent());
		poseStack.popPose();
	}
}
