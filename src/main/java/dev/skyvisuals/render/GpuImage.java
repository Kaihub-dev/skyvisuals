package dev.skyvisuals.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.GpuFormat;
import net.minecraft.client.renderer.texture.AbstractTexture;

/**
 * A GPU texture uploaded once from a {@link NativeImage}. Unlike {@code DynamicTexture} it frees the CPU copy right
 * after upload, so large skies and frame sequences cost GPU memory only. Linear filtering, repeat addressing.
 */
public final class GpuImage extends AbstractTexture {
	public final int width;
	public final int height;

	public GpuImage(String label, NativeImage image) {
		try {
			GpuDevice device = RenderSystem.getDevice();
			this.width = image.getWidth();
			this.height = image.getHeight();
			this.texture = device.createTexture(() -> label, 5, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
			this.textureView = device.createTextureView(this.texture);
			this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
			device.createCommandEncoder().writeToTexture(this.texture, image);
		} finally {
			image.close();
		}
	}

	public long bytes() {
		return (long) width * height * 4L;
	}
}
