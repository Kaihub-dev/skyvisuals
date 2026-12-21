package dev.skyvisuals.gametest;

import dev.skyvisuals.hud.HudLayout;
import dev.skyvisuals.mixin.BossOverlayAccessor;
import dev.skyvisuals.settings.Category;
import dev.skyvisuals.skyblock.SlayerEncounter;
import dev.skyvisuals.ui.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import java.util.List;
import java.util.UUID;

import static dev.skyvisuals.gametest.VisualSmokeTest.*;

final class SlayerChecks {
	private static final String BAR = "[Lv655] ☠ Voidgloom Seraph IV 68.3M/210M❤";

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		edit(ctx, cfg -> cfg.skyblock.slayerHealth = true);
		check(ctx.computeOnClient(mc -> {
			var types = List.of(EntityTypes.ZOMBIE, EntityTypes.SPIDER, EntityTypes.WOLF, EntityTypes.BLAZE, EntityTypes.ENDERMAN, EntityTypes.ZOMBIE);
			var names = List.of("Atoned Horror", "Primordial Broodfather", "Sven Packmaster", "Inferno Demonlord", "Voidgloom Seraph", "Riftstalker Bloodfiend");
			for (int i = 0; i < types.size(); i++) {
				var mob = types.get(i).create(mc.level, EntitySpawnReason.COMMAND);
				mob.setId(900100 + i);
				var renderer = mc.getEntityRenderDispatcher().getRenderer(mob);
				if (((LivingEntityRenderState) renderer.createRenderState(mob, 0)).scale != 1F) return false;
				mob.setCustomName(Component.literal(names.get(i)));
				if (((LivingEntityRenderState) renderer.createRenderState(mob, 0)).scale != 1.5F || mob.getScale() != 1F) return false;
			}
			return true;
		}), "Slayer render scale applies to all six boss names and leaves ordinary mobs alone");

		var server = world.getServer();
		server.runCommand("execute at @p run summon minecraft:text_display ~3 ~ ~ {Tags:[\"sv_slayer_label\"],text:\"" + BAR + "\"}");
		ctx.waitTicks(10);
		check(ctx.computeOnClient(mc -> {
			var mob = EntityTypes.ENDERMAN.create(mc.level, EntitySpawnReason.COMMAND);
			mob.setId(901000);
			mob.setPos(mc.player.position().add(3, 0, 0));
			mc.level.addEntity(mob);
			try {
				SlayerEncounter.scan(mc);
				return SlayerEncounter.isBoss(mob) && SlayerEncounter.current() != null
					&& SlayerEncounter.current().reading().hp() == 68300000;
			} finally {
				mc.level.removeEntity(mob.getId(), Entity.RemovalReason.DISCARDED);
			}
		}), "text display at foot height links the named boss to its model");
		server.runCommand("kill @e[tag=sv_slayer_label]");
		ctx.waitTicks(14);
		UUID id = UUID.randomUUID();
		ctx.runOnClient(mc -> {
			var bars = ((BossOverlayAccessor) mc.gui.hud.getBossOverlay()).skyvisuals$events();
			bars.put(id, new LerpingBossEvent(id, Component.literal(BAR), .325F, BossEvent.BossBarColor.PURPLE,
				BossEvent.BossBarOverlay.PROGRESS, false, false, false));
		});
		ctx.waitTicks(6);
		check(ctx.computeOnClient(mc -> SlayerEncounter.current() != null && SlayerEncounter.current().reading().max() == 210000000),
			"Slayer HUD reads the boss bar without an overhead label");
		// Side by side at the same distance. The left model has a separate boss label.
		ctx.getInput().lookAt(-90F, -5F);
		ctx.runOnClient(mc -> {
			var pos = mc.player.position().add(7, 0, -1.6);
			for (int i = 0; i < 2; i++) {
				var mob = EntityTypes.ENDERMAN.create(mc.level, EntitySpawnReason.COMMAND);
				mob.setId(901010 + i);
				mob.setNoGravity(true);
				mob.setPos(pos.add(0, 0, i * 3.2));
				mob.setYRot(90);
				mob.setYHeadRot(90);
				mob.setYBodyRot(90);
				mc.level.addEntity(mob);
			}
			for (int i = 0; i < 2; i++) {
				var tag = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, pos.x, pos.y + 3 + i * .4, pos.z);
				tag.setId(901012 + i);
				tag.setNoGravity(true);
				tag.setInvisible(true);
				tag.setCustomName(Component.literal(i == 0 ? BAR : "03:30 YOUR SLAYER BOSS"));
				mc.level.addEntity(tag);
			}
		});
		ctx.waitTicks(8);
		check(ctx.computeOnClient(mc -> {
			var boss = (net.minecraft.world.entity.LivingEntity) mc.level.getEntity(901010);
			var other = (net.minecraft.world.entity.LivingEntity) mc.level.getEntity(901011);
			var renderer = mc.getEntityRenderDispatcher().getRenderer(boss);
			return ((LivingEntityRenderState) renderer.createRenderState(boss, 0)).scale == 1.5F
				&& ((LivingEntityRenderState) renderer.createRenderState(other, 0)).scale == 1
				&& SlayerEncounter.current().timer().equals("03:30");
		}), "a stacked timer and boss label scale only the correct Enderman");
		ctx.waitTicks(18);
		shot(ctx, "slayer_health");
		ctx.setScreen(() -> new SettingsScreen(null, Category.SLAYERS));
		ctx.waitTicks(6);
		shot(ctx, "slayer_settings");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			for (int i = 0; i < 4; i++) mc.level.removeEntity(901010 + i, Entity.RemovalReason.DISCARDED);
		});
		ctx.getInput().lookAt(-90F, -10F);
		edit(ctx, cfg -> cfg.skyblock.slayerCompact = true);
		ctx.runOnClient(mc -> {
			HudLayout.SLAYER_HEALTH.setOffset(-10, -50);
			((BossOverlayAccessor) mc.gui.hud.getBossOverlay()).skyvisuals$events().get(id)
				.setName(Component.literal("Voidgloom Seraph IV 42 Hits"));
		});
		ctx.waitTicks(6);
		check(ctx.computeOnClient(mc -> SlayerEncounter.current().reading().phase().contains("42 hits")
			&& HudLayout.SLAYER_HEALTH.offsetY() == -50), "compact movable Slayer HUD recognizes a hit shield");
		shot(ctx, "slayer_shield");
		ctx.runOnClient(mc -> {
			HudLayout.SLAYER_HEALTH.reset();
			((BossOverlayAccessor) mc.gui.hud.getBossOverlay()).skyvisuals$events().remove(id);
		});
		ctx.waitTicks(14);
		check(ctx.computeOnClient(mc -> SlayerEncounter.current() == null), "health HUD clears when the boss disappears");
		edit(ctx, cfg -> cfg.skyblock.slayerCompact = cfg.skyblock.slayerHealth = false);
	}
}
