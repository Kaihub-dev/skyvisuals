package dev.skyvisuals;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyvisuals.anim.SwingTracker;
import dev.skyvisuals.commands.PartyCommands;
import dev.skyvisuals.commands.CommandKeys;
import dev.skyvisuals.render.Draw;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.hud.HudIntegration;
import dev.skyvisuals.hud.InfoStats;
import dev.skyvisuals.render.SkyVisualsPipelines;
import dev.skyvisuals.settings.SettingsRegistry;
import dev.skyvisuals.ui.SettingsScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SkyVisualsClient implements ClientModInitializer {
	public static final String MOD_ID = "skyvisuals";
	/** Client commands that open the settings: /visuals, its aliases /sv and /skyvisuals, and the older /visual. */
	public static final java.util.List<String> SETTINGS_COMMANDS = java.util.List.of("visuals", "sv", "skyvisuals", "visual");
	public static final Logger LOGGER = LoggerFactory.getLogger("Sky Visuals");

	private static ConfigManager configManager;
	private static SettingsRegistry settings;
	private static KeyMapping openSettingsKey;
	/** Set by /visuals (and its aliases). The chat screen the command was typed in closes after it runs, so the menu opens on the next tick. */
	private static boolean openSettingsNextTick;
	private static KeyMapping hudEditorKey;
	private static KeyMapping screenshotsKey;

	public static SkyVisualsConfig cfg() {
		return configManager.get();
	}

	public static ConfigManager configManager() {
		return configManager;
	}

	public static SettingsRegistry settings() {
		return settings;
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public static String version() {
		return FabricLoader.getInstance().getModContainer(MOD_ID)
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");
	}

	@Override
	public void onInitializeClient() {
		Path configDir = FabricLoader.getInstance().getConfigDir();
		configManager = new ConfigManager(configDir.resolve("skyvisuals.json"), configDir.resolve("skyvisuals"));
		configManager.load();
		settings = new SettingsRegistry(configManager.assetDir());
		createAssetFolders(configManager.assetDir());

		SkyVisualsPipelines.register();
		HudIntegration.register();
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
				@SuppressWarnings("unchecked")
				var parent = (net.minecraft.client.renderer.entity.RenderLayerParent<net.minecraft.client.renderer.entity.state.AvatarRenderState, net.minecraft.client.model.player.PlayerModel>) (Object) avatar;
				helper.register(new dev.skyvisuals.cosmetics.CosmeticsLayer(parent));
			}
		});
		Draw.applyTheme(configManager.get().theme);
		CommandKeys.register();
		KeyMapping.Category inventoryKeys = dev.skyvisuals.inventory.SlotLocks.register();
		dev.skyvisuals.inventory.ItemRenames.register(inventoryKeys);
		dev.skyvisuals.inventory.TooltipCopy.register(inventoryKeys);
		dev.skyvisuals.world.DungeonEsp.register();
		dev.skyvisuals.world.BossHelpers.register();
		dev.skyvisuals.world.DianaHelper.register();
		dev.skyvisuals.view.ViewKeys.register();
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> Guard.run("party commands", () -> PartyCommands.onGameMessage(message, overlay)));
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.MODIFY_CHAT.register(dev.skyvisuals.chat.Emotes::onChat);
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.MODIFY_COMMAND.register(dev.skyvisuals.chat.Emotes::onCommand);
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			Guard.run("chat tabs", () -> dev.skyvisuals.chat.ChatTabs.onMessage(message));
			Guard.run("session messages", () -> dev.skyvisuals.skyblock.SkySession.onChat(message));
			Guard.run("slayer tracker", () -> dev.skyvisuals.skyblock.SlayerHelper.onChat(message));
			Guard.run("party finder stats", () -> dev.skyvisuals.skyblock.PartyFinderStats.onChat(message));
			Guard.run("necron notice", () -> dev.skyvisuals.world.NecronNotice.onChat(message));
			Guard.run("terminal tracker", () -> dev.skyvisuals.skyblock.Terminals.onChat(message));
			Guard.run("puzzle solvers", () -> dev.skyvisuals.world.PuzzleSolvers.onChat(message));
			Guard.run("diana helper", () -> dev.skyvisuals.world.DianaHelper.onChat(message));
			Guard.run("notifications", () -> dev.skyvisuals.hud.Notifications.onChat(message));
		});
		// Chat only: the action bar is read in HudMixin.setOverlayMessage, which every action bar passes through.
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) Guard.run("ability cooldowns", () -> dev.skyvisuals.skyblock.AbilityCooldowns.onMessage(message, false));
		});
		dev.skyvisuals.world.WorldOverlays.register();
		net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> Guard.run("block break sound", dev.skyvisuals.combat.CustomSounds::onBlockBroken));
		// Hit feedback reacts to the attack the game already made on the client; it never changes or cancels it.
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide()) Guard.run("hit sound", () -> dev.skyvisuals.combat.CustomSounds.onHit(entity));
			if (level.isClientSide()) Guard.run("hit effects", () -> dev.skyvisuals.combat.HitEffects.onAttack(entity));
			return net.minecraft.world.InteractionResult.PASS;
		});
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
			dev.skyvisuals.combat.HitEffects.applyHitColor();
			dev.skyvisuals.update.Updater.resumePending();
			dev.skyvisuals.update.Updater.checkOnStartup();
		});
		// Some servers send party chat as player chat; listen there too.
		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, timestamp) -> Guard.run("party commands", () -> PartyCommands.onGameMessage(message, false)));

		KeyMapping.Category category = KeyMapping.Category.register(id("main"));
		dev.skyvisuals.hud.Notifications.register(category);
		openSettingsKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.skyvisuals.open_settings", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
		hudEditorKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.skyvisuals.hud_editor", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
		screenshotsKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.skyvisuals.screenshots", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
			for (String name : SETTINGS_COMMANDS) {
				dispatcher.register(ClientCommands.literal(name).executes(c -> {
					openSettingsNextTick = true;
					return 1;
				}));
			}
			dev.skyvisuals.commands.CataCalc.register(dispatcher);
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			SwingTracker.tick(mc);
			dev.skyvisuals.cosmetics.Cosmetics.tick(mc);
			dev.skyvisuals.combat.CustomSounds.tick(mc);
			InfoStats.tick(mc);
			Guard.run("discord presence", () -> dev.skyvisuals.discord.DiscordPresence.tick(mc));
			Guard.run("spotify watcher", dev.skyvisuals.music.SpotifyWatcher::tick);
			Guard.run("perf graph", () -> dev.skyvisuals.hud.PerfGraph.tick(mc));
			Guard.run("SkyBlock session", () -> dev.skyvisuals.skyblock.SkySession.tick(mc));
			Guard.run("dungeon score", () -> dev.skyvisuals.skyblock.DungeonScore.tick(mc));
			Guard.run("terminal tracker", () -> dev.skyvisuals.skyblock.Terminals.tick(mc));
			Guard.run("dungeon esp", () -> dev.skyvisuals.world.DungeonEsp.tick(mc));
			Guard.run("puzzle solvers", () -> dev.skyvisuals.world.PuzzleSolvers.tick(mc));
			Guard.run("diana helper", () -> dev.skyvisuals.world.DianaHelper.tick(mc));
			Guard.run("boss helpers", () -> dev.skyvisuals.world.BossHelpers.tick(mc));
			Guard.run("companions", () -> dev.skyvisuals.cosmetics.Companions.tick(mc));
			Guard.run("area tweaks", () -> dev.skyvisuals.perf.AreaTweaks.tick(mc));
			Guard.run("auto close chests", () -> dev.skyvisuals.skyblock.AutoCloseChests.tick(mc));
			CommandKeys.tick(mc);
			dev.skyvisuals.view.ViewKeys.tick(mc);
			dev.skyvisuals.render.FontQuality.tick(mc);
			dev.skyvisuals.combat.HitEffects.tick(mc);
			Guard.run("slayer helpers", () -> dev.skyvisuals.skyblock.SlayerHelper.tick(mc));
			dev.skyvisuals.skyblock.PartyFinderStats.tick(mc);
			dev.skyvisuals.world.ParticleLimiter.tick();
			while (screenshotsKey.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new dev.skyvisuals.ui.ScreenshotScreen(null));
			}
			while (hudEditorKey.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new dev.skyvisuals.ui.HudEditorScreen(null));
			}
			while (openSettingsKey.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new SettingsScreen(null));
			}
			if (openSettingsNextTick) {
				openSettingsNextTick = false;
				mc.gui.setScreen(new SettingsScreen(null));
			}
		});

		// Dev aid: -Dskyvisuals.mixinAudit=true loads every mixin target at startup so a bad target fails fast.
		if (Boolean.getBoolean("skyvisuals.mixinAudit")) {
			ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
				MixinEnvironment.getCurrentEnvironment().audit();
				LOGGER.info("Mixin audit finished without errors");
				if (Boolean.getBoolean("skyvisuals.exitAfterAudit")) mc.stop();
			});
		}
		LOGGER.info("Sky Visuals {} initialized (config: {})", version(), configManager.file());
	}

	private static void createAssetFolders(Path assetDir) {
		try {
			Files.createDirectories(assetDir.resolve("fonts"));
			Files.createDirectories(assetDir.resolve("skyboxes/frames"));
			Files.createDirectories(assetDir.resolve("sprites"));
			Files.createDirectories(assetDir.resolve("cosmetics"));
			Path readme = assetDir.resolve("README.txt");
			if (!Files.exists(readme)) {
				Files.writeString(readme, """
					Sky Visuals user files
					----------------------
					fonts/      put a .ttf here and set Chat > Font = Custom, Custom font file = fonts/<name>.ttf
					skyboxes/   equirectangular (2:1) .png panoramas, e.g. skyboxes/panorama.png
					skyboxes/frames/  numbered .png frames (frame_000.png, frame_001.png, ...) for Frame Sequence mode
					All paths in the settings are relative to this folder.
					""");
			}
		} catch (IOException e) {
			LOGGER.warn("Could not create {}", assetDir, e);
		}
	}
}
