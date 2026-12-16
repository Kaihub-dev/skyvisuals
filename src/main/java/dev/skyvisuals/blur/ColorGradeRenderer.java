package dev.skyvisuals.blur;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.ColorGrade;
import dev.skyvisuals.render.SkyVisualsPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;

import java.util.Optional;

/**
 * Colour grading presets as one post pass over the world image (before the GUI, after motion blur). The frame is
 * drawn graded into a scratch target and copied back. Off (None or strength 0): nothing runs and the targets are freed.
 */
public final class ColorGradeRenderer {
	private static TextureTarget scratch;
	private static MappableRingBuffer config;
	/** Frames graded since start; read by the client game test. */
	public static long gradedFrames;

	private ColorGradeRenderer() {}

	/**
	 * A preset's numbers: tint r, g, b; saturation, contrast, brightness, vignette; shadow tone r, g, b; sepia.
	 * Pure (unit-tested).
	 */
	public static float[] params(ColorGrade grade) {
		return switch (grade) {
			case NONE -> new float[] {1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0};
			case WARM -> new float[] {1.08F, 1.0F, 0.88F, 1.1F, 1.05F, 0.01F, 0.15F, 0.03F, 0.01F, 0, 0};
			case COLD -> new float[] {0.9F, 0.98F, 1.1F, 0.95F, 1.05F, 0, 0.15F, 0, 0.01F, 0.04F, 0};
			case VIBRANT -> new float[] {1, 1, 1, 1.45F, 1.1F, 0.01F, 0.1F, 0, 0, 0, 0};
			case CINEMATIC -> new float[] {1.05F, 1.0F, 0.95F, 0.9F, 1.18F, -0.02F, 0.35F, 0, 0.03F, 0.06F, 0};
			case NOIR -> new float[] {1, 1, 1, 0, 1.3F, -0.03F, 0.4F, 0, 0, 0, 0};
			case SEPIA -> new float[] {1, 1, 1, 1, 1.05F, 0.02F, 0.25F, 0, 0, 0, 0.85F};
			case DREAMY -> new float[] {1.04F, 0.98F, 1.06F, 1.15F, 0.88F, 0.06F, 0.2F, 0.04F, 0, 0.05F, 0};
		};
	}

	public static void afterWorld(boolean worldRendered) {
		Minecraft mc = Minecraft.getInstance();
		SkyVisualsConfig.Visuals v = SkyVisualsClient.cfg().visuals;
		if (v.colorGrade == ColorGrade.NONE || v.colorGradeStrength <= 0) {
			release();
			return;
		}
		if (!worldRendered || mc.level == null) return;
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		if (main.getColorTexture() == null) return;
		int w = main.width;
		int h = main.height;
		if (scratch == null) scratch = new TextureTarget("Sky Visuals colour grade", w, h, false, GpuFormat.RGBA8_UNORM);
		else if (scratch.width != w || scratch.height != h) scratch.resize(w, h);
		if (config == null) {
			config = new MappableRingBuffer(() -> "Sky Visuals colour grade config", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 48);
		}
		float[] p = params(v.colorGrade);
		try (GpuBufferSlice.MappedView view = config.currentBuffer().map(false, true)) {
			Std140Builder.intoBuffer(view.data())
				.putVec4(p[0], p[1], p[2], v.colorGradeStrength)
				.putVec4(p[3], p[4], p[5], p[6])
				.putVec4(p[7], p[8], p[9], p[10]);
		}
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		try (RenderPass pass = encoder.createRenderPass(() -> "Sky Visuals colour grade", scratch.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(SkyVisualsPipelines.COLOR_GRADE);
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("ColorGradeConfig", config.currentBuffer());
			pass.bindTexture("InSampler", main.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.draw(3, 1, 0, 0);
		}
		config.rotate();
		encoder.copyTextureToTexture(scratch.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, w, h);
		gradedFrames++;
	}

	public static void release() {
		if (scratch != null) {
			scratch.destroyBuffers();
			scratch = null;
		}
		if (config != null) {
			config.close();
			config = null;
		}
	}
}
