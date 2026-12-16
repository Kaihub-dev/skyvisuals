package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.hud.CleanTabList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** The clean tab list ({@link CleanTabList}). Target class: {@link PlayerTabOverlay} (26.2). */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
	@Shadow
	private @Nullable Component footer;
	@Shadow
	private @Nullable Component header;

	@Shadow
	protected abstract List<PlayerInfo> getPlayerInfos();

	@Shadow
	public abstract Component getNameForDisplay(PlayerInfo info);

	/** Target: {@code extractRenderState(GuiGraphicsExtractor, int, Scoreboard, Objective)}, HEAD (cancellable). */
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$cleanTabList(GuiGraphicsExtractor graphics, int screenWidth, Scoreboard scoreboard, @Nullable Objective objective, CallbackInfo ci) {
		if (!SkyVisualsClient.cfg().hud.cleanTabList) return;
		ci.cancel();
		CleanTabList.render(graphics, screenWidth, this.getPlayerInfos(), this.header, this.footer, this::getNameForDisplay);
	}
}
