package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.skyblock.SlayerHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.GameType;

/**
 * Hooks the HUD through Fabric API's {@link HudElementRegistry} (no mixins). Each vanilla element is wrapped: the
 * original runs unless a custom style is selected, so the default stays exactly vanilla. Every element is drawn
 * shifted by its HUD editor offset (none by default).
 */
public final class HudIntegration {
	private HudIntegration() {}

	public static void register() {
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, vanilla -> (graphics, delta) -> HudLayout.HOTBAR.drawShifted(graphics, () -> {
			Minecraft mc = Minecraft.getInstance();
			boolean spectator = mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SPECTATOR;
			if (SkyVisualsClient.cfg().hud.hotbarStyle == SkyVisualsConfig.HotbarStyle.VANILLA || spectator) {
				vanilla.extractRenderState(graphics, delta);
			} else {
				HotbarRenderer.render(graphics, delta);
			}
		}));
		HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, vanilla -> (graphics, delta) -> HudLayout.HEALTH.drawShifted(graphics, () -> {
			if (SkyVisualsClient.cfg().hud.healthStyle == SkyVisualsConfig.StatStyle.DISABLED) return;
			if (SkyVisualsClient.cfg().hud.healthStyle == SkyVisualsConfig.StatStyle.VANILLA) {
				vanilla.extractRenderState(graphics, delta);
			} else {
				StatRenderer.health(graphics);
			}
		}));
		HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, vanilla -> (graphics, delta) -> HudLayout.FOOD.drawShifted(graphics, () -> {
			if (SkyVisualsClient.cfg().hud.hungerStyle == SkyVisualsConfig.StatStyle.DISABLED) return;
			if (SkyVisualsClient.cfg().hud.hungerStyle == SkyVisualsConfig.StatStyle.VANILLA) {
				vanilla.extractRenderState(graphics, delta);
			} else {
				StatRenderer.food(graphics);
			}
		}));
		HudElementRegistry.replaceElement(VanillaHudElements.HELD_ITEM_TOOLTIP, vanilla -> (graphics, delta) -> HudLayout.HOTBAR.drawShifted(graphics, () -> {
			SkyVisualsConfig cfg = SkyVisualsClient.cfg();
			if (cfg.hud.hotbarStyle != SkyVisualsConfig.HotbarStyle.VANILLA && cfg.animations.namePopup) {
				HotbarAnimations.renderPopup(graphics, delta);
			} else {
				vanilla.extractRenderState(graphics, delta);
			}
		}));
		HudElementRegistry.replaceElement(VanillaHudElements.OVERLAY_MESSAGE, vanilla -> (graphics, delta) -> HudLayout.ACTION_BAR.drawShifted(graphics, () -> {
			if (!SkyVisualsClient.cfg().hud.themedActionBar || !TitleRenderer.actionBar(graphics, delta)) vanilla.extractRenderState(graphics, delta);
		}));
		HudElementRegistry.replaceElement(VanillaHudElements.TITLE_AND_SUBTITLE, vanilla -> (graphics, delta) -> HudLayout.TITLE.drawShifted(graphics, () -> {
			if (!SkyVisualsClient.cfg().hud.themedTitles || !TitleRenderer.title(graphics, delta)) vanilla.extractRenderState(graphics, delta);
		}));
		shift(VanillaHudElements.ARMOR_BAR, HudLayout.ARMOR);
		shift(VanillaHudElements.AIR_BAR, HudLayout.AIR);
		shift(VanillaHudElements.INFO_BAR, HudLayout.EXPERIENCE);
		shift(VanillaHudElements.EXPERIENCE_LEVEL, HudLayout.EXPERIENCE);
		shift(VanillaHudElements.MOB_EFFECTS, HudLayout.EFFECTS);
		shift(VanillaHudElements.SCOREBOARD, HudLayout.SCOREBOARD);
		shift(VanillaHudElements.BOSS_BAR, HudLayout.BOSS_BAR);
		HudElementRegistry.addLast(SkyVisualsClient.id("low_health"), (g, d) -> LowHealthWarning.render(g));
		HudElementRegistry.addLast(SkyVisualsClient.id("slayer_tracker"), (g, d) -> HudLayout.SLAYER.drawShifted(g, () -> SlayerHelper.render(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("caseoh"), (g, d) -> HudLayout.CASEOH.drawShifted(g, () -> CaseohOverlay.render(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("now_playing"), (g, d) -> HudLayout.NOW_PLAYING.drawShifted(g, () -> NowPlayingWidget.render(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("perf_graph"), (g, d) -> HudLayout.PERF_GRAPH.drawShifted(g, () -> PerfGraph.render(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("party_dashboard"), (g, d) -> HudLayout.PARTY.drawShifted(g, () -> DungeonHud.party(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("session_stats"), (g, d) -> HudLayout.SESSION.drawShifted(g, () -> DungeonHud.session(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("dungeon_score"), (g, d) -> HudLayout.DUNGEON_SCORE.drawShifted(g, () -> DungeonHud.score(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("terminals"), (g, d) -> HudLayout.TERMINALS.drawShifted(g, () -> DungeonHud.terminals(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("dragons"), (g, d) -> HudLayout.DRAGONS.drawShifted(g, () -> DungeonHud.dragons(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("notifications"), (g, d) -> HudLayout.NOTIFICATIONS.drawShifted(g, () -> Notifications.render(g)));
		HudElementRegistry.addLast(SkyVisualsClient.id("slayer_health"), (g, d) -> HudLayout.SLAYER_HEALTH.drawShifted(g, () -> SlayerHealthHud.render(g)));
		for (int i = 0; i < HudSprites.SLOTS; i++) {
			int slot = i;
			HudElementRegistry.addLast(SkyVisualsClient.id("sprite_" + (i + 1)), (g, d) -> HudLayout.sprite(slot).drawShifted(g, () -> HudSprites.render(g, slot)));
		}
		HudElementRegistry.addLast(SkyVisualsClient.id("downtime_banner"), dev.skyvisuals.commands.PartyCommands::render);
	}

	private static void shift(Identifier id, HudLayout element) {
		HudElementRegistry.replaceElement(id, vanilla -> (HudElement) (graphics, delta) ->
			element.drawShifted(graphics, () -> vanilla.extractRenderState(graphics, delta)));
	}
}
