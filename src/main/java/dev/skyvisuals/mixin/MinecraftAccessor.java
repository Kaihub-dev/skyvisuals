package dev.skyvisuals.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Target class: {@link Minecraft}; field {@code fontManager} (read-only access, used to reload only the fonts). */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Accessor("fontManager")
	FontManager skyvisuals$fontManager();
}
