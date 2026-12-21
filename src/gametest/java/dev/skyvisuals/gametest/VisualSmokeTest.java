package dev.skyvisuals.gametest;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.settings.Category;
import dev.skyvisuals.settings.StylePreset;
import dev.skyvisuals.ui.LiveApply;
import dev.skyvisuals.ui.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Launches the real client, drives every feature and saves screenshots for manual review
 * (build/run/clientGameTest/screenshots). It checks that nothing crashes; the images show what each feature looks like.
 */
public class VisualSmokeTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		ctx.waitTicks(2);
		edit(ctx, cfg -> SkyVisualsClient.settings().resetAll(cfg));
		for (dev.skyvisuals.settings.Tab t : dev.skyvisuals.settings.Tab.values()) {
			ctx.setScreen(() -> new SettingsScreen(null, t.sections.getFirst()));
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "settings_title_" + t.name().toLowerCase(Locale.ROOT));
		}
		edit(ctx, cfg -> cfg.theme.custom = true);
		ctx.setScreen(() -> new SettingsScreen(null, Category.THEME));
		ctx.waitTicks(6);
		shot(ctx, "custom_theme");
		edit(ctx, cfg -> cfg.dungeons.partyDashboard = true);
		ctx.setScreen(() -> new SettingsScreen(null, Category.DUNGEONS));
		ctx.waitTicks(6);
		shot(ctx, "party_preview");
		edit(ctx, cfg -> cfg.skyblock.sessionTracker = true);
		ctx.setScreen(() -> new SettingsScreen(null, Category.SKYBLOCK));
		ctx.waitTicks(4);
		tab(ctx, FIRST_CONTROL + 2);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTick();
		ctx.getInput().typeChars("-250.5");
		ctx.waitTicks(2);
		shot(ctx, "transfer_dialog");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTick();
		check(ctx.computeOnClient(mc -> dev.skyvisuals.skyblock.SkySession.stats().net() == -2505),
			"manual transfer entered through settings adjusts profit");
		ctx.runOnClient(mc -> dev.skyvisuals.skyblock.SkySession.reset());
		edit(ctx, cfg -> cfg.animations.inventoryOpen = true);
		ctx.setScreen(() -> new SettingsScreen(null, Category.ANIMATIONS));
		ctx.waitTicks(8);
		shot(ctx, "opening_preview");
		edit(ctx, cfg -> SkyVisualsClient.settings().resetAll(cfg));

		// The theme gallery and a dropdown longer than one page must work without a mouse.
		ctx.setScreen(() -> new SettingsScreen(null, Category.THEME));
		ctx.waitTicks(2);
		tab(ctx, FIRST_CONTROL);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		ctx.waitTick();
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().theme.name.equals("NIGHT")), "Right selects the Night landscape");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
		ctx.waitTick();
		ctx.setScreen(() -> new SettingsScreen(null, Category.COSMETICS));
		ctx.waitTicks(2);
		tab(ctx, FIRST_CONTROL + 6);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTick();
		ctx.getInput().pressKey(GLFW.GLFW_KEY_UP);
		ctx.waitTick();
		shot(ctx, "settings_buddy_dropdown");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTick();
		check(ctx.computeOnClient(mc -> {
			var choices = ((dev.skyvisuals.settings.Setting.Choice) SkyVisualsClient.settings().byId("cosmetics.shoulder")).options();
			return SkyVisualsClient.cfg().cosmetics.shoulder.equals(choices.getLast());
		}), "Up wraps to the last buddy beyond the first dropdown page");
		edit(ctx, cfg -> SkyVisualsClient.settings().resetAll(cfg));

		// Check compact navigation and the enlarged preview at high GUI scale.
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
		});
		ctx.setScreen(() -> new SettingsScreen(null, Category.THEME));
		ctx.waitTicks(6);
		shot(ctx, "settings_compact");
		int guiScale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		int width = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth());
		int height = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		ctx.getInput().setCursorPos((width - 51) * guiScale, (height - 26) * guiScale);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
		shot(ctx, "settings_expanded");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		ctx.waitTicks(1);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof SettingsScreen), "Escape returns from the expanded preview");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});

		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("time set 12500");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("give @p minecraft:diamond_sword");
			world.getServer().runCommand("give @p minecraft:cooked_beef 12");
			world.getServer().runCommand("give @p minecraft:oak_planks 64");
			ctx.getInput().lookAt(-90f, -10f);
			ctx.waitTicks(20);
			VisualSmokeTest.shot(ctx, "world_01_vanilla_defaults");

			edit(ctx, cfg -> {
				cfg.world.selfScale = .5F;
				cfg.world.playerScale = .35F;
				cfg.world.slayerBossScale = 1.5F;
			});
			check(ctx.computeOnClient(mc -> {
				var other = new net.minecraft.client.player.RemotePlayer(mc.level,
					new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestPlayer"));
				var mob = new net.minecraft.world.entity.monster.EnderMan(net.minecraft.world.entity.EntityTypes.ENDERMAN, mc.level);
				other.setId(900001);
				mob.setId(900002);
				var renderer = mc.getEntityRenderDispatcher();
				java.util.function.ToDoubleFunction<net.minecraft.world.entity.LivingEntity> scale = e ->
					((net.minecraft.client.renderer.entity.state.LivingEntityRenderState) renderer.getRenderer(e).createRenderState(e, 0)).scale;
				if (scale.applyAsDouble(mob) != 1F) return false;
				mob.setCustomName(Component.literal("Voidgloom Seraph IV"));
				return scale.applyAsDouble(mc.player) == .5F && scale.applyAsDouble(other) == .35F
					&& scale.applyAsDouble(mob) == 1.5F && mob.getScale() == 1F && mc.player.getScale() == 1F;
			}), "independent player and boss scales preserve regular Endermen and entity physics");
			check(ctx.computeOnClient(mc -> {
				var level = mc.level;
				var pos = mc.player.position().add(3, 0, 0);
				var tag = new net.minecraft.world.entity.decoration.ArmorStand(level, pos.x, pos.y + 2.9, pos.z);
				tag.setCustomName(Component.literal("Voidgloom Seraph IV"));
				var boss = new net.minecraft.world.entity.monster.EnderMan(net.minecraft.world.entity.EntityTypes.ENDERMAN, level);
				var nearby = new net.minecraft.world.entity.monster.EnderMan(net.minecraft.world.entity.EntityTypes.ENDERMAN, level);
				boss.setPos(pos);
				nearby.setPos(pos.add(.8, 0, 0));
				var entities = java.util.List.of(tag, boss, nearby);
				try {
					for (int i = 0; i < entities.size(); i++) {
						entities.get(i).setId(900003 + i);
						level.addEntity(entities.get(i));
					}
					for (int i = 0; i < 4; i++) dev.skyvisuals.skyblock.SlayerHelper.tick(mc);
					return dev.skyvisuals.skyblock.SlayerEncounter.isBoss(boss)
						&& !dev.skyvisuals.skyblock.SlayerEncounter.isBoss(nearby);
				} finally {
					for (var e : entities) level.removeEntity(e.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
				}
			}), "a separate Voidgloom label matches only the nearest Enderman");
			SlayerChecks.run(ctx, world);
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(5);
			shot(ctx, "small_player");
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			edit(ctx, cfg -> {
				cfg.world.selfScale = cfg.world.playerScale = cfg.world.slayerBossScale = 1;
				StylePreset.apply(cfg);
			});
			ctx.runOnClient(mc -> {
				mc.gui.hud.getChat().addClientSystemMessage(Component.literal("<Steve> hello there!"));
				mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Party > Alex: ready?"));
				mc.gui.hud.getChat().addClientSystemMessage(Component.literal("From Notch: nice sky"));
			});
			ctx.waitTicks(10);
			VisualSmokeTest.shot(ctx, "world_02_style_preset");

			ctx.setScreen(() -> new ChatScreen("", false));
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "world_03_chat_open");
			ctx.setScreen(() -> null);

			edit(ctx, cfg -> {
				cfg.hud.healthStyle = SkyVisualsConfig.StatStyle.BAR;
				cfg.hud.hungerStyle = SkyVisualsConfig.StatStyle.NUMERIC;
				cfg.hud.showSlotNumbers = true;
				cfg.itemAnimation.itemScale = 1.6F;
				cfg.itemAnimation.itemOffsetX = -0.15F;
			});
			world.getServer().runCommand("gamemode survival @p");
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "world_04_hud_bars_item_scaled");
			world.getServer().runCommand("gamemode creative @p");

			Path panorama = SkyVisualsClient.configManager().assetDir().resolve("skyboxes/test_panorama.png");
			writeTestPanorama(panorama);
			edit(ctx, cfg -> {
				cfg.skybox.mode = SkyVisualsConfig.SkyboxMode.STATIC;
				cfg.skybox.staticImagePath = "skyboxes/test_panorama.png";
				cfg.skybox.drawSunMoonStars = false;
			});
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "world_05_sky_static");
			ctx.getInput().lookAt(-90f, -90f);
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "world_06_sky_static_straight_up");

			edit(ctx, cfg -> {
				cfg.skybox.staticImagePath = "skyboxes/missing.png";
			});
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "world_07_sky_missing_falls_back");

			edit(ctx, cfg -> {
				cfg.skybox.mode = SkyVisualsConfig.SkyboxMode.PRESET;
				cfg.skybox.drawSunMoonStars = true;
			});
			ctx.getInput().lookAt(-90f, -20f);
			for (SkyVisualsConfig.SkyPreset preset : SkyVisualsConfig.SkyPreset.values()) {
				edit(ctx, cfg -> cfg.skybox.preset = preset);
				ctx.waitTicks(3);
				VisualSmokeTest.shot(ctx, "world_08_sky_preset_" + preset.name().toLowerCase(Locale.ROOT));
			}
			edit(ctx, cfg -> cfg.skybox.preset = SkyVisualsConfig.SkyPreset.SUNSET_CLOUDS);
			ctx.getInput().lookAt(90f, -20f);
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "world_09_sky_sunset_away_from_sun");

			edit(ctx, cfg -> {
				cfg.motionBlur.enabled = true;
				cfg.motionBlur.strength = 0.9F;
				cfg.motionBlur.samples = 12;
			});
			for (int i = 0; i < 12; i++) {
				ctx.getInput().lookAt(-90f + i * 6f, -10f);
				ctx.waitTick();
			}
			VisualSmokeTest.shot(ctx, "world_10_motion_blur_turning");
			String blurState = ctx.computeOnClient(mc -> "paused=" + mc.isPaused() + " screen=" + mc.gui.screen()
				+ " blendedFrames=" + dev.skyvisuals.blur.MotionBlurRenderer.blendedFrames);
			System.out.println("[skyvisuals-gametest] motion blur: " + blurState);

			ctx.setScreen(() -> new SettingsScreen(null, Category.HUD));
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "world_11_settings_ingame_hud");
			ctx.setScreen(() -> new SettingsScreen(null, Category.SKYBOX));
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "world_12_settings_ingame_skybox");
			ctx.setScreen(() -> null);

			edit(ctx, cfg -> SkyVisualsClient.settings().resetAll(cfg));
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "world_13_reset_all_back_to_vanilla");

			try {
				interaction(ctx);
				NewFeatureChecks.run(ctx, world);
				ExtraFeatureChecks.run(ctx, world);
				RelicSignChecks.run(ctx, world);
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}
		ExtraFeatureChecks.mainMenu(ctx);
	}

	/** Keyboard and mouse checks on the settings screen. Throws (fails the run) if a control does not respond. */
	private static void interaction(ClientGameTestContext ctx) throws java.io.IOException {
		// Focus order: search, the tabs, then the opened section's controls.
		ctx.setScreen(() -> new SettingsScreen(null, Category.MOTION_BLUR));
		ctx.waitTicks(2);
		tab(ctx, FIRST_CONTROL);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
		ctx.waitTicks(1);
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().motionBlur.enabled), "Space toggles the focused switch");
		tab(ctx, 1);
		float before = ctx.computeOnClient(mc -> SkyVisualsClient.cfg().motionBlur.strength);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		ctx.waitTicks(1);
		float after = ctx.computeOnClient(mc -> SkyVisualsClient.cfg().motionBlur.strength);
		check(after > before, "Right arrow raises the focused slider (" + before + " -> " + after + ")");
		VisualSmokeTest.shot(ctx, "ui_01_keyboard_focus");

		// Unsaved changes: the close button asks before closing.
		double scale = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		int gw = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth());
		int gh = ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		int pw = Math.min(gw - 20, 744);
		int ph = Math.min(gh - 20, 430);
		int px = (gw - pw) / 2;
		int py = (gh - ph) / 2;
		ctx.getInput().setCursorPos((px + pw - 19) * scale, (py + 19) * scale);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "ui_02_unsaved_changes_dialog");
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof SettingsScreen), "close with unsaved changes keeps the screen open");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		ctx.waitTicks(1);

		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof SettingsScreen), "Escape dismisses only the unsaved changes dialog");

		// Escape saves and closes.
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "Escape closes the settings screen");
		String saved = ctx.computeOnClient(mc -> Files.readString(SkyVisualsClient.configManager().file()));
		check(saved.contains("\"enabled\": true"), "Escape wrote the change to skyvisuals.json");

		// Open under the stationary cursor. It must not move keyboard focus to the last row.
		ctx.setScreen(() -> new SettingsScreen(null, Category.HUD));
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos((gw / 2.0) * scale, (gh / 2.0) * scale);
		tab(ctx, FIRST_CONTROL + 1); // after the "Edit layout" button
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTicks(1);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		ctx.waitTicks(1);
		VisualSmokeTest.shot(ctx, "ui_03_dropdown_open");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTicks(1);
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().hud.hotbarStyle == SkyVisualsConfig.HotbarStyle.ROUNDED),
			"dropdown picks the next option with Down + Enter");

		// Color picker: focus "Hotbar background" (7th control now that custom-style rows are visible).
		tab(ctx, 5);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "ui_04_color_picker");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		ctx.waitTicks(1);

		// Search across categories.
		ctx.setScreen(() -> new SettingsScreen(null, Category.ITEM_ANIMATION));
		ctx.waitTicks(2);
		tab(ctx, 1);
		ctx.getInput().typeChars("opacity");
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "ui_05_search_opacity");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			SkyVisualsClient.settings().resetAll(SkyVisualsClient.cfg());
			SkyVisualsClient.configManager().save();
		});
	}

	/** Tab presses from nothing focused to the first control: search field, each tab, then the control. */
	static final int FIRST_CONTROL = 2 + dev.skyvisuals.settings.Tab.values().length;

	static void tab(ClientGameTestContext ctx, int times) {
		for (int i = 0; i < times; i++) {
			ctx.getInput().pressKey(GLFW.GLFW_KEY_TAB);
			ctx.waitTicks(1);
		}
	}

	/**
	 * Takes a screenshot. With Sodium loaded (the compatibility run) it presses F2 instead: the test framework renders
	 * its screenshot frame outside the normal game loop, which Sodium does not allow.
	 */
	static void shot(ClientGameTestContext ctx, String name) {
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium")) {
			// The game's own screenshot key works with Sodium (taken in the normal frame); files are named by time.
			System.out.println("[skyvisuals-gametest] F2 screenshot: " + name);
			ctx.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_F2);
			ctx.waitTicks(2);
			return;
		}
		ctx.takeScreenshot(name);
	}

	static void check(boolean condition, String what) {
		if (!condition) throw new AssertionError("UI check failed: " + what);
		System.out.println("[skyvisuals-gametest] ok: " + what);
	}

	static void edit(ClientGameTestContext ctx, Consumer<SkyVisualsConfig> change) {
		ctx.runOnClient(mc -> {
			change.accept(SkyVisualsClient.cfg());
			SkyVisualsClient.cfg().sanitize();
			LiveApply.applyAll();
		});
	}

	/** A 2:1 test panorama: sky gradient, a red marker at u=0, and a lat/long grid to check the projection. */
	private static void writeTestPanorama(Path file) {
		try {
			Files.createDirectories(file.getParent());
			int w = 1024, h = 512;
			try (NativeImage img = new NativeImage(w, h, false)) {
				for (int y = 0; y < h; y++) {
					float t = y / (float) h;
					int r = (int) (40 + 150 * t), g = (int) (90 + 120 * t), b = (int) (200 + 40 * (1 - t));
					for (int x = 0; x < w; x++) {
						int c = 0xFF000000 | r << 16 | g << 8 | b;
						if (x % 64 == 0 || y % 64 == 0) c = 0xFFFFFFFF;
						if (x < 24) c = 0xFFE03030;
						img.setPixel(x, y, c);
					}
				}
				img.writeToFile(file);
			}
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}
}
