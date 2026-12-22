package dev.skyvisuals.gametest;

import dev.skyvisuals.skyblock.DungeonFloor;
import dev.skyvisuals.skyblock.DungeonParty;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import static dev.skyvisuals.gametest.VisualSmokeTest.check;

/**
 * Floor 7 Wither King room extras on a stand-in of the room (cauldrons and dragon areas at the real coordinates): the
 * Job Application with the party written in, Necron's resignation letter and the dragon spawn timers. The sidebar
 * and tab list are faked with scoreboard teams, so the real detection runs.
 */
final class RelicSignChecks {
	private RelicSignChecks() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var s = world.getServer();
		s.runCommand("time set 18000");
		s.runCommand("fill 35 6 23 73 6 71 minecraft:deepslate_tiles");
		s.runCommand("fill 35 7 23 73 18 71 minecraft:air");
		s.runCommand("fill 35 19 23 73 30 71 minecraft:air");
		for (int x = 38; x <= 70; x += 8) for (int z = 26; z <= 70; z += 8) s.runCommand("setblock " + x + " 6 " + z + " minecraft:sea_lantern");
		String[][] relics = { { "49", "44", "lime" }, { "51", "42", "red" }, { "54", "41", "purple" }, { "57", "42", "orange" }, { "59", "44", "light_blue" } };
		for (String[] r : relics) {
			s.runCommand("setblock " + r[0] + " 6 " + r[1] + " minecraft:" + r[2] + "_concrete");
			s.runCommand("setblock " + r[0] + " 7 " + r[1] + " minecraft:cauldron");
		}
		s.runCommand("tp @p 54.5 7 60.5 180 -18");
		ctx.waitTicks(25);
		check(!ctx.computeOnClient(DungeonFloor::inWitherKingRoom), "outside a dungeon the Wither King extras stay hidden");

		// fake sidebar ("The Catacombs (M7)") and tab list entry ("[312] <you> (Mage XLV)")
		s.runCommand("scoreboard objectives add svsb dummy \"SKYBLOCK\"");
		s.runCommand("scoreboard objectives setdisplay sidebar svsb");
		s.runCommand("team add svfloor");
		s.runCommand("team modify svfloor prefix \" ⏣ The Catacombs (M7) \"");
		s.runCommand("scoreboard players set svf svsb 1");
		s.runCommand("team join svfloor svf");
		s.runCommand("team add svparty");
		s.runCommand("team modify svparty prefix \"[312] \"");
		s.runCommand("team modify svparty suffix \" ♲ (Mage XLV)\"");
		s.runCommand("team join svparty @p");
		ctx.runOnClient(mc -> DungeonParty.rememberCatacombs(mc.getUser().getName(), 42.6));
		ctx.waitTicks(25);
		world.getConnection().waitForChunksRender();
		check(ctx.computeOnClient(DungeonFloor::inWitherKingRoom), "the fake M7 sidebar puts you in the Wither King room");
		check(ctx.computeOnClient(mc -> {
			var party = DungeonParty.members(mc);
			return party.size() == 1 && party.get(0).cls().equals("Mage") && party.get(0).level() == 45;
		}), "the tab list entry is read as a level 45 Mage");
		VisualSmokeTest.shot(ctx, "relic_sign_front");
		VisualSmokeTest.edit(ctx, cfg -> {
			cfg.dungeons.partyDashboard = true;
			cfg.skyblock.sessionTracker = true;
		});
		s.runCommand("team add svpurse");
		s.runCommand("team modify svpurse prefix \"Purse: 1,00\"");
		s.runCommand("scoreboard players set 0 svsb 2");
		s.runCommand("team join svpurse 0");
		ctx.waitTicks(26);
		s.runCommand("tellraw @a \"You are now ready! (1/5)\"");
		s.runCommand("team modify svpurse prefix \"Purse: 1,35\"");
		ctx.waitTicks(22);
		check(ctx.computeOnClient(mc -> {
			var party = dev.skyvisuals.skyblock.SkySession.PARTY;
			return !party.members().isEmpty() && party.status(party.members().getFirst()).equals("Ready")
				&& party.members().getFirst().cls().equals("Mage");
		}), "party dashboard joins class and readiness");
		check(ctx.computeOnClient(mc -> dev.skyvisuals.skyblock.SkySession.stats().net() == 3500), "purse delta reaches the session HUD");
		VisualSmokeTest.shot(ctx, "session_and_party");
		s.runCommand("scoreboard players reset 0 svsb");
		s.runCommand("team remove svpurse");
		VisualSmokeTest.edit(ctx, cfg -> {
			cfg.dungeons.partyDashboard = false;
			cfg.skyblock.sessionTracker = false;
		});
		s.runCommand("tp @p 54.5 7 47.5 180 -30");
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "relic_sign_close_party_row");

		// Necron's last words: the letter floats over the nearest wither, facing you
		s.runCommand("summon minecraft:wither 62 9 56 {NoAI:1b,Invulnerable:1b,Silent:1b}");
		s.runCommand("tellraw @a \"[BOSS] Necron: All this, for nothing...\"");
		s.runCommand("tp @p 54.5 7 66.5 220 -20");
		ctx.waitTicks(10);
		VisualSmokeTest.shot(ctx, "necron_two_weeks_notice");
		s.runCommand("kill @e[type=wither]");

		// dragon areas from above the room, then flames at the red statue start its countdown
		s.runCommand("tp @p 54.5 45 178 180 12");
		ctx.waitTicks(15);
		VisualSmokeTest.shot(ctx, "dragon_boxes");
		for (int i = 0; i < 3; i++) s.runCommand("particle minecraft:flame 27 18 59 2 2 2 0 20 force");
		ctx.waitTicks(20);
		VisualSmokeTest.shot(ctx, "dragon_red_spawning");

		// Floor 6: a flower pot where a terracotta died starts its respawn countdown
		s.runCommand("team modify svfloor prefix \" ⏣ The Catacombs (F6) \"");
		s.runCommand("tp @p 54.5 7 60.5 180 10");
		ctx.waitTicks(25);
		s.runCommand("setblock 54 7 55 minecraft:flower_pot");
		s.runCommand("setblock 50 7 35 minecraft:potted_dead_bush");
		s.runCommand("summon minecraft:zombie 50.5 7.4 35.5 {NoAI:1b,Silent:1b}");
		ctx.waitTicks(10);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.world.TerracottaTimers.active() == 2), "flower pots in the F6 boss room start terracotta timers (empty or planted)");
		VisualSmokeTest.shot(ctx, "terracotta_timer");
		s.runCommand("setblock 54 7 55 minecraft:potted_dead_bush");
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.world.TerracottaTimers.active() == 2), "a counting pot that changes keeps its timer");
		s.runCommand("tp @p -60 7 60.5");
		ctx.waitTicks(5);
		s.runCommand("setblock 52 7 45 minecraft:flower_pot");
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> dev.skyvisuals.world.TerracottaTimers.active() == 2), "outside the boss room a pot starts nothing");
		s.runCommand("tp @p 54.5 7 60.5 180 10");
		s.runCommand("setblock 54 7 55 minecraft:air");
		s.runCommand("setblock 50 7 35 minecraft:air");
		s.runCommand("setblock 52 7 45 minecraft:air");
		s.runCommand("kill @e[type=zombie]");

		// the !stats card in chat
		ctx.runOnClient(mc -> mc.gui.hud.getChat().addClientSystemMessage(dev.skyvisuals.commands.StatsCard.of(
			new dev.skyvisuals.commands.SkyblockStats.Result("Steve", "Apple", 47.3, java.util.Map.of("FARMING", 60, "MINING", 55, "COMBAT", 60,
				"FORAGING", 50, "FISHING", 45, "ENCHANTING", 60, "ALCHEMY", 50, "TAMING", 60, "CARPENTRY", 50), 54.4, null, null, null, null),
			java.util.List.of("Necron's Helmet", "Necron's Chestplate", "Necron's Leggings", "Necron's Boots"),
			java.util.List.of("Gauntlet of Contagion", "Wither Cloak"))));
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "stats_card");
		ctx.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			mc.gui.hud.getChat().addClientSystemMessage(dev.skyvisuals.commands.CataCalc.card("Apple", new dev.skyvisuals.commands.SkyblockStats.Dungeons(
				1_250_000, java.util.Map.of("F5", 40, "F6", 25, "F7", 12, "M1", 5, "M2", 1, "M3", 1)), 30));
		});
		ctx.waitTicks(3);
		VisualSmokeTest.shot(ctx, "calccata_card");

		s.runCommand("team remove svfloor");
		s.runCommand("team remove svparty");
		s.runCommand("scoreboard objectives remove svsb");
		s.runCommand("time set 6000");
		s.runCommand("tp @p 0 -60 0");
	}
}
