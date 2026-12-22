package dev.skyvisuals.gametest;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.combat.HitEffects;
import dev.skyvisuals.commands.CommandKeys;
import dev.skyvisuals.commands.CommandSender;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.hud.HudLayout;
import dev.skyvisuals.settings.SwingPresets;
import dev.skyvisuals.skyblock.PartyFinderStats;
import dev.skyvisuals.skyblock.SlayerHelper;
import dev.skyvisuals.sky.SkyboxRenderer;
import dev.skyvisuals.ui.HudEditorScreen;
import dev.skyvisuals.ui.MainMenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.List;

import static dev.skyvisuals.gametest.VisualSmokeTest.check;
import static dev.skyvisuals.gametest.VisualSmokeTest.edit;

/** Checks for the third feature round: combat, HUD editor, titles, chat extras, world visuals, SkyBlock helpers. */
final class ExtraFeatureChecks {
	private ExtraFeatureChecks() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.setScreen(() -> null);
		world.getServer().runCommand("time set 6000");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("gamemode creative @p");
		swingPresets(ctx);
		combat(ctx, world);
		hudLayout(ctx);
		titles(ctx, world);
		chat(ctx, world);
		worldVisuals(ctx, world);
		skyblock(ctx, world);
		skyGrid(ctx, world);
		caseoh(ctx);
		try {
			nowPlaying(ctx);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		roundFour(ctx, world);
		roundFive(ctx, world);
		roundSix(ctx, world);
		fireworksWithLimiter(ctx, world);
		slotLocks(ctx, world);
		dungeonBatch(ctx);
		extrasBatch(ctx, world);
		utilityBatch(ctx, world);
		edit(ctx, cfg -> SkyVisualsClient.settings().resetAll(cfg));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_99_reset_to_vanilla");
	}

	private static void swingPresets(ClientGameTestContext ctx) {
		edit(ctx, cfg -> ((dev.skyvisuals.settings.Setting.Choice) SkyVisualsClient.settings().byId("itemAnimation.preset")).set(cfg, "OLD_1_7"));
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().itemAnimation.blockhit), "the Old 1.7 preset turns on the blockhit look");
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(15);
		VisualSmokeTest.shot(ctx, "extra_00_sword_idle");
		ctx.getInput().holdKey(o -> o.keyUse);
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "extra_01_blockhit_pose");
		ctx.getInput().releaseKey(o -> o.keyUse);
		edit(ctx, cfg -> SwingPresets.VANILLA.applyTo(cfg));
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().itemAnimation.isVanilla()), "the Vanilla preset restores vanilla values");
		// Slow swings so the screenshots catch them half way: the full arm swing, then the minimal (tip-only) swing.
		edit(ctx, cfg -> cfg.itemAnimation.swingSpeedMultiplier = 0.25F);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "extra_01b_full_swing_mid");
		ctx.waitTicks(20);
		edit(ctx, cfg -> SwingPresets.CLEAN.applyTo(cfg));
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().itemAnimation.minimalSwing), "the Clean preset turns on the minimal swing");
		edit(ctx, cfg -> cfg.itemAnimation.swingSpeedMultiplier = 0.25F);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "extra_01c_minimal_swing_mid");
		ctx.waitTicks(20);
		edit(ctx, cfg -> SwingPresets.VANILLA.applyTo(cfg));
	}

	private static void combat(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.combat.hitColorEnabled = true;
			cfg.combat.hitColor = 0xB0FF00FF;
			cfg.combat.hitParticles = true;
			cfg.combat.damageNumbers = true;
		});
		world.getServer().runCommand("kill @e[type=!player]");
		ctx.getInput().lookAt(-90f, 28f);
		// The test world is peaceful (hostile mobs despawn), so hit a pig two blocks east (yaw -90 looks east).
		world.getServer().runCommand("execute at @p run summon minecraft:pig ~2.2 ~ ~ {NoAI:1b,Health:10f,Rotation:[90f,0f]}");
		ctx.waitTicks(10);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_02_hit_color_particles_number");
		check(ctx.computeOnClient(mc -> HitEffects.activeNumbers() > 0), "hitting a mob shows a damage number");
		world.getServer().runCommand("kill @e[type=pig]");
		edit(ctx, cfg -> cfg.combat = new SkyVisualsConfig.Combat());
	}

	private static void hudLayout(ClientGameTestContext ctx) {
		edit(ctx, cfg -> {
			cfg.hud.healthStyle = SkyVisualsConfig.StatStyle.VANILLA;
			cfg.hud.hungerStyle = SkyVisualsConfig.StatStyle.VANILLA;
		});
		ctx.setScreen(() -> new HudEditorScreen(null));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_03_hud_editor");
		int[] gui = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale()});
		int[] hotbar = HudLayout.HOTBAR.base(gui[0], gui[1]);
		int sx = (hotbar[0] + 20) * gui[2];
		int sy = (hotbar[1] + 11) * gui[2];
		ctx.getInput().setCursorPos(sx, sy);
		ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
		ctx.getInput().moveCursor(-60 * gui[2], -40 * gui[2]);
		ctx.waitTicks(1);
		ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		int[] off = ctx.computeOnClient(mc -> new int[] {HudLayout.HOTBAR.offsetX(), HudLayout.HOTBAR.offsetY()});
		check(off[0] == -60 && off[1] == -40, "dragging the hotbar box moves it (offset " + off[0] + "," + off[1] + ")");
		VisualSmokeTest.shot(ctx, "extra_04_hud_editor_dragged");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_05_hud_moved_ingame");
		String saved = ctx.computeOnClient(mc -> {
			try {
				return java.nio.file.Files.readString(SkyVisualsClient.configManager().file());
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});
		check(saved.contains("\"hotbar\""), "closing the editor saved the layout");
		edit(ctx, cfg -> cfg.hud.layout.clear());
	}

	private static void titles(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.hud.themedTitles = true;
			cfg.hud.themedActionBar = true;
		});
		world.getServer().runCommand("title @a times 5 60 10");
		world.getServer().runCommand("title @a subtitle {\"text\":\"Voidgloom Seraph IV\",\"color\":\"light_purple\"}");
		world.getServer().runCommand("title @a title {\"text\":\"BOSS SPAWNED\",\"color\":\"red\"}");
		world.getServer().runCommand("title @a actionbar {\"text\":\"1500/1500❤   320❈ Defense   600/600✎ Mana\",\"color\":\"red\"}");
		ctx.waitTicks(12);
		VisualSmokeTest.shot(ctx, "extra_06_themed_title_actionbar");
		world.getServer().runCommand("title @a clear");
		world.getServer().runCommand("title @a reset");
		world.getServer().runCommand("title @a times 5 60 10");
		world.getServer().runCommand("title @a title {\"text\":\"The Catacombs - Floor VII has been completed!\",\"color\":\"gold\"}");
		ctx.waitTicks(12);
		VisualSmokeTest.shot(ctx, "extra_06b_long_title_fits");
		world.getServer().runCommand("title @a clear");

		for (String alias : dev.skyvisuals.SkyVisualsClient.SETTINGS_COMMANDS) {
			String command = "/" + alias;
			ctx.setScreen(() -> new ChatScreen(command, false));
			ctx.waitTick();
			ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof dev.skyvisuals.ui.SettingsScreen), command + " opens settings");
			ctx.setScreen(() -> null);
		}
		// without an API key /calccata explains how to get one and looks nothing up
		edit(ctx, cfg -> cfg.commands.hypixelApiKey = "");
		ctx.setScreen(() -> new ChatScreen("/calccata 30", false));
		ctx.waitTick();
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> lines(mc).stream().anyMatch(l -> l.parent().content().getString().contains("needs your own Hypixel API key"))),
			"/calccata asks for an API key");
	}

	@SuppressWarnings("unchecked")
	private static List<GuiMessage.Line> lines(net.minecraft.client.Minecraft mc) {
		try {
			Field f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("trimmedMessages");
			f.setAccessible(true);
			return (List<GuiMessage.Line>) f.get(mc.gui.hud.getChat());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void chat(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.chat.collapseDuplicates = true;
			cfg.chat.highlightKeywords = true;
			cfg.chat.keywords = "{name}, RNG";
			cfg.chat.copyOnRightClick = true;
		});
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		for (int i = 0; i < 3; i++) world.getServer().runCommand("tellraw @a \"§eYou are now AFK.\"");
		world.getServer().runCommand("tellraw @a \"§dPRAY TO RNGESUS DROP! §5RNG §7is on your side\"");
		ctx.waitTicks(3);
		List<String> texts = ctx.computeOnClient(mc -> lines(mc).stream().map(l -> l.parent().content().getString()).distinct().toList());
		check(texts.size() == 2 && texts.stream().anyMatch(t -> t.contains("(x3)")),
			"three identical lines collapse into one with (x3) (lines: " + texts + ")");
		ctx.setScreen(() -> new ChatScreen("", false));
		ctx.waitTicks(2);
		int[] gui = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale()});
		ctx.getInput().setCursorPos(30 * gui[1], (gui[0] - 44) * gui[1]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_07_chat_collapse_highlight_copy");
		String clip = ctx.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
		check(clip.contains("RNG is on your side"), "right-clicking the newest line copies it (clipboard: " + clip + ")");
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> {
			cfg.chat.collapseDuplicates = false;
			cfg.chat.highlightKeywords = false;
		});
	}

	private static void worldVisuals(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.world.customOutline = true;
			cfg.world.outlineColor = 0xFF55FFFF;
			cfg.world.outlineWidth = 5;
			cfg.world.outlineFill = true;
			cfg.world.customFog = true;
			cfg.world.fogDistance = 0.3F;
			cfg.world.customFogColor = true;
			cfg.world.fogColor = 0xFFE07A50;
		});
		ctx.getInput().lookAt(-90f, 60f);
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_08_outline_fill");
		ctx.getInput().lookAt(-90f, -5f);
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_09_custom_fog");
		edit(ctx, cfg -> cfg.world = new SkyVisualsConfig.World());
		world.getServer().runCommand("weather rain");
		ctx.waitTicks(40);
		VisualSmokeTest.shot(ctx, "extra_10_rain_shown");
		edit(ctx, cfg -> cfg.world.showRain = false);
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_11_rain_hidden");
		world.getServer().runCommand("weather clear");
		edit(ctx, cfg -> {
			cfg.world = new SkyVisualsConfig.World();
			cfg.skybox.enabled = true;
			cfg.skybox.mode = SkyVisualsConfig.SkyboxMode.PRESET;
			cfg.skybox.preset = SkyVisualsConfig.SkyPreset.SUNSET_CLOUDS;
			cfg.skybox.dayNightTransition = true;
			cfg.skybox.nightPreset = SkyVisualsConfig.SkyPreset.AURORA;
		});
		world.getServer().runCommand("time set 13000");
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "extra_12_sky_fading_to_night");
		check(ctx.computeOnClient(mc -> SkyboxRenderer.nightBlend() > 0.2F), "at dusk the sky has started fading to the night preset");
		world.getServer().runCommand("time set 6000");
		edit(ctx, cfg -> cfg.skybox = new SkyVisualsConfig.Skybox());
	}

	private static void skyblock(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.skyblock.etherWarp = true;
			cfg.skyblock.slayerTracker = true;
			cfg.skyblock.beaconHelper = true;
			cfg.skyblock.partyFinderStats = true;
		});
		// Ether warp: an item with SkyBlock's ethermerge data, sneaking, looking at the ground.
		world.getServer().runCommand("item replace entity @p hotbar.0 with minecraft:diamond_shovel[custom_data={id:\"ASPECT_OF_THE_VOID\",ethermerge:1b}]");
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.getInput().lookAt(-90f, 35f);
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_13_ether_warp_target");
		ctx.getInput().releaseKey(o -> o.keyShift);

		// Slayer tracker from chat lines.
		world.getServer().runCommand("tellraw @a \"  §5§lSLAYER QUEST STARTED!\"");
		ctx.waitTicks(5);
		world.getServer().runCommand("tellraw @a \"  §a§lNICE! SLAYER BOSS SLAIN!\"");
		world.getServer().runCommand("tellraw @a \"   §dRNG Meter §f- §d12,345 Stored XP\"");
		world.getServer().runCommand("tellraw @a \"§6§lRARE DROP! §r§9(Summoning Eye) §b(+120% ✯ Magic Find)\"");
		// Beacon helper: a Voidgloom name nearby and a beacon block.
		world.getServer().runCommand("execute at @p run summon minecraft:armor_stand ~6 ~ ~2 {CustomName:\"Voidgloom Seraph IV\",CustomNameVisible:1b,NoGravity:1b}");
		world.getServer().runCommand("execute at @p run setblock ~5 ~ ~-2 minecraft:beacon");
		// Party overlay from party lines.
		world.getServer().runCommand("tellraw @a \"§dParty Finder §f> §bAlice §ejoined the dungeon group! (§bMage Level 32§e)\"");
		world.getServer().runCommand("tellraw @a \"§dParty Finder §f> §bBob §ejoined the dungeon group! (§bTank Level 28§e)\"");
		ctx.getInput().lookAt(-90f, 5f);
		ctx.waitTicks(25);
		VisualSmokeTest.shot(ctx, "extra_14_slayer_beacon_party");
		check(ctx.computeOnClient(mc -> SlayerHelper.TRACKER.kills == 1 && SlayerHelper.TRACKER.rngXp == 12_345
			&& SlayerHelper.TRACKER.drops.containsKey("Summoning Eye")), "the slayer tracker counted the kill, RNG XP and the drop");
		check(ctx.computeOnClient(mc -> SlayerHelper.beaconCount() == 1), "the beacon helper boxes the beacon next to a Voidgloom");
		check(ctx.computeOnClient(mc -> PartyFinderStats.joinsSeen == 2), "party finder stats saw both joins (no API key: one local hint, nothing sent)");
		world.getServer().runCommand("kill @e[type=armor_stand]");
		world.getServer().runCommand("execute at @p run setblock ~5 ~ ~-2 minecraft:air");

		// Shortcut key: one press, one command (J: O opens the Friends screen since 26.2).
		KeyMapping shortcut = CommandKeys.SHORTCUTS.getFirst();
		ctx.runOnClient(mc -> {
			shortcut.setKey(InputConstants.getKey(new net.minecraft.client.input.KeyEvent(GLFW.GLFW_KEY_J, 0, 0)));
			KeyMapping.resetMapping();
		});
		int before = ctx.computeOnClient(mc -> CommandSender.sentCount);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_J);
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> CommandSender.sentCount == before + 1 && CommandSender.lastSent.equals("/wardrobe")),
			"Shortcut 1 sends /wardrobe once");
		ctx.runOnClient(mc -> {
			shortcut.setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
		});
		SlayerHelper.TRACKER.reset();
	}

	/** A labelled 3x2 resource-pack sky image (OptiFine template layout), seen in all six directions. */
	private static void skyGrid(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> {
			int cell = 256;
			java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(cell * 3, cell * 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
			java.awt.Graphics2D g = img.createGraphics();
			String[] names = {"BOTTOM", "TOP", "SOUTH", "WEST", "NORTH", "EAST"};
			int[] colors = {0x00CCCC, 0xFF0000, 0xFF00FF, 0xDDDD00, 0x0000FF, 0x00CC00};
			g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 40));
			for (int i = 0; i < 6; i++) {
				int x = (i % 3) * cell;
				int y = (i / 3) * cell;
				g.setColor(new java.awt.Color(colors[i]));
				g.fillRect(x, y, cell, cell);
				g.setColor(java.awt.Color.WHITE);
				g.drawString(names[i], x + 30, y + cell / 2 + 14);
				g.drawString("^", x + cell / 2 - 8, y + 44);
			}
			// north markers as in the OptiFine template: top edge of BOTTOM, bottom edge of TOP
			g.drawString("N", 128 - 12, 60 + 20);
			g.drawString("N", 256 + 128 - 12, 256 - 30);
			g.dispose();
			try {
				java.nio.file.Path dir = SkyVisualsClient.configManager().assetDir().resolve("skyboxes");
				java.nio.file.Files.createDirectories(dir);
				javax.imageio.ImageIO.write(img, "png", dir.resolve("grid_test.png").toFile());
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});
		edit(ctx, cfg -> {
			cfg.skybox.enabled = true;
			cfg.skybox.mode = SkyVisualsConfig.SkyboxMode.STATIC;
			cfg.skybox.staticImagePath = "skyboxes/grid_test.png";
			cfg.skybox.drawSunMoonStars = false;
		});
		world.getServer().runCommand("execute as @p at @s run tp @s ~ 200 ~");
		ctx.waitTicks(10);
		String[] dirs = {"north", "east", "south", "west"};
		float[] yaws = {180f, -90f, 0f, 90f};
		for (int i = 0; i < 4; i++) {
			ctx.getInput().lookAt(yaws[i], 0f);
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "extra_21_sky_grid_" + dirs[i]);
		}
		ctx.getInput().lookAt(180f, -90f);
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_21_sky_grid_up_facing_north");
		ctx.getInput().lookAt(180f, 90f);
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_21_sky_grid_down_facing_north");
		edit(ctx, cfg -> cfg.skybox = new SkyVisualsConfig.Skybox());
		world.getServer().runCommand("execute as @p at @s run tp @s ~ -59 ~");
		ctx.getInput().lookAt(-90f, 0f);
	}

	/** The bundled CaseOh animation on the HUD, scaled and moved. */
	private static void caseoh(ClientGameTestContext ctx) {
		edit(ctx, cfg -> {
			cfg.hud.caseoh = true;
			cfg.hud.caseohScale = 1.5F;
		});
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_22_caseoh");
		check(ctx.computeOnClient(mc -> dev.skyvisuals.hud.CaseohOverlay.frameCount() == 144), "CaseOh plays the 144 bundled frames");
		edit(ctx, cfg -> cfg.hud.layout.put("caseoh", new SkyVisualsConfig.Offset(-300, -150)));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_23_caseoh_moved");
		edit(ctx, cfg -> {
			cfg.hud.caseoh = false;
			cfg.hud.layout.remove("caseoh");
		});
	}

	/** Slot locking and binding with real key and mouse input in the survival inventory. */
	private static void slotLocks(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @p");
		world.getServer().runCommand("clear @p");
		world.getServer().runCommand("item replace entity @p hotbar.0 with minecraft:diamond_sword");
		world.getServer().runCommand("item replace entity @p hotbar.1 with minecraft:bread 5");
		world.getServer().runCommand("item replace entity @p inventory.0 with minecraft:golden_apple 3");
		edit(ctx, cfg -> {
			cfg.slotLocks.enabled = true;
			cfg.slotLocks.locked.clear();
			cfg.slotLocks.binds.clear();
		});
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(3);
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		ctx.waitTicks(4);
		int[] gui = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale()});
		java.util.function.IntConsumer hover = i -> {
			int x = gui[0] / 2 - 88 + 8 + (i % 9) * 18 + 8;
			int y = gui[1] / 2 - 83 + (i < 9 ? 142 : 84 + (i / 9 - 1) * 18) + 8;
			ctx.getInput().setCursorPos(x * gui[2], y * gui[2]);
			ctx.waitTicks(2);
		};
		java.util.function.IntConsumer shiftClick = i -> ctx.runOnClient(mc -> {
			double x = gui[0] / 2 - 88 + 8 + (i % 9) * 18 + 8;
			double y = gui[1] / 2 - 83 + (i < 9 ? 142 : 84 + (i / 9 - 1) * 18) + 8;
			var e = new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(0, GLFW.GLFW_MOD_SHIFT));
			mc.gui.screen().mouseClicked(e, false);
			mc.gui.screen().mouseReleased(e);
		});
		hover.accept(0);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_L);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().slotLocks.locked.contains(0)), "tapping the lock key locks the hovered slot");
		ctx.getInput().holdKey(GLFW.GLFW_KEY_L);
		hover.accept(9);
		ctx.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		hover.accept(1);
		ctx.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(GLFW.GLFW_KEY_L);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> Integer.valueOf(1).equals(SkyVisualsClient.cfg().slotLocks.binds.get(9))), "dragging with the key held binds slot 9 to hotbar 1");
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().slotLocks.locked.size() == 1), "binding does not lock");
		ctx.getInput().holdKey(GLFW.GLFW_KEY_L);
		hover.accept(2);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		hover.accept(10);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		hover.accept(11);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		hover.accept(12);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(GLFW.GLFW_KEY_L);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> Integer.valueOf(2).equals(SkyVisualsClient.cfg().slotLocks.binds.get(10))), "clicking one slot then another with the key held binds them");
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().slotLocks.binds.size() == 2), "two inventory slots are not bound");
		VisualSmokeTest.shot(ctx, "extra_28b_bind_wrong_pair_message");
		check(ctx.computeOnClient(mc -> SkyVisualsClient.cfg().slotLocks.locked.size() == 1), "click binding does not lock");
		hover.accept(9);
		VisualSmokeTest.shot(ctx, "extra_28_slot_locks");
		shiftClick.accept(9);
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(1).is(net.minecraft.world.item.Items.GOLDEN_APPLE)
			&& mc.player.getInventory().getItem(9).is(net.minecraft.world.item.Items.BREAD)), "shift-click on a bound slot swaps it with its hotbar slot");
		hover.accept(0);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.player.containerMenu.getCarried().isEmpty()), "a locked slot cannot be picked up");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_Q);
		shiftClick.accept(0);
		hover.accept(9);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_1);
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).is(net.minecraft.world.item.Items.DIAMOND_SWORD)
			&& mc.player.getInventory().getItem(9).is(net.minecraft.world.item.Items.BREAD)), "a locked slot survives Q, shift-click and a number-key swap");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_Q);
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).is(net.minecraft.world.item.Items.DIAMOND_SWORD)), "Q in the world does not drop a locked slot");
		VisualSmokeTest.shot(ctx, "extra_29_locked_drop_message");
		edit(ctx, cfg -> {
			cfg.slotLocks.enabled = false;
			cfg.slotLocks.locked.clear();
			cfg.slotLocks.binds.clear();
		});
		world.getServer().runCommand("gamemode creative @p");
	}

	/** Colour filter, FPS graph, the custom leap menu and terminal helper on stand-in chest menus. */
	private static void dungeonBatch(ClientGameTestContext ctx) {
		ctx.setScreen(() -> null);
		long before = ctx.computeOnClient(mc -> dev.skyvisuals.blur.ColorGradeRenderer.gradedFrames);
		edit(ctx, cfg -> {
			cfg.visuals.colorGrade = SkyVisualsConfig.ColorGrade.CINEMATIC;
			cfg.visuals.perfGraph = true;
		});
		ctx.waitTicks(40);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.blur.ColorGradeRenderer.gradedFrames) > before, "the colour filter runs");
		VisualSmokeTest.shot(ctx, "extra_30_cinematic_filter_and_perf_graph");
		edit(ctx, cfg -> cfg.visuals.colorGrade = SkyVisualsConfig.ColorGrade.VIBRANT);
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_31_vibrant_filter");
		edit(ctx, cfg -> {
			cfg.visuals.colorGrade = SkyVisualsConfig.ColorGrade.NONE;
			cfg.visuals.perfGraph = false;
			cfg.dungeons.leapMenu = true;
			cfg.dungeons.terminalHelper = true;
		});

		ctx.setScreen(() -> chest("Spirit Leap", c -> {
			String[] names = {"Alice", "Bob", "Cara", "Dan"};
			for (int i = 0; i < names.length; i++) {
				var head = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PLAYER_HEAD);
				head.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(names[i]));
				c.setItem(11 + i, head);
			}
		}));
		ctx.waitTicks(4);
		VisualSmokeTest.shot(ctx, "extra_32_leap_menu");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_3);
		ctx.waitTicks(2);
		check("Cara".equals(ctx.computeOnClient(mc -> dev.skyvisuals.skyblock.LeapMenu.lastLeap())), "key 3 leaps to the third card");
		ctx.setScreen(() -> chest("Spirit Leap", c -> {
			for (String n : new String[] {"Alice", "Cara"}) {
				var head = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PLAYER_HEAD);
				head.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(n));
				c.setItem(n.equals("Alice") ? 11 : 12, head);
			}
		}));
		ctx.waitTicks(3);
		int[] gui = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
		ctx.runOnClient(mc -> {
			// two cards side by side; Cara (last leap) is first, so the right card is Alice
			var e = new net.minecraft.client.input.MouseButtonEvent(gui[0] / 2 + 40, gui[1] / 2 + 8, new net.minecraft.client.input.MouseButtonInfo(0, 0));
			mc.gui.screen().mouseClicked(e, false);
			mc.gui.screen().mouseReleased(e);
		});
		ctx.waitTicks(2);
		check("Alice".equals(ctx.computeOnClient(mc -> dev.skyvisuals.skyblock.LeapMenu.lastLeap())), "clicking a card leaps to that player");

		ctx.setScreen(() -> chest("Click in order!", c -> {
			int[] order = {5, 2, 7, 1, 3};
			for (int i = 0; i < order.length; i++) {
				c.setItem(10 + i * 2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.RED), order[i]));
			}
			c.setItem(11, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.LIME), 4));
			for (int i = 0; i < 27; i++) if (c.getItem(i).isEmpty()) c.setItem(i, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.BLACK)));
		}));
		ctx.waitTicks(4);
		VisualSmokeTest.shot(ctx, "extra_33_terminal_order");
		ctx.setScreen(() -> chest("Select all the RED items!", c -> {
			var items = List.of(net.minecraft.world.item.Items.WOOL.pick(net.minecraft.world.item.DyeColor.RED), net.minecraft.world.item.Items.WOOL.pick(net.minecraft.world.item.DyeColor.BLUE), net.minecraft.world.item.Items.DYE.pick(net.minecraft.world.item.DyeColor.RED),
				net.minecraft.world.item.Items.STONE, net.minecraft.world.item.Items.CONCRETE.pick(net.minecraft.world.item.DyeColor.RED), net.minecraft.world.item.Items.WOOL.pick(net.minecraft.world.item.DyeColor.LIME));
			for (int i = 0; i < items.size(); i++) c.setItem(10 + i, new net.minecraft.world.item.ItemStack(items.get(i)));
		}));
		ctx.waitTicks(4);
		VisualSmokeTest.shot(ctx, "extra_34_terminal_colour");
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> {
			cfg.dungeons.leapMenu = false;
			cfg.dungeons.terminalHelper = false;
		});
	}

	/** Notifications, chat search, compact sidebar, clean tab list, follow pet and trail, item glow, damage restyle. */
	private static void extrasBatch(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> {
			cfg.hud.notifications = true;
			cfg.hud.compactScoreboard = true;
			cfg.hud.cleanTabList = true;
			cfg.chat.chatSearch = true;
			cfg.cosmetics.pet = "ALLAY";
			cfg.cosmetics.trail = "FLAME";
			cfg.world.itemDropGlow = true;
			cfg.combat.restyleSkyBlockDamage = true;
			cfg.combat.damageStyle = SkyVisualsConfig.DamageStyle.CRIT_STARS;
		});
		var server = world.getServer();
		server.runCommand("scoreboard objectives add svtest dummy \"SKYBLOCK\"");
		server.runCommand("scoreboard objectives setdisplay sidebar svtest");
		server.runCommand("scoreboard objectives setdisplay list svtest");
		server.runCommand("scoreboard players set 12/07/26 svtest 5");
		server.runCommand("scoreboard players set Purse:1,000 svtest 4");
		server.runCommand("scoreboard players set Bits:250 svtest 3");
		server.runCommand("scoreboard players set www.hypixel.net svtest 1");
		server.runCommand("summon item ~2 ~1 ~1 {Item:{id:\"minecraft:diamond\",count:1,components:{\"minecraft:custom_name\":{text:\"Epic thing\",color:\"dark_purple\"}}}}");
		server.runCommand("summon armor_stand ~ ~1 ~3 {Invisible:1b,NoGravity:1b,CustomNameVisible:1b,CustomName:\"✧1234567✧\"}");
		ctx.runOnClient(mc -> {
			dev.skyvisuals.hud.Notifications.push("Friend Bob joined", 0xFF7ED957);
			dev.skyvisuals.hud.Notifications.push("Party: Bob mentioned you", 0xFF6EC6FF);
			mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal("Party > Bob: RNG drop!"));
			mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal("Guild > Eve: hello"));
		});
		ctx.waitTicks(20);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.cosmetics.Companions.pet() != null), "the follow pet is out");
		VisualSmokeTest.shot(ctx, "extra_35_toasts_sidebar_pet_glow_damage");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		ctx.getInput().holdKey(GLFW.GLFW_KEY_W);
		ctx.waitTicks(10);
		ctx.getInput().releaseKey(GLFW.GLFW_KEY_W);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_36_pet_and_trail_third_person");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.getInput().holdKey(GLFW.GLFW_KEY_TAB);
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_37_clean_tab_list");
		ctx.getInput().releaseKey(GLFW.GLFW_KEY_TAB);

		ctx.setScreen(() -> new ChatScreen("", false));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(GLFW.GLFW_KEY_F, 0, GLFW.GLFW_MOD_CONTROL)));
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.chat.ChatSearch.active()), "Ctrl+F starts chat search");
		ctx.getInput().typeChars("rng");
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> "rng".equals(dev.skyvisuals.chat.ChatSearch.query())), "typing sets the search");
		VisualSmokeTest.shot(ctx, "extra_38_chat_search");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		check(!ctx.computeOnClient(mc -> dev.skyvisuals.chat.ChatSearch.active()), "closing chat ends the search");

		server.runCommand("scoreboard objectives remove svtest");
		server.runCommand("kill @e[type=item]");
		server.runCommand("kill @e[type=armor_stand]");
		edit(ctx, cfg -> {
			cfg.hud.notifications = false;
			cfg.hud.compactScoreboard = false;
			cfg.hud.cleanTabList = false;
			cfg.chat.chatSearch = false;
			cfg.cosmetics.pet = "NONE";
			cfg.cosmetics.trail = "NONE";
			cfg.world.itemDropGlow = false;
			cfg.combat.restyleSkyBlockDamage = false;
			cfg.combat.damageStyle = SkyVisualsConfig.DamageStyle.CLASSIC;
		});
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.cosmetics.Companions.pet() == null), "the pet goes away when turned off");
	}

	/** Click sounds, share code, item renames, tooltip copy, chat name menu and the Diana guess. */
	private static void utilityBatch(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> cfg.visuals.clickSound = SkyVisualsConfig.ClickSound.PLING);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.ui.ClickSounds.play(mc.getSoundManager())), "a custom click sound replaces the vanilla one");
		ctx.runOnClient(mc -> net.minecraft.client.gui.components.AbstractWidget.playButtonClickSound(mc.getSoundManager()));
		edit(ctx, cfg -> cfg.visuals.clickSound = SkyVisualsConfig.ClickSound.VANILLA);
		check(!ctx.computeOnClient(mc -> dev.skyvisuals.ui.ClickSounds.play(mc.getSoundManager())), "vanilla click sound is left alone");

		edit(ctx, cfg -> cfg.commands.hypixelApiKey = "test-key");
		String code = ctx.computeOnClient(mc -> dev.skyvisuals.config.ShareCode.export(SkyVisualsClient.cfg()));
		check(!code.contains("test-key") && ctx.computeOnClient(mc -> dev.skyvisuals.config.ShareCode.read(code, new SkyVisualsConfig()).commands.hypixelApiKey.isEmpty()),
			"a share code leaves the API key out (" + code.length() + " chars)");
		edit(ctx, cfg -> cfg.commands.hypixelApiKey = "");

		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with minecraft:diamond_sword");
		edit(ctx, cfg -> {
			cfg.skyblock.itemRenames = true;
			cfg.skyblock.itemNames.clear();
			cfg.skyblock.tooltipCopy = true;
		});
		ctx.waitTicks(3);
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		ctx.waitTicks(4);
		int[] gui = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale()});
		ctx.getInput().setCursorPos((gui[0] / 2 - 88 + 16) * gui[2], (gui[1] / 2 - 83 + 150) * gui[2]);
		ctx.waitTicks(3);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_N);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.inventory.ItemRenames.editing()), "the rename key opens the name box over the hovered item");
		ctx.getInput().typeChars("&6Best Sword");
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_39_rename_box");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).getHoverName().getString().equals("§6Best Sword")),
			"the item shows its new name (" + ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).getHoverName().getString()) + ")");
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen), "Enter keeps the name and leaves the menu open");
		VisualSmokeTest.shot(ctx, "extra_40_renamed_tooltip");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_K);
		for (int i = 0; i < 40 && !ctx.computeOnClient(mc -> dev.skyvisuals.inventory.TooltipCopy.note().contains("copied") || dev.skyvisuals.inventory.TooltipCopy.note().contains("failed")); i++) ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.inventory.TooltipCopy.note().equals("Tooltip copied as a picture")),
			"the copy key puts the tooltip on the clipboard (" + ctx.computeOnClient(mc -> dev.skyvisuals.inventory.TooltipCopy.note()) + ")");
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> {
			cfg.skyblock.itemRenames = false;
			cfg.skyblock.tooltipCopy = false;
			cfg.skyblock.itemNames.clear();
		});
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).getHoverName().getString().equals("Diamond Sword")), "turned off, the real name is back");

		edit(ctx, cfg -> cfg.chat.nameMenu = true);
		ctx.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			mc.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal("Party > [MVP+] Steve: anyone for F7?"));
		});
		ctx.setScreen(() -> new ChatScreen("", false));
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(30 * gui[2], (gui[1] - 44) * gui[2]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		check("Steve".equals(ctx.computeOnClient(mc -> dev.skyvisuals.chat.NameMenu.openFor())), "clicking a player's line opens the name menu");
		ctx.getInput().setCursorPos(50 * gui[2], (gui[1] - 44) * gui[2]);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_41_chat_name_menu");
		// The menu sits above the click (clamped to the screen): rows are 13 px from its top + 16.
		ctx.getInput().setCursorPos(50 * gui[2], (gui[1] - 38) * gui[2]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		check("Steve".equals(ctx.computeOnClient(mc -> mc.keyboardHandler.getClipboard())), "Copy name copies the name and sends nothing");
		check(ctx.computeOnClient(mc -> dev.skyvisuals.chat.NameMenu.openFor() == null), "picking an entry closes the menu");
		ctx.getInput().setCursorPos(30 * gui[2], (gui[1] - 44) * gui[2]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(2);
		check("Steve".equals(ctx.computeOnClient(mc -> dev.skyvisuals.chat.NameMenu.openFor())), "right-clicking a player's line opens the name menu too");
		ctx.getInput().setCursorPos(50 * gui[2], (gui[1] - 25) * gui[2]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		check("Party > [MVP+] Steve: anyone for F7?".equals(ctx.computeOnClient(mc -> mc.keyboardHandler.getClipboard())),
			"Copy message copies the whole line (" + ctx.computeOnClient(mc -> mc.keyboardHandler.getClipboard()) + ")");
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> cfg.chat.nameMenu = false);

		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p ~ ~ ~ -90 10");
		edit(ctx, cfg -> cfg.skyblock.dianaHelper = true);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> dev.skyvisuals.world.DianaHelper.clear());
		double[] start = ctx.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
		double tx = start[0] + 30, tz = start[2];
		java.util.function.Consumer<double[]> spade = from -> ctx.runOnClient(mc -> {
			var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SHOVEL);
			var tag = new net.minecraft.nbt.CompoundTag();
			tag.putString("id", "ANCESTRAL_SPADE");
			net.minecraft.world.item.component.CustomData.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stack, tag);
			dev.skyvisuals.world.DianaHelper.spadeUsed(mc.player, stack);
			double dx = tx - mc.player.getX(), dz = tz - mc.player.getZ(), len = Math.hypot(dx, dz);
			for (int i = 1; i <= 10; i++) dev.skyvisuals.world.DianaHelper.onParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_LAVA,
				mc.player.getX() + dx / len * i * 0.7, mc.player.getY() + 1, mc.player.getZ() + dz / len * i * 0.7);
		});
		spade.accept(start);
		ctx.waitTicks(70);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.world.DianaHelper.rays().size()) == 1, "a spade use gives one guess line");
		server.runCommand("tp @p ~ ~ ~20");
		ctx.waitTicks(5);
		spade.accept(null);
		ctx.waitTicks(70);
		double[] guess = ctx.computeOnClient(mc -> {
			var rays = dev.skyvisuals.world.DianaHelper.rays();
			return rays.size() == 2 ? dev.skyvisuals.world.DianaHelper.intersect(rays.get(0), rays.get(1)) : null;
		});
		check(guess != null && Math.abs(guess[0] - tx) < 0.5 && Math.abs(guess[1] - tz) < 0.5, "two lines cross at the burrow");
		server.runCommand("tp @p ~ ~ ~ -120 10");
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_42_diana_guess");
		ctx.runOnClient(mc -> dev.skyvisuals.world.DianaHelper.onChat(net.minecraft.network.chat.Component.literal("You dug out a Griffin Burrow! (1/4)")));
		check(ctx.computeOnClient(mc -> dev.skyvisuals.world.DianaHelper.rays().isEmpty()), "digging the burrow clears the lines");
		edit(ctx, cfg -> cfg.skyblock.dianaHelper = false);
	}

	/** A three-row chest screen that exists only on the client, filled by {@code fill}. */
	private static net.minecraft.client.gui.screens.inventory.ContainerScreen chest(String title, java.util.function.Consumer<net.minecraft.world.SimpleContainer> fill) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		var container = new net.minecraft.world.SimpleContainer(27);
		fill.accept(container);
		var menu = net.minecraft.world.inventory.ChestMenu.threeRows(99, mc.player.getInventory(), container);
		return new net.minecraft.client.gui.screens.inventory.ContainerScreen(menu, mc.player.getInventory(), net.minecraft.network.chat.Component.literal(title));
	}

	/** Spotify card from a stand-in reader: shows the song, notices a song change, a pause, and Spotify closing. */
	private static void nowPlaying(ClientGameTestContext ctx) throws java.io.IOException {
		String cover = ctx.computeOnClient(mc -> {
			java.nio.file.Path f = java.nio.file.Files.createTempFile("sv-cover", ".png");
			try (var img = new com.mojang.blaze3d.platform.NativeImage(64, 64, false)) {
				for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) img.setPixel(x, y, 0xFF000000 | (x * 4) << 16 | (y * 4) << 8 | ((x / 8 + y / 8) % 2 == 0 ? 0xFF : 0x40));
				img.writeToFile(f);
			}
			return f.toString();
		});
		var song = new java.util.concurrent.atomic.AtomicReference<>(new dev.skyvisuals.music.NowPlaying.Reading(
			dev.skyvisuals.music.NowPlaying.State.PLAYING,
			new dev.skyvisuals.music.NowPlaying.Track("A Really Long Song Title That Has To Scroll", "Test Artist", 61_000, 200_000, cover)));
		dev.skyvisuals.music.SpotifyWatcher.useReader(song::get);
		try {
			edit(ctx, cfg -> cfg.nowPlaying.enabled = true);
			ctx.waitTicks(30);
			check(ctx.computeOnClient(mc -> dev.skyvisuals.music.SpotifyWatcher.current().track() != null), "Spotify card picks up the playing song");
			check(ctx.computeOnClient(mc -> dev.skyvisuals.hud.CoverArt.get(cover) != null), "the song's cover is loaded as a texture");
			VisualSmokeTest.shot(ctx, "extra_24_now_playing");
			long first = ctx.computeOnClient(mc -> dev.skyvisuals.music.SpotifyWatcher.current().changedAt());
			song.set(new dev.skyvisuals.music.NowPlaying.Reading(dev.skyvisuals.music.NowPlaying.State.PLAYING,
				new dev.skyvisuals.music.NowPlaying.Track("Second Song", "Other Artist", 0, 0)));
			ctx.waitTicks(30);
			check(ctx.computeOnClient(mc -> dev.skyvisuals.music.SpotifyWatcher.current().changedAt()) > first, "a new song restarts the change flash");
			VisualSmokeTest.shot(ctx, "extra_25_now_playing_changed");
			song.set(dev.skyvisuals.music.NowPlaying.Reading.PAUSED);
			ctx.waitTicks(30);
			check(ctx.computeOnClient(mc -> "Second Song".equals(dev.skyvisuals.music.SpotifyWatcher.current().track().title())), "a pause keeps the last song");
			VisualSmokeTest.shot(ctx, "extra_26_now_playing_paused");
			ctx.setScreen(() -> new dev.skyvisuals.ui.SettingsScreen(null, dev.skyvisuals.settings.Category.NOW_PLAYING));
			ctx.waitTicks(5);
			VisualSmokeTest.shot(ctx, "extra_27_now_playing_settings");
			ctx.setScreen(() -> null);
			song.set(dev.skyvisuals.music.NowPlaying.Reading.NOT_RUNNING);
			ctx.waitTicks(80);
			check(ctx.computeOnClient(mc -> dev.skyvisuals.music.SpotifyWatcher.current().track() == null), "card hides when Spotify closes");
		} finally {
			dev.skyvisuals.music.SpotifyWatcher.useReader(null);
			edit(ctx, cfg -> cfg.nowPlaying.enabled = false);
		}
	}

	/** Rarity glow, inventory animation, slot highlight, chat filters, particle limiter, damage tilt. */
	/**
	 * Regression: with the particle limiter at a tiny cap, exploding fireworks must not crash the game (the firework
	 * code uses every spark it asks for, so blocked particles must still be returned, just not shown).
	 */
	private static void fireworksWithLimiter(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.combat.particleLimiter = true;
			cfg.combat.maxNewParticlesPerTick = 1;
		});
		long skippedBefore = ctx.computeOnClient(mc -> dev.skyvisuals.world.ParticleLimiter.skipped);
		String rocket = "execute at @p run summon firework_rocket ~ ~2 ~2 {LifeTime:0,FireworksItem:{id:\"minecraft:firework_rocket\",count:1,"
			+ "components:{\"minecraft:fireworks\":{flight_duration:0,explosions:[{shape:\"large_ball\",colors:[I;16711680],has_trail:true,has_twinkle:true}]}}}}";
		for (int i = 0; i < 3; i++) world.getServer().runCommand(rocket);
		ctx.waitTicks(40);
		long skipped = ctx.computeOnClient(mc -> dev.skyvisuals.world.ParticleLimiter.skipped) - skippedBefore;
		check(ctx.computeOnClient(mc -> mc.level != null), "fireworks with the particle limiter on do not crash (" + skipped + " sparks hidden)");
		check(skipped > 0, "the limiter still hides firework sparks over the cap");
		edit(ctx, cfg -> cfg.combat.particleLimiter = false);
	}

	private static void roundSix(ClientGameTestContext ctx, TestSingleplayerContext world) {
		// Emote picker: ":sh" lists :shrug:, Tab puts it in.
		edit(ctx, cfg -> cfg.chat.emotes = true);
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
		ctx.waitTicks(2);
		ctx.getInput().typeChars("gg :sh");
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_32_emote_picker");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_TAB);
		ctx.waitTicks(1);
		String typed = ctx.computeOnClient(ExtraFeatureChecks::chatInput);
		check(typed.equals("gg ¯\\_(ツ)_/¯ "), "Tab inserts the picked emote: " + typed);
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> cfg.chat.emotes = false);

		// Ability cooldown: a Gyro-like item, then its action bar use message.
		edit(ctx, cfg -> cfg.skyblock.abilityCooldowns = true);
		world.getServer().runCommand("item replace entity @p hotbar.3 with minecraft:blaze_rod[lore=[{\"text\":\"Ability: Gravity Storm  RIGHT CLICK\"},{\"text\":\"Mana Cost: 1200\"},{\"text\":\"Cooldown: 30s\"}]]");
		ctx.waitTicks(3);
		world.getServer().runCommand("title @p actionbar \"2000/2000❤   -1,200 Mana (Gravity Storm)   800/2000✎ Mana\"");
		ctx.waitTicks(40);
		check(ctx.computeOnClient(mc -> {
			float left = dev.skyvisuals.skyblock.AbilityCooldowns.remaining("Gravity Storm", net.minecraft.util.Util.getMillis());
			return left > 0.85F && left < 1.0F;
		}), "the action bar use message starts the 30s cooldown");
		VisualSmokeTest.shot(ctx, "extra_33_ability_cooldown");
		edit(ctx, cfg -> cfg.skyblock.abilityCooldowns = false);

		// HUD sprite from a GIF in the sprites folder.
		java.nio.file.Path sprites = ctx.computeOnClient(mc -> dev.skyvisuals.hud.HudSprites.folder());
		writeTestGif(sprites.resolve("test_blink.gif"));
		edit(ctx, cfg -> {
			cfg.hud.sprites.get(0).file = "test_blink.gif";
			cfg.hud.sprites.get(0).scale = 1.0F;
		});
		ctx.waitTicks(30);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.hud.HudSprites.status(0).equals("4 frames")), "the GIF sprite loads its 4 frames");
		VisualSmokeTest.shot(ctx, "extra_34_hud_sprite_gif");
		edit(ctx, cfg -> cfg.hud.sprites.get(0).file = "");

		// Screenshot gallery (lists this test's own screenshots folder).
		ctx.setScreen(() -> new dev.skyvisuals.ui.ScreenshotScreen(null));
		ctx.waitTicks(60);
		VisualSmokeTest.shot(ctx, "extra_35_screenshot_gallery");
		ctx.setScreen(() -> null);

		// No attack-cooldown dip.
		edit(ctx, cfg -> cfg.itemAnimation.noCooldownDip = true);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(10);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(4);
		VisualSmokeTest.shot(ctx, "extra_36_no_cooldown_dip");
		edit(ctx, cfg -> cfg.itemAnimation.noCooldownDip = false);

		// Cosmetics: cape, wings and halo, seen from behind and from the front.
		edit(ctx, cfg -> {
			cfg.cosmetics.cape = "SKY";
			cfg.cosmetics.wings = "SERAPH";
			cfg.cosmetics.halo = true;
			cfg.combat.hitSound = "DING";
		});
		ctx.getInput().lookAt(0f, 10f);
		ctx.runOnClient(mc -> {
			mc.player.yBodyRot = mc.player.getYRot();
			mc.player.yBodyRotO = mc.player.getYRot();
		});
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "extra_37_cosmetics_back");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_38_cosmetics_front");
		edit(ctx, cfg -> cfg.cosmetics.wings = "HOLOGRAM");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_39_cosmetics_hologram");

		// Accessories, an animated cape and the lore line, from the front and the back; then the wardrobe.
		edit(ctx, cfg -> {
			cfg.cosmetics.cape = "AURORA";
			cfg.cosmetics.wings = "NONE";
			cfg.cosmetics.halo = false;
			cfg.cosmetics.hat = "JESTER_HAT";
			cfg.cosmetics.back = "JETPACK";
			cfg.cosmetics.shoulder = "SLIME";
			cfg.cosmetics.lore = "SkyBlock enjoyer";
		});
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_39b_accessories_front");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_39c_accessories_back");
		// the vanilla fox worn around the neck, from behind and in front
		check(ctx.computeOnClient(mc -> dev.skyvisuals.cosmetics.Accessories.ids(dev.skyvisuals.cosmetics.Accessories.Slot.SHOULDER)
			.contains(dev.skyvisuals.cosmetics.NeckFox.ID)), "the vanilla fox is a buddy choice");
		edit(ctx, cfg -> {
			cfg.cosmetics.shoulder = dev.skyvisuals.cosmetics.NeckFox.ID;
			cfg.cosmetics.lore = "";
		});
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_39c2_neck_fox_back");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_39c3_neck_fox_front");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.setScreen(() -> new dev.skyvisuals.ui.WardrobeScreen(null));
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "extra_39d_wardrobe");
		ctx.setScreen(() -> null);

		// The designed set: each outfit is the i-th hat, back item, buddy, pixel cape and new wings, front and back.
		var designWings = dev.skyvisuals.cosmetics.DesignModels.ids(dev.skyvisuals.cosmetics.DesignModels.Slot.WINGS);
		var hats = dev.skyvisuals.cosmetics.Accessories.ids(dev.skyvisuals.cosmetics.Accessories.Slot.HEAD);
		var backs = dev.skyvisuals.cosmetics.Accessories.ids(dev.skyvisuals.cosmetics.Accessories.Slot.BACK);
		var buddies = dev.skyvisuals.cosmetics.Accessories.ids(dev.skyvisuals.cosmetics.Accessories.Slot.SHOULDER);
		for (int i = 0; i < 10; i++) {
			int k = i;
			edit(ctx, cfg -> {
				cfg.cosmetics.lore = "";
				cfg.cosmetics.cape = dev.skyvisuals.cosmetics.AnimatedCapes.PIXEL.get(k);
				cfg.cosmetics.wings = designWings.get(k % designWings.size());
				cfg.cosmetics.hat = hats.get(1 + k % (hats.size() - 1));
				cfg.cosmetics.back = backs.get(backs.size() - 10 + k);
				cfg.cosmetics.shoulder = buddies.get(buddies.size() - 10 + k);
			});
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(4);
			VisualSmokeTest.shot(ctx, "extra_39e_design_" + i + "_front");
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			ctx.waitTicks(4);
			VisualSmokeTest.shot(ctx, "extra_39e_design_" + i + "_back");
		}

		// Every designed wing rig, from behind: resting, then flying (creative flight).
		edit(ctx, cfg -> {
			cfg.cosmetics.cape = "NONE";
			cfg.cosmetics.hat = "NONE";
			cfg.cosmetics.back = "NONE";
			cfg.cosmetics.shoulder = "NONE";
		});
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		for (String wing : dev.skyvisuals.cosmetics.DesignModels.ids(dev.skyvisuals.cosmetics.DesignModels.Slot.WINGS)) {
			edit(ctx, cfg -> cfg.cosmetics.wings = wing);
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "extra_39g_wing_" + wing.toLowerCase());
		}
		// resting wings from the side (freelook): folded along the back, not trailing far behind
		ctx.getInput().holdKey(o -> dev.skyvisuals.view.ViewKeys.freelook());
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> dev.skyvisuals.view.Freelook.turn(600, 0));
		for (String wing : new String[] {"SERAPH", "PEACOCK", "DRAGONFLY", "VALKYRIE_BLADES"}) {
			edit(ctx, cfg -> cfg.cosmetics.wings = wing);
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "extra_39g_wing_side_" + wing.toLowerCase());
		}
		ctx.getInput().releaseKey(o -> dev.skyvisuals.view.ViewKeys.freelook());
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> {
			// lift off first: flying stops as soon as you touch the ground
			mc.player.setPos(mc.player.getX(), mc.player.getY() + 3, mc.player.getZ());
			mc.player.getAbilities().mayfly = true;
			mc.player.getAbilities().flying = true;
			mc.player.onUpdateAbilities();
		});
		for (String wing : new String[] {"SERAPH", "DRAGONFLY", "VALKYRIE_BLADES", "HOLOGRAM"}) {
			edit(ctx, cfg -> cfg.cosmetics.wings = wing);
			ctx.waitTicks(10);
			VisualSmokeTest.shot(ctx, "extra_39g_wing_fly_" + wing.toLowerCase());
			check(ctx.computeOnClient(mc -> mc.player.getAbilities().flying), "flying for the " + wing + " shot");
		}
		ctx.runOnClient(mc -> {
			mc.player.getAbilities().flying = false;
			mc.player.onUpdateAbilities();
		});
		ctx.waitTicks(20);

		// The cloth cape over armour, standing and crouching: it must hang outside the chestplate and leggings.
		edit(ctx, cfg -> {
			cfg.cosmetics.cape = "SUNSET_PALM";
			cfg.cosmetics.wings = "NONE";
			cfg.cosmetics.hat = "NONE";
			cfg.cosmetics.back = "NONE";
			cfg.cosmetics.shoulder = "NONE";
		});
		ctx.runOnClient(mc -> {
			mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE));
			mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_LEGGINGS));
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
		});
		ctx.waitTicks(30);
		VisualSmokeTest.shot(ctx, "extra_39f_cape_armor_stand");
		ctx.runOnClient(mc -> mc.options.keyShift.setDown(true));
		ctx.waitTicks(30);
		VisualSmokeTest.shot(ctx, "extra_39f_cape_armor_crouch");
		ctx.runOnClient(mc -> mc.options.keyShift.setDown(false));
		// Shoulder buddies over a helmet and chestplate: standing on the shoulder, clear of the head.
		ctx.runOnClient(mc -> mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_HELMET)));
		for (String buddy : new String[] {"BABY_AXOLOTL", "CURLED_FOX"}) {
			edit(ctx, cfg -> cfg.cosmetics.shoulder = buddy);
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(4);
			VisualSmokeTest.shot(ctx, "extra_39h_buddy_armor_front_" + buddy.toLowerCase());
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			ctx.waitTicks(4);
			VisualSmokeTest.shot(ctx, "extra_39h_buddy_armor_back_" + buddy.toLowerCase());
		}
		edit(ctx, cfg -> cfg.cosmetics.shoulder = "NONE");
		ctx.runOnClient(mc -> {
			mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
			mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY);
			mc.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.item.ItemStack.EMPTY);
		});
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		menuFrameRates(ctx);
		edit(ctx, cfg -> {
			cfg.cosmetics.cape = "SKY";
			cfg.cosmetics.wings = "PEACOCK";
			cfg.cosmetics.halo = true;
			cfg.cosmetics.hat = "NONE";
			cfg.cosmetics.back = "NONE";
			cfg.cosmetics.shoulder = "NONE";
			cfg.cosmetics.lore = "";
		});

		// Cloth cape: seen from the side (freelook), trailing while running and hanging when stopped.
		check(ctx.computeOnClient(mc -> dev.skyvisuals.cosmetics.Cosmetics.clothCape()), "the cloth cape is on by default with a cape");
		ctx.getInput().holdKey(o -> dev.skyvisuals.view.ViewKeys.freelook());
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> dev.skyvisuals.view.Freelook.turn(600, 120));
		ctx.getInput().holdKey(o -> o.keySprint);
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.waitTicks(25);
		double[] running = ctx.computeOnClient(mc -> {
			double[] p = new double[3];
			dev.skyvisuals.cosmetics.Cosmetics.CAPE.local(dev.skyvisuals.cosmetics.CapePhysics.SEGMENTS, 1, mc.player.yBodyRot, p);
			return p;
		});
		VisualSmokeTest.shot(ctx, "extra_40_cloth_cape_running");
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.getInput().releaseKey(o -> o.keySprint);
		ctx.waitTicks(60);
		double[] resting = ctx.computeOnClient(mc -> {
			double[] p = new double[3];
			dev.skyvisuals.cosmetics.Cosmetics.CAPE.local(dev.skyvisuals.cosmetics.CapePhysics.SEGMENTS, 1, mc.player.yBodyRot, p);
			return p;
		});
		VisualSmokeTest.shot(ctx, "extra_41_cloth_cape_resting");
		ctx.getInput().releaseKey(o -> dev.skyvisuals.view.ViewKeys.freelook());
		check(running[2] > 0.35 && resting[2] < 0.15 && resting[1] > 0.9,
			"the cape trails behind while running (" + running[2] + ") and hangs when stopped (" + resting[1] + ")");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));

		// Kill sounds: every rune style uses sounds that exist, and killing a mob you hit plays one.
		check(ctx.computeOnClient(mc -> dev.skyvisuals.combat.CustomSounds.KILL_SOUNDS.values().stream().flatMap(java.util.List::stream)
			.allMatch(n -> net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(net.minecraft.resources.Identifier.withDefaultNamespace(n.id())))),
			"every kill sound style uses existing game sounds");
		edit(ctx, cfg -> cfg.combat.killSound = "MUSIC_RUNE");
		world.getServer().runCommand("kill @e[type=!player]");
		ctx.getInput().lookAt(-90f, 28f);
		world.getServer().runCommand("execute at @p run summon minecraft:pig ~2.2 ~ ~ {NoAI:1b,Health:1f}");
		ctx.waitTicks(10);
		int killsBefore = ctx.computeOnClient(mc -> dev.skyvisuals.combat.CustomSounds.killsPlayed);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(20);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.combat.CustomSounds.killsPlayed) == killsBefore + 1, "killing the pig plays the kill sound once");
		edit(ctx, cfg -> cfg.combat.killSound = "NONE");
		edit(ctx, cfg -> {
			cfg.cosmetics = new dev.skyvisuals.config.SkyVisualsConfig.Cosmetics();
			cfg.combat.hitSound = "NONE";
		});
	}

	/** Text in the open chat box (the field is protected, so read it by reflection in this dev-only test). */
	private static String chatInput(net.minecraft.client.Minecraft mc) {
		if (!(mc.gui.screen() instanceof ChatScreen chat)) return "<no chat>";
		try {
			java.lang.reflect.Field f = ChatScreen.class.getDeclaredField("input");
			f.setAccessible(true);
			return ((net.minecraft.client.gui.components.EditBox) f.get(chat)).getValue();
		} catch (ReflectiveOperationException e) {
			return "<" + e + ">";
		}
	}

	/** A 4-frame 48x48 GIF that blinks through four colors. */
	private static void writeTestGif(java.nio.file.Path file) {
		try {
			java.nio.file.Files.createDirectories(file.getParent());
			javax.imageio.ImageWriter writer = javax.imageio.ImageIO.getImageWritersByFormatName("gif").next();
			try (javax.imageio.stream.ImageOutputStream out = javax.imageio.ImageIO.createImageOutputStream(file.toFile())) {
				writer.setOutput(out);
				writer.prepareWriteSequence(null);
				int[] colors = {0xFFFF5555, 0xFF55FF55, 0xFF5555FF, 0xFFFFFF55};
				for (int c : colors) {
					java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(48, 48, java.awt.image.BufferedImage.TYPE_INT_ARGB);
					for (int y = 0; y < 48; y++) for (int x = 0; x < 48; x++) img.setRGB(x, y, (x - 24) * (x - 24) + (y - 24) * (y - 24) < 400 ? c : 0xFF202020);
					writer.writeToSequence(new javax.imageio.IIOImage(img, null, null), null);
				}
				writer.endWriteSequence();
			} finally {
				writer.dispose();
			}
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void roundFive(ClientGameTestContext ctx, TestSingleplayerContext world) {
		// Hands: empty hand hidden, minimal swing at low strength.
		edit(ctx, cfg -> cfg.itemAnimation.hideEmptyHand = true);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(6));
		ctx.waitTicks(15);
		VisualSmokeTest.shot(ctx, "extra_21_empty_hand_hidden");
		edit(ctx, cfg -> {
			cfg.itemAnimation.hideEmptyHand = false;
			cfg.itemAnimation.minimalSwing = true;
			cfg.itemAnimation.minimalSwingStrength = 0.4F;
			cfg.itemAnimation.swingSpeedMultiplier = 0.25F;
		});
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(15);
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "extra_22_minimal_swing_strength_04");
		ctx.waitTicks(20);
		edit(ctx, cfg -> SwingPresets.VANILLA.applyTo(cfg));

		// Zoom.
		ctx.getInput().holdKey(o -> dev.skyvisuals.view.ViewKeys.zoom());
		ctx.waitTicks(12);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.view.Zoom.divisor(1) > 3.5F), "holding the zoom key zooms in");
		VisualSmokeTest.shot(ctx, "extra_23_zoom");
		ctx.getInput().releaseKey(o -> dev.skyvisuals.view.ViewKeys.zoom());
		ctx.waitTicks(12);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.view.Zoom.divisor(1) == 1.0F), "releasing the zoom key zooms back out");

		// Freelook: third person while held, the player keeps facing the same way, then the old view returns.
		float yaw = ctx.computeOnClient(mc -> mc.player.getYRot());
		ctx.getInput().holdKey(o -> dev.skyvisuals.view.ViewKeys.freelook());
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.view.Freelook.active() && !mc.options.getCameraType().isFirstPerson()), "freelook switches to third person");
		ctx.runOnClient(mc -> dev.skyvisuals.view.Freelook.turn(900, 0));
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.player.getYRot() == yaw && Math.abs(mc.gameRenderer.mainCamera().yRot() - (yaw + 135)) < 1),
			"freelook turns the camera, not the player");
		VisualSmokeTest.shot(ctx, "extra_24_freelook");
		ctx.getInput().releaseKey(o -> dev.skyvisuals.view.ViewKeys.freelook());
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson()), "releasing freelook restores first person");

		// Fullbright at night.
		world.getServer().runCommand("time set 18000");
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_25_night_vanilla");
		edit(ctx, cfg -> cfg.camera.fullbright = true);
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_26_night_fullbright");
		edit(ctx, cfg -> cfg.camera.fullbright = false);
		world.getServer().runCommand("time set 6000");

		// Screen effects: nausea + lowered fire, both hidden / lowered.
		world.getServer().runCommand("gamemode survival @p");
		world.getServer().runCommand("effect give @p minecraft:nausea 30 1");
		world.getServer().runCommand("effect give @p minecraft:fire_resistance 30 1");
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().igniteForSeconds(20));
		ctx.waitTicks(40);
		VisualSmokeTest.shot(ctx, "extra_27_nausea_fire_vanilla");
		edit(ctx, cfg -> {
			cfg.camera.hideNausea = true;
			cfg.camera.fireHeight = 0.4F;
		});
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_28_nausea_hidden_fire_low");
		world.getServer().runCommand("effect clear @p");
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().clearFire());

		// Low health warning.
		edit(ctx, cfg -> cfg.camera.lowHealthWarning = true);
		world.getServer().runCommand("damage @p 16 minecraft:generic");
		ctx.waitTicks(12);
		check(ctx.computeOnClient(mc -> mc.player.getHealth() <= 6), "player is at low health for the warning");
		VisualSmokeTest.shot(ctx, "extra_29_low_health_warning");
		world.getServer().runCommand("effect give @p minecraft:instant_health 1 5");
		world.getServer().runCommand("gamemode creative @p");
		edit(ctx, cfg -> {
			cfg.camera.lowHealthWarning = false;
			cfg.camera.hideNausea = false;
			cfg.camera.fireHeight = 1.0F;
		});

		// Inventory size: its own GUI scale while open, the normal one after.
		int normal = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		edit(ctx, cfg -> cfg.hud.inventoryScale = 1);
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		ctx.waitTicks(25);
		check(ctx.computeOnClient(mc -> mc.getWindow().getGuiScale() == 1 && mc.gui.screen().width == mc.getWindow().getGuiScaledWidth()),
			"the inventory opens at its own GUI scale (normal " + normal + ")");
		VisualSmokeTest.shot(ctx, "extra_30_inventory_scale_1");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.getWindow().getGuiScale() == normal), "closing the inventory restores the GUI scale");
		edit(ctx, cfg -> cfg.hud.inventoryScale = 0);

		// Chat emotes: what is actually sent has its shortcuts converted (only chat commands, not others).
		edit(ctx, cfg -> cfg.chat.emotes = true);
		java.util.List<String> sent = new java.util.concurrent.CopyOnWriteArrayList<>();
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.CHAT.register(sent::add);
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.COMMAND.register(sent::add);
		ctx.runOnClient(mc -> mc.player.connection.sendChat("hi o/ :shrug: <3 :tableflip:"));
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("msg Player0 :yes: o/"));
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("time query daytime"));
		ctx.waitTicks(5);
		check(sent.contains("hi ( ﾟ◡ﾟ)/ ¯\\_(ツ)_/¯ ❤ (╯°□°）╯︵ ┻━┻"), "sent chat converts emote shortcuts " + sent);
		check(sent.contains("msg Player0 ✔ ( ﾟ◡ﾟ)/") && sent.contains("time query daytime"), "chat commands convert, other commands stay " + sent);
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_31_chat_emotes");
		ctx.setScreen(() -> null);
		edit(ctx, cfg -> cfg.chat.emotes = false);

		// Performance culling: far armor stands are skipped, near ones and players are not.
		edit(ctx, cfg -> {
			dev.skyvisuals.settings.SettingsRegistry.applyRecommendedPerformance(cfg);
			cfg.performance.armorStandDistance = 12;
		});
		world.getServer().runCommand("execute at @p run summon minecraft:armor_stand ~24 ~ ~ {Tags:[\"svfar\"],NoGravity:1b}");
		world.getServer().runCommand("execute at @p run summon minecraft:armor_stand ~4 ~ ~ {Tags:[\"svnear\"],NoGravity:1b}");
		ctx.waitTicks(10);
		check(ctx.computeOnClient(mc -> {
			var cam = mc.gameRenderer.mainCamera().position();
			boolean far = false;
			boolean near = false;
			// Tags are server-side only, so tell the two stands apart by distance.
			for (var e : mc.level.entitiesForRendering()) {
				if (!(e instanceof net.minecraft.world.entity.decoration.ArmorStand)) continue;
				boolean hidden = dev.skyvisuals.perf.Culling.hideEntity(e, cam.x, cam.y, cam.z);
				if (e.distanceTo(mc.player) > 16) far = hidden;
				else near = hidden;
			}
			return far && !near && !dev.skyvisuals.perf.Culling.hideEntity(mc.player, cam.x, cam.y, cam.z);
		}), "the armor stand limit hides only the far armor stand");
		world.getServer().runCommand("kill @e[type=armor_stand]");
		edit(ctx, cfg -> cfg.performance = new dev.skyvisuals.config.SkyVisualsConfig.Performance());
	}

	private static void roundFour(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.hud.rarityBackgrounds = true;
			cfg.animations.inventoryOpen = true;
			cfg.animations.inventoryOpenSeconds = 1.0F;
			cfg.animations.themedSlotHighlight = true;
		});
		world.getServer().runCommand("item replace entity @p hotbar.1 with minecraft:golden_sword[lore=[{\"text\":\"Damage: +260\"},{\"text\":\"LEGENDARY DUNGEON SWORD\",\"color\":\"gold\",\"bold\":true}]]");
		world.getServer().runCommand("item replace entity @p hotbar.2 with minecraft:diamond_helmet[lore=[{\"text\":\"MYTHIC HELMET\",\"color\":\"light_purple\"}]]");
		world.getServer().runCommand("item replace entity @p inventory.0 with minecraft:emerald[lore=[{\"text\":\"EPIC\",\"color\":\"dark_purple\"}]]");
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_16_rarity_hotbar");
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		ctx.waitTicks(4);
		VisualSmokeTest.shot(ctx, "extra_17_inventory_opening");
		int[] gui = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale()});
		ctx.waitTicks(20);
		// hover the second hotbar slot of the inventory (vanilla layout: 176x166 centered, hotbar row at y 142)
		ctx.getInput().setCursorPos((gui[0] / 2 - 88 + 8 + 18 + 8) * gui[2], (gui[1] / 2 - 83 + 142 + 8) * gui[2]);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_18_inventory_rarity_highlight");
		ctx.setScreen(() -> chest("Chest", c -> {}));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "chest_opening");
		ctx.setScreen(() -> null);

		edit(ctx, cfg -> {
			cfg.chat.filterAfk = true;
			cfg.chat.filterAbilityDamage = true;
			cfg.chat.filterLobbyJoins = true;
		});
		int hiddenBefore = ctx.computeOnClient(mc -> dev.skyvisuals.chat.ChatFilters.hidden);
		world.getServer().runCommand("tellraw @a \"§eYou are now AFK.\"");
		world.getServer().runCommand("tellraw @a \"§7Your Implosion hit §c3 §7enemies for §c1,234,567.8 §7damage.\"");
		world.getServer().runCommand("tellraw @a \"§b[MVP§c+§b] Steve §6joined the lobby!\"");
		world.getServer().runCommand("tellraw @a \"§aThis line stays.\"");
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.chat.ChatFilters.hidden - hiddenBefore == 3), "chat filters hid the AFK, Hyperion damage and lobby join lines");
		VisualSmokeTest.shot(ctx, "extra_19_chat_filtered");

		edit(ctx, cfg -> {
			cfg.combat.particleLimiter = true;
			cfg.combat.hideExplosions = true;
			cfg.combat.hiddenParticles = "heart";
		});
		long skippedBefore = ctx.computeOnClient(mc -> dev.skyvisuals.world.ParticleLimiter.skipped);
		world.getServer().runCommand("execute at @p run particle minecraft:explosion ~3 ~1 ~ 1 1 1 0 10 force");
		world.getServer().runCommand("execute at @p run particle minecraft:heart ~3 ~1 ~ 1 1 1 0 10 force");
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.world.ParticleLimiter.skipped - skippedBefore >= 20), "the particle limiter hid explosion and heart particles");

		world.getServer().runCommand("gamemode survival @p");
		edit(ctx, cfg -> cfg.combat.hurtTilt = 0.0F);
		world.getServer().runCommand("damage @p 1 minecraft:generic");
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_20_hurt_no_tilt");
		world.getServer().runCommand("gamemode creative @p");
		world.getServer().runCommand("effect give @p minecraft:instant_health 1 5");
	}

	/** Frame rate with no frame cap: in the world, on every settings page and in the wardrobe (printed for comparison). */
	static void menuFrameRates(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			mc.options.framerateLimit().set(260);
			mc.options.enableVsync().set(false);
		});
		ctx.setScreen(() -> null);
		ctx.waitTicks(40);
		System.out.println("[skyvisuals-gametest] fps world: " + ctx.computeOnClient(mc -> mc.getFps()));
		for (dev.skyvisuals.settings.Tab t : dev.skyvisuals.settings.Tab.values()) {
			dev.skyvisuals.settings.Category c = t.sections.getFirst();
			ctx.setScreen(() -> new dev.skyvisuals.ui.SettingsScreen(null, c));
			ctx.waitTicks(40);
			System.out.println("[skyvisuals-gametest] fps settings " + c + ": " + ctx.computeOnClient(mc -> mc.getFps()));
		}
		ctx.setScreen(() -> new dev.skyvisuals.ui.WardrobeScreen(null));
		ctx.waitTicks(40);
		System.out.println("[skyvisuals-gametest] fps wardrobe: " + ctx.computeOnClient(mc -> mc.getFps()));
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> mc.options.framerateLimit().set(60));
	}

	/**
	 * The account switcher: clicking your name tag opens it, "Add account" gets a real sign-in code from Microsoft (no
	 * account data is sent), and switching back to the launcher account replaces the game's account pieces.
	 */
	private static void accountSwitcher(ClientGameTestContext ctx) {
		int[] tag = ctx.computeOnClient(mc -> ((MainMenuScreen) mc.gui.screen()).nameTag());
		check(tag[2] > 0, "your name tag is shown");
		double scale = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos((tag[0] + tag[2] / 2.0) * scale, (tag[1] + 6) * scale);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_15e_name_tag_hover");
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_15f_account_switcher");
		java.util.List<dev.skyvisuals.account.Accounts.Entry> entries = ctx.computeOnClient(mc -> dev.skyvisuals.account.Accounts.entries());
		check(entries.size() >= 1 && entries.stream().anyMatch(dev.skyvisuals.account.Accounts.Entry::current), "the switcher lists the current account");

		ctx.runOnClient(mc -> dev.skyvisuals.account.Accounts.add());
		for (int i = 0; i < 200 && ctx.computeOnClient(mc -> dev.skyvisuals.account.Accounts.code() == null
			&& dev.skyvisuals.account.Accounts.phase() != dev.skyvisuals.account.Accounts.Phase.FAILED); i++) ctx.waitTicks(1);
		String userCode = ctx.computeOnClient(mc -> {
			var c = dev.skyvisuals.account.Accounts.code();
			return c == null ? "" : c.userCode();
		});
		System.out.println("[skyvisuals-gametest] sign-in code shown: " + !userCode.isEmpty() + " / " + dev.skyvisuals.account.Accounts.message());
		check(!userCode.isEmpty(), "Add account shows a Microsoft sign-in code (" + dev.skyvisuals.account.Accounts.message() + ")");
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_15g_account_sign_in_code");
		ctx.runOnClient(mc -> dev.skyvisuals.account.Accounts.cancel());

		// pretend another account is active, then switch back to the launcher one through the panel's own path
		net.minecraft.client.User launcher = ctx.computeOnClient(mc -> mc.getUser());
		ctx.runOnClient(mc -> ((dev.skyvisuals.mixin.MinecraftAccountAccessor) mc).skyvisuals$setUser(new net.minecraft.client.User(
			"Someone", java.util.UUID.fromString("853c80ef-3c37-49fd-aa49-938b674adae6"), "0", java.util.Optional.empty(), java.util.Optional.empty())));
		check(ctx.computeOnClient(mc -> mc.getUser().getName().equals("Someone")), "the game's account can be replaced");
		ctx.runOnClient(mc -> dev.skyvisuals.account.Accounts.entries().stream().filter(e -> !e.current()).findFirst()
			.ifPresent(dev.skyvisuals.account.Accounts::switchTo));
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> mc.getUser() == launcher), "switching back restores the launcher account");
		check(ctx.computeOnClient(mc -> dev.skyvisuals.account.Accounts.phase() == dev.skyvisuals.account.Accounts.Phase.DONE), "the switch reports done");
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "extra_15h_account_switched_back");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		ctx.waitTicks(2);
	}

	/** After the world closed: the title screen is replaced by the themed menu when enabled. */
	static void mainMenu(ClientGameTestContext ctx) {
		edit(ctx, cfg -> {
			cfg.mainMenu.enabled = true;
			cfg.mainMenu.quickJoinServer = "mc.hypixel.net";
		});
		ctx.setScreen(TitleScreen::new);
		ctx.waitTicks(10);
		String shown = ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen()));
		check(shown.contains("MainMenuScreen"), "the title screen is replaced by the custom main menu (" + shown + ")");
		VisualSmokeTest.shot(ctx, "extra_15_main_menu_silhouettes");
		ctx.waitTicks(62);
		VisualSmokeTest.shot(ctx, "extra_15a_main_menu_revealing");
		ctx.waitTicks(110);
		int fps = ctx.computeOnClient(mc -> mc.getFps());
		System.out.println("[skyvisuals-gametest] main menu fps: " + fps);
		check(fps >= 10, "the main menu runs smoothly (" + fps + " fps)");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "extra_15b_main_menu_idle_hover");
		ctx.runOnClient(mc -> ((MainMenuScreen) mc.gui.screen()).poke());
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "extra_15c_main_menu_hop");
		ctx.getInput().setCursorPos(5, ctx.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight()) - 5);
		ctx.waitTicks(30);
		VisualSmokeTest.shot(ctx, "extra_15d_main_menu_looking_down");
		accountSwitcher(ctx);
		edit(ctx, cfg -> cfg.mainMenu.enabled = false);
		ctx.setScreen(TitleScreen::new);
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen), "with the option off the vanilla title screen shows");
	}
}
