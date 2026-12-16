package dev.skyvisuals.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Read access to the title and action bar state so they can be drawn in the theme (HUD > Themed titles / action bar).
 * <p>
 * Target class: {@link Hud} (26.2), fields {@code title}, {@code subtitle}, {@code titleTime},
 * {@code titleFadeInTime}, {@code titleStayTime}, {@code titleFadeOutTime}, {@code overlayMessageString},
 * {@code overlayMessageTime}, {@code animateOverlayMessageColor}.
 */
@Mixin(Hud.class)
public interface HudAccessor {
	@Accessor("title")
	Component skyvisuals$title();

	@Accessor("subtitle")
	Component skyvisuals$subtitle();

	@Accessor("titleTime")
	int skyvisuals$titleTime();

	@Accessor("titleFadeInTime")
	int skyvisuals$titleFadeInTime();

	@Accessor("titleStayTime")
	int skyvisuals$titleStayTime();

	@Accessor("titleFadeOutTime")
	int skyvisuals$titleFadeOutTime();

	@Accessor("overlayMessageString")
	Component skyvisuals$overlayMessage();

	@Accessor("overlayMessageTime")
	int skyvisuals$overlayMessageTime();

	@Accessor("animateOverlayMessageColor")
	boolean skyvisuals$animateOverlayMessageColor();
}
