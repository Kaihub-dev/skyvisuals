package dev.skyvisuals.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Render pipelines with shaders from {@code assets/skyvisuals/shaders/}. Registered through
 * {@code RenderPipelines.register} (made public by Fabric's transitive access wideners) so the shader manager
 * compiles them with the vanilla ones on every resource reload.
 */
public final class SkyVisualsPipelines {
	/** Inside-cube sky; the fragment shader samples an equirectangular texture by view direction (two for blending). */
	public static final RenderPipeline SKYBOX = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
		.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
		.withLocation(SkyVisualsClient.id("pipeline/skybox"))
		.withVertexShader(SkyVisualsClient.id("core/skybox"))
		.withFragmentShader(SkyVisualsClient.id("core/skybox"))
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1)
		.withCull(false)
		.withVertexBinding(0, DefaultVertexFormat.POSITION)
		.withPrimitiveTopology(PrimitiveTopology.QUADS)
		.build();

	/** Built-in generated skies (Sunset Clouds, Night Starfield, Aurora, ...), one shader with a preset index. */
	public static final RenderPipeline PRESETS = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
		.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
		.withLocation(SkyVisualsClient.id("pipeline/sky_presets"))
		.withVertexShader(SkyVisualsClient.id("core/skybox"))
		.withFragmentShader(SkyVisualsClient.id("core/sky_presets"))
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
		.withCull(false)
		.withVertexBinding(0, DefaultVertexFormat.POSITION)
		.withPrimitiveTopology(PrimitiveTopology.QUADS)
		.build();

	/** The motion blur shader's two frames and its weight. */
	private static final BindGroupLayout MOTION_BLUR_INPUTS = BindGroupLayout.builder()
		.withSampler("CurrentSampler")
		.withSampler("HistorySampler")
		.withUniform("MotionBlurConfig", UniformType.UNIFORM_BUFFER)
		.build();

	/** Full-screen blend of the current frame with the accumulated history (motion blur). */
	public static final RenderPipeline MOTION_BLUR = RenderPipeline.builder()
		.withLocation(SkyVisualsClient.id("pipeline/motion_blur"))
		.withVertexShader("core/screenquad")
		.withFragmentShader(SkyVisualsClient.id("post/motion_blur"))
		.withBindGroupLayout(MOTION_BLUR_INPUTS)
		.withColorTargetState(ColorTargetState.DEFAULT)
		.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
		.build();

	/** The colour grading shader's input frame and preset numbers. */
	private static final BindGroupLayout COLOR_GRADE_INPUTS = BindGroupLayout.builder()
		.withSampler("InSampler")
		.withUniform("ColorGradeConfig", UniformType.UNIFORM_BUFFER)
		.build();

	/** Full-screen colour grading of the world image. */
	public static final RenderPipeline COLOR_GRADE = RenderPipeline.builder()
		.withLocation(SkyVisualsClient.id("pipeline/color_grade"))
		.withVertexShader("core/screenquad")
		.withFragmentShader(SkyVisualsClient.id("post/color_grade"))
		.withBindGroupLayout(COLOR_GRADE_INPUTS)
		.withColorTargetState(ColorTargetState.DEFAULT)
		.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
		.build();

	private SkyVisualsPipelines() {}

	public static void register() {
		RenderPipelines.register(SKYBOX);
		RenderPipelines.register(PRESETS);
		RenderPipelines.register(MOTION_BLUR);
		RenderPipelines.register(COLOR_GRADE);
	}
}
