package dev.skyvisuals.sky;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxSettings;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.render.GpuImage;
import dev.skyvisuals.render.SkyVisualsPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.Util;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;
import java.util.OptionalDouble;
import java.util.Optional;

/**
 * Draws the custom sky as an inside cube around the camera. The fragment shader converts each pixel's view
 * direction to equirectangular UVs, so there is no pinching or seam when looking straight up or down.
 */
public final class SkyboxRenderer {
	private static GpuBuffer cube;
	private static volatile float nightBlend;

	/** 0 by day, 1 at night: how far the preset sky has faded to its night preset (0 when the fade is off). */
	public static float nightBlend() {
		return nightBlend;
	}

	private SkyboxRenderer() {}

	public static void render(SkyboxSettings s, SkyRenderState state, SkyRenderer vanilla) {
		double seconds = Util.getMillis() / 1000.0;
		RenderPipeline pipeline = SkyVisualsPipelines.SKYBOX;
		GpuImage a;
		GpuImage b;
		float blend = 0;
		Matrix4f textureMat = new Matrix4f();
		Vector3f offset = new Vector3f(SkyboxSelector.uOffset(s, seconds), SkyboxSelector.vOffset(s, seconds), 0);
		switch (s.mode) {
			case FRAME_SEQUENCE -> {
				List<GpuImage> frames = SkyboxManager.frames(s.frameFolderPath);
				if (frames.isEmpty()) return;
				a = b = frames.get(SkyboxSelector.frameIndex(seconds, s.frameRate, frames.size()));
			}
			case DAY_NIGHT_BLEND -> {
				a = SkyboxManager.image(s.dayImagePath);
				b = SkyboxManager.image(s.nightImagePath);
				blend = 1.0F - SkyboxSelector.dayFactor(state.sunAngle);
				offset.set(0, 0, blend);
			}
			case PRESET -> {
				pipeline = SkyVisualsPipelines.PRESETS;
				a = b = SkyboxManager.cloudNoise();
				double u = seconds * (0.004 + s.scrollSpeedX) + seconds * s.rotationSpeed / 360.0;
				double v = seconds * (0.0015 + s.scrollSpeedY);
				offset.set((float) (u - Math.floor(u)), (float) (v - Math.floor(v)), s.preset.ordinal());
				float night = s.dayNightTransition && state.skybox == DimensionType.Skybox.OVERWORLD ? 1.0F - SkyboxSelector.dayFactor(state.sunAngle) : 0.0F;
				nightBlend = night;
				textureMat = presetUniforms(seconds, s.nightPreset.ordinal(), night);
			}
			default -> a = b = SkyboxManager.image(s.staticImagePath);
		}
		if (a == null || b == null) return;
		if (pipeline == SkyVisualsPipelines.SKYBOX && SkyboxSelector.isGrid(s.imageLayout, a.width, a.height)) {
			textureMat.m03(1.0F); // TextureMat[0].w: sample as the 3x2 face grid
		}

		float bright = s.brightness;
		Vector4f color = new Vector4f(
			(s.tint >> 16 & 255) / 255f * bright,
			(s.tint >> 8 & 255) / 255f * bright,
			(s.tint & 255) / 255f * bright,
			1.0F);
		GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
			.writeTransform(RenderSystem.getModelViewMatrixCopy(), color, offset, textureMat);
		GpuTextureView colorTarget = Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView();
		GpuTextureView depthTarget = Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView();
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		GpuBuffer indexBuffer = indices.getBuffer(36);

		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
				.createRenderPass(() -> "Sky Visuals sky", colorTarget, Optional.empty(), depthTarget, OptionalDouble.empty())) {
			pass.setPipeline(pipeline);
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("DynamicTransforms", transforms);
			pass.bindTexture("Sampler0", a.getTextureView(), a.getSampler());
			if (pipeline == SkyVisualsPipelines.SKYBOX) pass.bindTexture("Sampler1", b.getTextureView(), b.getSampler());
			pass.setVertexBuffer(0, cube().slice());
			pass.setIndexBuffer(indexBuffer, indices.type());
			pass.drawIndexed(36, 1, 0, 0, 0);
		}

		if (s.drawSunMoonStars && state.skybox == DimensionType.Skybox.OVERWORLD) {
			vanilla.renderSunMoonAndStars(new PoseStack(), state.sunAngle, state.moonAngle, state.starAngle,
				state.moonPhase, state.rainBrightness, state.starBrightness);
		}
	}

	/**
	 * Theme sky colors in columns 0-3 (rgb), the time in seconds in column 0 w, the night preset index in column 1 w
	 * and the day/night fade (0 = day preset only) in column 2 w.
	 */
	private static Matrix4f presetUniforms(double seconds, int nightPreset, float night) {
		ThemePalette t = ThemePalette.byName(dev.skyvisuals.SkyVisualsClient.cfg().theme.name);
		Matrix4f m = new Matrix4f();
		m.setColumn(0, rgb(t.skyTop, (float) (seconds % 3600.0)));
		m.setColumn(1, rgb(t.skyMid, nightPreset));
		m.setColumn(2, rgb(t.skyWarm, night));
		m.setColumn(3, rgb(t.skyHorizon, 0));
		return m;
	}

	private static Vector4f rgb(int argb, float w) {
		return new Vector4f((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, w);
	}

	private static GpuBuffer cube() {
		if (cube != null) return cube;
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);
			float d = 100.0F;
			for (int face = 0; face < 6; face++) {
				Matrix4f pose = new Matrix4f();
				switch (face) {
					case 1 -> pose.rotationX((float) (Math.PI / 2));
					case 2 -> pose.rotationX((float) (-Math.PI / 2));
					case 3 -> pose.rotationX((float) Math.PI);
					case 4 -> pose.rotationZ((float) (Math.PI / 2));
					case 5 -> pose.rotationZ((float) (-Math.PI / 2));
					default -> { }
				}
				builder.addVertex(pose, -d, -d, -d);
				builder.addVertex(pose, -d, -d, d);
				builder.addVertex(pose, d, -d, d);
				builder.addVertex(pose, d, -d, -d);
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				cube = RenderSystem.getDevice().createBuffer(() -> "Sky Visuals sky cube", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, mesh.vertexBuffer());
			}
		}
		return cube;
	}
}
