package dev.skyvisuals.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.anim.SwingTracker;
import dev.skyvisuals.chat.ChatTabs;
import dev.skyvisuals.commands.PartyCommands;
import dev.skyvisuals.commands.PartyLeader;
import dev.skyvisuals.commands.CommandKeys;
import dev.skyvisuals.commands.CommandSender;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.settings.Category;
import dev.skyvisuals.settings.StylePreset;
import dev.skyvisuals.ui.LiveApply;
import dev.skyvisuals.ui.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static dev.skyvisuals.gametest.VisualSmokeTest.check;
import static dev.skyvisuals.gametest.VisualSmokeTest.edit;

/** Checks for the second round of features: chat fixes, swing, hotbar animations, themes, command cards. */
final class NewFeatureChecks {
	private NewFeatureChecks() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, StylePreset::apply);
		hypixelStyleMessages(ctx, world);
		fonts(ctx);
		chatTabs(ctx);
		chatInput(ctx);
		swing(ctx);
		hotbar(ctx);
		themes(ctx);
		commands(ctx, world);
		healthHidden(ctx, world);
		edit(ctx, cfg -> {
			SkyVisualsClient.settings().resetAll(cfg);
			cfg.commands.enabled = false;
		});
	}

	// ---- Hypixel-formatted messages through the real network path -----------------------------------------------

	private static int visibleLines(net.minecraft.client.Minecraft mc) {
		try {
			Field f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("trimmedMessages");
			f.setAccessible(true);
			return ((List<?>) f.get(mc.gui.hud.getChat())).size();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void hypixelStyleMessages(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.commands.enabled = true;
			cfg.chat.timestamps = true;
		});
		String me = ctx.computeOnClient(mc -> mc.getUser().getName());
		world.getServer().runCommand("tellraw @a \"§eParty Leader: §b[MVP§c+§b] " + me + " §a●\"");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		int before = sent(ctx);
		// Legacy color codes inside the text, exactly as Hypixel sends party chat. tellraw goes server -> client
		// over the connection, so this exercises the same receive event as a real server.
		world.getServer().runCommand("tellraw @a \"§9Party §8> §a[VIP] 1Vanjkee§f: hello party\"");
		world.getServer().runCommand("tellraw @a \"§7You have §b3,357 §7materials stashed away!\"");
		world.getServer().runCommand("tellraw @a \"\"");
		world.getServer().runCommand("tellraw @a \"§9Party §8> §a[VIP] 1Vanjkee§f: !f7\"");
		ctx.waitTicks(3);
		check(sent(ctx) == before + 1 && ctx.computeOnClient(mc -> CommandSender.lastSent.equals("/joininstance CATACOMBS_FLOOR_SEVEN")),
			"a color-coded party !f7 received from the server runs /joininstance CATACOMBS_FLOOR_SEVEN right away");

		ctx.runOnClient(mc -> ChatTabs.select(ChatTabs.Tab.PARTY));
		ctx.waitTick();
		int party = ctx.computeOnClient(NewFeatureChecks::visibleLines);
		ctx.runOnClient(mc -> ChatTabs.select(ChatTabs.Tab.ALL));
		ctx.waitTick();
		int all = ctx.computeOnClient(NewFeatureChecks::visibleLines);
		check(party == 2, "Party tab shows the 2 color-coded party lines (got " + party + ")");
		check(all >= 4, "All tab shows every line (got " + all + ")");
		ctx.runOnClient(mc -> ChatTabs.select(ChatTabs.Tab.PARTY));
		ctx.setScreen(() -> new ChatScreen("", false));
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "chat_00_party_tab_hypixel_format");
		// Typing in the Party tab goes to party chat; Public sends as typed. The history keeps what was typed.
		String[] outgoing = {""};
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.COMMAND.register(cmd -> outgoing[0] = "/" + cmd);
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.CHAT.register(msg -> outgoing[0] = msg);
		ctx.runOnClient(mc -> ((ChatScreen) mc.gui.screen()).handleChatInput("hello tab", true));
		ctx.waitTicks(2);
		check("/pc hello tab".equals(outgoing[0]), "a line typed in the Party tab is sent as /pc (" + outgoing[0] + ")");
		check(ctx.computeOnClient(mc -> mc.gui.hud.getChat().getRecentChat().getLast().equals("hello tab")), "chat history keeps the typed line");
		ctx.runOnClient(mc -> ChatTabs.select(ChatTabs.Tab.PUBLIC));
		ctx.setScreen(() -> new ChatScreen("", false));
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> ((ChatScreen) mc.gui.screen()).handleChatInput("hello all", true));
		ctx.waitTicks(2);
		check("hello all".equals(outgoing[0]), "the Public tab sends as typed (" + outgoing[0] + ")");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> ChatTabs.select(ChatTabs.Tab.ALL));

		// history beyond vanilla's 100 messages
		ctx.runOnClient(mc -> {
			for (int i = 0; i < 250; i++) mc.gui.hud.getChat().addClientSystemMessage(Component.literal("history line " + i));
		});
		ctx.waitTick();
		check(ctx.computeOnClient(NewFeatureChecks::visibleLines) >= 250, "unlimited history keeps more than 100 messages");
		edit(ctx, cfg -> {
			cfg.commands.enabled = false;
			cfg.chat.timestamps = false;
		});
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
	}

	// ---- font quality -----------------------------------------------------------------------------------------

	private static void fonts(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("§9Party §8> §a[VIP] 1Vanjkee§f: !tps"));
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("§7You have §b3,357 §7materials stashed away!"));
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("§b§l>>> CLICK HERE §r§bto pick them up! <<<"));
		});
		for (int scale : new int[] {2, 3}) {
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(scale);
				mc.resizeGui();
			});
			ctx.waitTicks(40); // font reload after the scale change
			check(ctx.computeOnClient(mc -> dev.skyvisuals.render.FontQuality.lastOversample() == scale),
				"fonts were re-rasterized for GUI scale " + scale);
			ctx.setScreen(() -> new ChatScreen("", false));
			ctx.waitTicks(2);
			VisualSmokeTest.shot(ctx, "font_sans_gui_scale_" + scale);
			ctx.setScreen(() -> null);
		}
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		ctx.waitTicks(40);
	}

	// ---- chat -------------------------------------------------------------------------------------------------

	private static void chatTabs(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Party > Alex: party line")));
		for (int scale = 1; scale <= 4; scale++) {
			int s = scale;
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(s);
				mc.resizeGui();
			});
			ctx.setScreen(() -> new ChatScreen("", false));
			ctx.waitTicks(2);
			clickTab(ctx, ChatTabs.Tab.PARTY);
			check(ctx.computeOnClient(mc -> ChatTabs.current() == ChatTabs.Tab.PARTY), "Party tab responds to a click at GUI scale " + s);
			if (s == 2) VisualSmokeTest.shot(ctx, "chat_01_party_tab_selected");
			clickTab(ctx, ChatTabs.Tab.ALL);
			check(ctx.computeOnClient(mc -> ChatTabs.current() == ChatTabs.Tab.ALL), "All tab responds to a click at GUI scale " + s);
			ctx.setScreen(() -> null);
		}
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
	}

	private static void clickTab(ClientGameTestContext ctx, ChatTabs.Tab tab) {
		double[] pos = ctx.computeOnClient(mc -> {
			ChatTabs.Layout l = ChatTabs.layout(mc.font, mc.getWindow().getGuiScaledHeight());
			int i = tab.ordinal();
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(l.x()[i] + l.w()[i] / 2.0) * scale, (l.y() + ChatTabs.TAB_HEIGHT / 2.0) * scale};
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
	}

	private static EditBox input(net.minecraft.client.Minecraft mc) {
		try {
			Field f = ChatScreen.class.getDeclaredField("input");
			f.setAccessible(true);
			return (EditBox) f.get(mc.gui.screen());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void chatInput(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new ChatScreen("", false));
		ctx.waitTicks(2);
		int[] gui = ctx.computeOnClient(mc -> new int[] {mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(),
			mc.getWindow().getGuiScale(), dev.skyvisuals.chat.ChatStyler.panelRight()});
		check(ctx.computeOnClient(mc -> input(mc).getWidth() < gui[0] - 20), "input box is limited to the chat panel width");
		// click to the right of the panel, on the old full-width input row
		ctx.getInput().setCursorPos((gui[3] + 20) * gui[2], (gui[1] - 8) * gui[2]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
		check(ctx.computeOnClient(mc -> !input(mc).isFocused()), "clicking outside the input unfocuses it");
		ctx.getInput().typeChars("abc");
		ctx.waitTicks(1);
		check(ctx.computeOnClient(mc -> input(mc).getValue().isEmpty()), "an unfocused input takes no typing");
		ctx.getInput().setCursorPos(12 * gui[2], (gui[1] - 8) * gui[2]);
		ctx.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
		check(ctx.computeOnClient(mc -> input(mc).isFocused()), "clicking the input focuses it");
		ctx.getInput().typeChars("hello");
		ctx.waitTicks(1);
		check(ctx.computeOnClient(mc -> input(mc).getValue().equals("hello")), "a focused input takes typing");
		VisualSmokeTest.shot(ctx, "chat_02_input_limited_to_panel");
		ctx.setScreen(() -> null);

		// command suggestion popup and usage hints in the theme
		ctx.setScreen(() -> new ChatScreen("", false));
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> input(mc).setValue(""));
		ctx.getInput().typeChars("/");
		ctx.waitTicks(3);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "chat_03_command_suggestions");
		ctx.getInput().typeChars("time set ");
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "chat_04_command_usage");
		ctx.setScreen(() -> null);
	}

	// ---- swing ------------------------------------------------------------------------------------------------

	private static void swing(ClientGameTestContext ctx) {
		List<Float> smooth = sampleSpamSwing(ctx, true);
		List<Float> vanilla = sampleSpamSwing(ctx, false);
		System.out.println("[skyvisuals-gametest] spam swing, vanilla progress: " + vanilla);
		System.out.println("[skyvisuals-gametest] spam swing, smooth progress:  " + smooth);
		check(restarts(smooth, 0.5F) == 0 && restarts(smooth, 0.8F) > 0,
			"smooth swing restarts only from its second half (vanilla restarted " + restarts(vanilla, 0.8F) + " times)");
		ctx.waitTicks(8);
		check(ctx.computeOnClient(mc -> SwingTracker.visualAttackAnim(mc.player.getAttackAnim(0.5F), 0.5F)) == 0, "no swing plays after the clicking stops");
	}

	/** Attack every 2 ticks for 30 ticks and record the first-person swing progress each tick. */
	private static List<Float> sampleSpamSwing(ClientGameTestContext ctx, boolean smooth) {
		edit(ctx, cfg -> cfg.animations.smoothSwing = smooth);
		ctx.waitTicks(10);
		List<Float> out = new ArrayList<>();
		for (int t = 0; t < 30; t++) {
			if (t % 2 == 0) ctx.runOnClient(mc -> mc.player.swing(InteractionHand.MAIN_HAND));
			ctx.waitTick();
			out.add(ctx.computeOnClient(mc -> SwingTracker.visualAttackAnim(mc.player.getAttackAnim(0.5F), 0.5F)));
		}
		return out;
	}

	/** A restart is the progress dropping back while the swing was not yet at {@code before} (near its end). */
	private static int restarts(List<Float> p, float before) {
		int n = 0;
		for (int i = 1; i < p.size(); i++) if (p.get(i) < p.get(i - 1) && p.get(i - 1) < before && p.get(i - 1) > 0) n++;
		return n;
	}

	// ---- hotbar -----------------------------------------------------------------------------------------------

	private static void hotbar(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(2));
		ctx.waitTicks(2);
		VisualSmokeTest.shot(ctx, "hotbar_01_slide_and_popup_fading_in");
		ctx.waitTicks(8);
		VisualSmokeTest.shot(ctx, "hotbar_02_popup_holding");
		ctx.waitTicks(30);
		VisualSmokeTest.shot(ctx, "hotbar_03_popup_gone");
	}

	// ---- themes -----------------------------------------------------------------------------------------------

	private static void themes(ClientGameTestContext ctx) {
		for (ThemePalette t : ThemePalette.values()) {
			edit(ctx, cfg -> t.applyTo(cfg));
			ctx.setScreen(() -> new SettingsScreen(null, Category.THEME));
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "theme_" + t.name().toLowerCase(java.util.Locale.ROOT) + "_settings");
			ctx.setScreen(() -> null);
			ctx.waitTicks(3);
			VisualSmokeTest.shot(ctx, "theme_" + t.name().toLowerCase(java.util.Locale.ROOT) + "_world");
		}
		edit(ctx, cfg -> ThemePalette.SUNSET.applyTo(cfg));
		ctx.setScreen(() -> new SettingsScreen(null, Category.ANIMATIONS));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "settings_animations");
		ctx.setScreen(() -> null);
	}

	// ---- commands ---------------------------------------------------------------------------------------------

	private static int sent(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> CommandSender.sentCount);
	}

	private static void bind(ClientGameTestContext ctx, java.util.function.Supplier<KeyMapping> key, String keyName) {
		ctx.runOnClient(mc -> {
			key.get().setKey(InputConstants.getKey(keyName));
			KeyMapping.resetMapping();
		});
	}


	private static void sendAndWait(ClientGameTestContext ctx, TestSingleplayerContext world, String line) {
		world.getServer().runCommand("tellraw @a \"" + line + "\"");
		ctx.waitTicks(4);
	}

	private static void commands(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> {
			cfg.commands.enabled = true;
			cfg.commands.hypixelApiKey = "";
			cfg.commands.globalCooldownSeconds = 1.0F;
			cfg.commands.perPlayerCooldownSeconds = 3.0F;
		});
		ctx.waitTicks(25);
		String me = ctx.computeOnClient(mc -> mc.getUser().getName());
		// leader not known yet: ask with /pl, then run the command once the answer names you
		ctx.runOnClient(mc -> PartyLeader.forget());
		int asked = sent(ctx);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] Hal§f: !m2");
		check(sent(ctx) == asked + 1 && last(ctx).equals("/pl"), "with the leader unknown, a party !m2 first asks /pl");
		sendAndWait(ctx, world, "§eParty Leader: §b[MVP§c+§b] " + me + " §a●");
		ctx.waitTicks(15);
		check(sent(ctx) == asked + 2 && last(ctx).equals("/joininstance MASTER_CATACOMBS_FLOOR_TWO"), "and runs it once /pl names you leader");
		ctx.waitTicks(25);
		int base = sent(ctx);

		sendAndWait(ctx, world, "§9Party §8> §a[VIP] 1Vanjkee§f: !m1");
		check(sent(ctx) == base + 1 && last(ctx).equals("/joininstance MASTER_CATACOMBS_FLOOR_ONE"), "!m1 runs its command immediately");
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] 1Vanjkee§f: !f1");
		check(sent(ctx) == base + 1, "the same player within 3 s is rate limited");
		ctx.waitTicks(45);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] 1Vanjkee§f: !f1");
		check(sent(ctx) == base + 2 && last(ctx).equals("/joininstance CATACOMBS_FLOOR_ONE"), "!f1 after the cooldown runs its command");
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §b[MVP§c+§b] soul_fire_§f: !tps");
		check(sent(ctx) == base + 3 && last(ctx).startsWith("/pc TPS: "), "!tps answers in party chat");
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] Bob§f: !k5");
		check(sent(ctx) == base + 4 && last(ctx).equals("/joininstance KUUDRA_INFERNAL"), "!k5 runs the Kuudra command");
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] Carl§f: !dt food break");
		check(ctx.computeOnClient(mc -> PartyCommands.bannerShown()) && sent(ctx) == base + 4, "!dt shows the banner and sends nothing");
		VisualSmokeTest.shot(ctx, "commands_01_dt_banner");
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] Dan§f: !stats Notch");
		check(sent(ctx) == base + 4, "!stats without an API key sends nothing (shows a local hint)");
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§aGuild > Eve: !f7");
		check(sent(ctx) == base + 4, "non-party lines are ignored");
		sendAndWait(ctx, world, "§eThe party was transferred to §a[VIP] Fay §eby §b[MVP§c+§b] " + me);
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] Fay§f: !f3");
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] Gus§f: !warp");
		check(sent(ctx) == base + 4, "instance and warp commands are ignored when you are not party leader");
		sendAndWait(ctx, world, "§eParty Leader: §b[MVP§c+§b] " + me + " §a●");

		edit(ctx, cfg -> {
			cfg.commands.whitelistEnabled = true;
			cfg.commands.whitelist = "1Vanjkee";
		});
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§9Party §8> §a[VIP] Eve§f: !f2");
		check(sent(ctx) == base + 4, "whitelist ignores other players");
		edit(ctx, cfg -> cfg.commands.whitelistEnabled = false);

		bind(ctx, () -> CommandKeys.INSTANCE.get("m7"), "key.keyboard.j");
		ctx.getInput().pressKey(GLFW.GLFW_KEY_J);
		ctx.waitTicks(3);
		check(sent(ctx) == base + 5 && last(ctx).equals("/joininstance MASTER_CATACOMBS_FLOOR_SEVEN"), "the M7 keybind sends its command once");
		bind(ctx, () -> CommandKeys.requeue, "key.keyboard.u");
		ctx.waitTicks(15);
		ctx.getInput().pressKey(GLFW.GLFW_KEY_U);
		ctx.waitTicks(3);
		check(sent(ctx) == base + 6 && last(ctx).equals("/instancerequeue"), "the requeue key sends /instancerequeue");

		// auto requeue: the end of a run sends it once, after the delay, however many end lines arrive
		edit(ctx, cfg -> cfg.commands.autoRequeueDelaySeconds = 1.0F);
		ctx.waitTicks(25);
		// Carl's !dt from earlier: this run end posts it in party chat and does not requeue
		check(ctx.computeOnClient(mc -> PartyCommands.downtimeRequests()) == 1, "!dt is remembered until the run ends");
		sendAndWait(ctx, world, "§e                             > EXTRA STATS <");
		ctx.waitTicks(40);
		check(sent(ctx) == base + 7 && last(ctx).equals("/pc Down time needed by Carl : food break"), "after a !dt the run end posts who needs downtime");
		check(ctx.computeOnClient(mc -> PartyCommands.downtimeRequests()) == 0, "and forgets it");
		VisualSmokeTest.shot(ctx, "commands_01b_dt_run_end");
		base++;
		ctx.waitTicks(25);
		sendAndWait(ctx, world, "§e                             > EXTRA STATS <");
		sendAndWait(ctx, world, "§c                               DEFEAT");
		check(sent(ctx) == base + 6, "auto requeue waits for its delay");
		ctx.waitTicks(30);
		check(sent(ctx) == base + 7 && last(ctx).equals("/instancerequeue"), "the end of a run requeues once by itself");
		ctx.waitTicks(30);
		check(sent(ctx) == base + 7, "and only once");

		// a player leaves during the run (Hypixel frames it between separator lines): this run end must not requeue
		sendAndWait(ctx, world, "§9§m-----------------------------§r\\n§e[VIP] Bob §ehas left the party.\\n§9§m-----------------------------");
		check(ctx.computeOnClient(mc -> PartyCommands.leftThisInstance()) == 1, "a framed party leave message is recognized");
		sendAndWait(ctx, world, "§e                             > EXTRA STATS <");
		ctx.waitTicks(40);
		check(sent(ctx) == base + 7, "after someone left the party, the run end does not requeue");
		// someone fills the spot again: requeue works as normal
		sendAndWait(ctx, world, "§e[MVP+] Dan §ejoined the party.");
		check(ctx.computeOnClient(mc -> PartyCommands.leftThisInstance()) == 0, "a join fills the spot again");

		ctx.setScreen(() -> new SettingsScreen(null, Category.COMMANDS));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "commands_02_settings");
		ctx.setScreen(() -> null);
		for (KeyMapping k : CommandKeys.all()) ctx.runOnClient(mc -> k.setKey(InputConstants.UNKNOWN));
		ctx.runOnClient(mc -> KeyMapping.resetMapping());
		VisualSmokeTest.shot(ctx, "commands_03_chat_after_replies");
	}

	private static String last(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> CommandSender.lastSent);
	}

	private static void healthHidden(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @p");
		edit(ctx, cfg -> {
			cfg.hud.healthStyle = dev.skyvisuals.config.SkyVisualsConfig.StatStyle.DISABLED;
			cfg.hud.hungerStyle = dev.skyvisuals.config.SkyVisualsConfig.StatStyle.DISABLED;
		});
		ctx.waitTicks(5);
		VisualSmokeTest.shot(ctx, "hud_health_hunger_disabled");
		world.getServer().runCommand("gamemode creative @p");
	}
}
