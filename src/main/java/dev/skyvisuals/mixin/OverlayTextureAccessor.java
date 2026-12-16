package dev.skyvisuals.mixin;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Read access to the entity overlay texture so the hurt-flash color can be rewritten (Combat > Hit color).
 * <p>
 * Target class: {@link OverlayTexture} (26.2), field {@code texture}.
 */
@Mixin(OverlayTexture.class)
public interface OverlayTextureAccessor {
	@Accessor("texture")
	DynamicTexture skyvisuals$texture();
}
