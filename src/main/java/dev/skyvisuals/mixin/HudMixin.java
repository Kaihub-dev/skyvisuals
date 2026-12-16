package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.hud.RarityGlow;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rarity glow behind hotbar items, and the pumpkin / portal / nausea overlay switches. Target: {@link Hud} (26.2). */
@Mixin(Hud.class)
abstract class HudMixin {
	@org.spongepowered.asm.mixin.Shadow
	@org.spongepowered.asm.mixin.Final
	private static java.util.Comparator<net.minecraft.world.scores.PlayerScoreEntry> SCORE_DISPLAY_ORDER;

	/** Target: private {@code displayScoreboardSidebar(GuiGraphicsExtractor, Objective)}, HEAD (cancellable): the compact sidebar. */
	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$compactSidebar(GuiGraphicsExtractor graphics, net.minecraft.world.scores.Objective objective, CallbackInfo ci) {
		if (!SkyVisualsClient.cfg().hud.compactScoreboard) return;
		ci.cancel();
		dev.skyvisuals.hud.CompactSidebar.render(graphics, objective, SCORE_DISPLAY_ORDER);
	}

	/** Target: private {@code extractSlot(GuiGraphicsExtractor, int, int, DeltaTracker, Player, ItemStack, int)}, HEAD. */
	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void skyvisuals$rarity(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker delta, Player player, ItemStack stack, int seed, CallbackInfo ci) {
		RarityGlow.drawInHotbar(graphics, stack, x, y);
	}

	/** Target: {@code setOverlayMessage(Component, boolean)}, HEAD: the action bar, read for SkyBlock ability use. */
	@Inject(method = "setOverlayMessage", at = @At("HEAD"))
	private void skyvisuals$actionBar(net.minecraft.network.chat.Component message, boolean animate, CallbackInfo ci) {
		dev.skyvisuals.Guard.run("ability cooldowns", () -> dev.skyvisuals.skyblock.AbilityCooldowns.onMessage(message, true));
		dev.skyvisuals.Guard.run("room secrets", () -> dev.skyvisuals.skyblock.DungeonScore.onActionBar(dev.skyvisuals.chat.ChatText.plain(message.getString())));
	}

	/** Target: private {@code extractSlot(...)}, TAIL: SkyBlock ability cooldown sweep over the hotbar item. */
	@Inject(method = "extractSlot", at = @At("TAIL"))
	private void skyvisuals$abilityCooldown(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker delta, Player player, ItemStack stack, int seed, CallbackInfo ci) {
		dev.skyvisuals.skyblock.AbilityCooldowns.draw(graphics, stack, x, y);
	}

	/**
	 * Target: private {@code extractCameraOverlays}, first {@code extractTextureOverlay} call: the camera overlay of
	 * worn equipment (the carved pumpkin blur). Skipped when the pumpkin overlay is hidden.
	 */
	@WrapWithCondition(method = "extractCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Hud;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V",
		ordinal = 0))
	private boolean skyvisuals$pumpkin(Hud self, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
		return !SkyVisualsClient.cfg().camera.hidePumpkin;
	}

	/** Target: private {@code extractCameraOverlays}, local {@code portalIntensity}: no purple portal overlay when hidden. */
	@ModifyVariable(method = "extractCameraOverlays", at = @At("STORE"), name = "portalIntensity")
	private float skyvisuals$portalOverlay(float intensity) {
		return SkyVisualsClient.cfg().camera.hidePortalSwirl ? 0.0F : intensity;
	}

	/** Target: private {@code extractCameraOverlays}, local {@code nauseaIntensity}: no nausea overlay when hidden. */
	@ModifyVariable(method = "extractCameraOverlays", at = @At("STORE"), name = "nauseaIntensity")
	private float skyvisuals$nauseaOverlay(float intensity) {
		return SkyVisualsClient.cfg().camera.hideNausea ? 0.0F : intensity;
	}
}
