package dev.skyvisuals.blur;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.SkyVisualsPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;

import java.util.Optional;

/**
 * Motion blur as a post pass over the world image (before the GUI is drawn):
 * {@code blended = mix(current, history, weight)}, then {@code blended} becomes both the new history and the frame.
 * This is an exponential accumulation buffer; {@code samples} sets how many past frames effectively contribute
 * (weight = strength * (1 - 1/samples)). Paused, menu open or disabled: nothing runs and history is dropped, so the
 * effect restarts cleanly. Targets follow the main target's size, so window resizes are handled.
 */
public final class MotionBlurRenderer {
	private static TextureTarget history;
	private static TextureTarget scratch;
	private static MappableRingBuffer config;
	private static boolean historyValid;
	/** Frames blended since start; read by the client game test. */
	public static long blendedFrames;

	private MotionBlurRenderer() {}

	public static float weight(SkyVisualsConfig.MotionBlur cfg) {
		return Math.min(0.95F, cfg.strength * (1.0F - 1.0F / Math.max(2, cfg.samples)));
	}

	public static void afterWorld(boolean worldRendered) {
		Minecraft mc = Minecraft.getInstance();
		SkyVisualsConfig.MotionBlur cfg = SkyVisualsClient.cfg().motionBlur;
		if (!cfg.enabled) {
			release();
			return;
		}
		boolean active = worldRendered && mc.level != null && mc.gui.screen() == null && !mc.isPaused() && cfg.strength > 0.0F;
		if (!active) {
			historyValid = false;
			return;
		}
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		if (main.getColorTexture() == null) return;
		int w = main.width;
		int h = main.height;
		if (history == null || history.width != w || history.height != h) {
			if (history == null) {
				history = new TextureTarget("Sky Visuals motion blur history", w, h, false, GpuFormat.RGBA8_UNORM);
				scratch = new TextureTarget("Sky Visuals motion blur scratch", w, h, false, GpuFormat.RGBA8_UNORM);
			} else {
				history.resize(w, h);
				scratch.resize(w, h);
			}
			historyValid = false;
		}
		if (config == null) {
			config = new MappableRingBuffer(() -> "Sky Visuals motion blur config", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 16);
		}

		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		if (!historyValid) {
			encoder.copyTextureToTexture(main.getColorTexture(), history.getColorTexture(), 0, 0, 0, 0, 0, w, h);
			historyValid = true;
			return;
		}

		try (GpuBufferSlice.MappedView view = config.currentBuffer().map(false, true)) {
			Std140Builder.intoBuffer(view.data()).putFloat(weight(cfg));
		}
		try (RenderPass pass = encoder.createRenderPass(() -> "Sky Visuals motion blur", scratch.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(SkyVisualsPipelines.MOTION_BLUR);
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("MotionBlurConfig", config.currentBuffer());
			pass.bindTexture("CurrentSampler", main.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.bindTexture("HistorySampler", history.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.draw(3, 1, 0, 0);
		}
		config.rotate();
		encoder.copyTextureToTexture(scratch.getColorTexture(), history.getColorTexture(), 0, 0, 0, 0, 0, w, h);
		encoder.copyTextureToTexture(scratch.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, w, h);
		blendedFrames++;
	}

	/** Free GPU resources when the effect is turned off. */
	public static void release() {
		if (history != null) {
			history.destroyBuffers();
			scratch.destroyBuffers();
			history = null;
			scratch = null;
		}
		if (config != null) {
			config.close();
			config = null;
		}
		historyValid = false;
	}
}
