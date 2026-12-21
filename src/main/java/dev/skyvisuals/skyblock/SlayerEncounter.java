package dev.skyvisuals.skyblock;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.mixin.BossOverlayAccessor;
import dev.skyvisuals.mixin.HudAccessor;
import dev.skyvisuals.mixin.TextDisplayAccessor;
import dev.skyvisuals.skyblock.SlayerBoss.Reading;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Correlates the server's boss bar with labels and mobs on the client thread. */
public final class SlayerEncounter {
	public record Fight(Reading reading, String timer, double distance, double damagePerSecond) {}
	private record Label(Entity entity, String text, Reading reading) {}
	private record Sample(long time, double health) {}
	private static final Set<UUID> scaled = new HashSet<>();
	private static final ArrayDeque<Sample> samples = new ArrayDeque<>();
	private static Fight fight;
	private static UUID focus;
	private static long start, lastSeen, lastPing;
	private static int world;
	private static boolean seraph;

	private SlayerEncounter() {}

	public static Fight current() { return fight; }
	public static boolean seraphNearby() { return seraph; }

	public static void clear() {
		scaled.clear();
		seraph = false;
		endFight();
	}

	private static void endFight() {
		fight = null;
		focus = null;
		samples.clear();
		lastSeen = lastPing = 0;
	}

	private static boolean matches(Entity e, SlayerBoss boss) {
		var type = e.getType();
		return switch (boss) {
			case ZOMBIE -> type == EntityTypes.ZOMBIE || type == EntityTypes.ZOMBIE_VILLAGER || type == EntityTypes.GIANT;
			case SPIDER -> type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER;
			case WOLF -> type == EntityTypes.WOLF;
			case ENDERMAN -> type == EntityTypes.ENDERMAN;
			case BLAZE -> type == EntityTypes.BLAZE;
			case VAMPIRE -> type == EntityTypes.ZOMBIE || type == EntityTypes.ZOMBIE_VILLAGER
				|| (e instanceof Player p && p != Minecraft.getInstance().player
					&& unlisted(p));
		};
	}

	private static boolean unlisted(Player p) {
		var connection = Minecraft.getInstance().getConnection();
		if (connection == null) return false;
		var info = connection.getPlayerInfo(p.getUUID());
		return info == null || !connection.getListedOnlinePlayers().contains(info);
	}

	public static boolean isBoss(LivingEntity mob) {
		if (scaled.contains(mob.getUUID())) return true;
		if (mob instanceof ArmorStand || !mob.hasCustomName()) return false;
		Reading direct = SlayerBoss.parse(mob.getCustomName().getString());
		return direct != null && matches(mob, direct.boss());
	}

	private static LivingEntity match(Label label, SlayerBoss boss, List<LivingEntity> candidates) {
		Entity tag = label.entity;
		if (tag instanceof LivingEntity self && matches(self, boss)) return self;
		if (!(tag instanceof ArmorStand || tag instanceof Display.TextDisplay)) return null;
		LivingEntity nearest = null;
		double best = Double.MAX_VALUE;
		for (LivingEntity mob : candidates) {
			if (!matches(mob, boss)) continue;
			if (tag.isPassengerOfSameVehicle(mob)) return mob;
			double dx = tag.getX() - mob.getX(), dz = tag.getZ() - mob.getZ(), dy = tag.getY() - mob.getY();
			double horizontal = dx * dx + dz * dz;
			// A text display can sit at the mob's feet and translate its text up in the display transform.
			if (horizontal > 2.25 || dy < -1 || dy > mob.getBbHeight() + 3.5) continue;
			double vertical = Math.min(Math.abs(dy), Math.abs(dy - mob.getBbHeight()));
			double score = horizontal + .12 * vertical * vertical;
			if (score < best) {
				nearest = mob;
				best = score;
			}
		}
		return nearest;
	}

	private static void mark(LivingEntity mob, SlayerBoss boss) {
		scaled.add(mob.getUUID());
		if (boss == SlayerBoss.SPIDER) {
			// Broodfather can be a cave spider riding a spider.
			if (mob.getVehicle() instanceof LivingEntity mount && matches(mount, boss)) scaled.add(mount.getUUID());
			for (Entity rider : mob.getPassengers()) if (matches(rider, boss)) scaled.add(rider.getUUID());
		}
	}

	private static boolean nearby(Entity a, Entity b) {
		double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz <= 2.25 && Math.abs(a.getY() - b.getY()) < 5.5;
	}

	private static Reading bar(Minecraft mc) {
		var overlay = (BossOverlayAccessor) mc.gui.hud.getBossOverlay();
		for (var event : overlay.skyvisuals$events().values()) {
			Reading r = SlayerBoss.parse(event.getName().getString());
			if (r != null) return r;
		}
		return null;
	}

	private static Reading quest(Minecraft mc) {
		Reading quest = null;
		boolean active = false;
		for (String line : Sidebar.lines(mc)) {
			if (line.contains("Slay the boss!")) active = true;
			Reading r = SlayerBoss.parse(line);
			if (r != null) quest = r;
		}
		return active ? quest : null;
	}

	public static void scan(Minecraft mc) {
		if (mc.level == null || mc.player == null) { clear(); return; }
		if (world != System.identityHashCode(mc.level)) {
			world = System.identityHashCode(mc.level);
			clear();
		}
		var cfg = SkyVisualsClient.cfg();
		if (cfg.world.slayerBossScale == 1 && !cfg.skyblock.slayerHealth && !cfg.skyblock.beaconHelper) {
			clear();
			return;
		}
		scaled.clear();
		Reading bar = bar(mc);
		Reading quest = bar == null || cfg.skyblock.slayerQuestOnly ? quest(mc) : null;
		Reading wanted = bar != null ? bar : quest;
		seraph = bar != null && bar.boss() == SlayerBoss.ENDERMAN;
		List<LivingEntity> mobs = new ArrayList<>();
		List<Label> labels = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.player || !e.isAlive() || e.distanceToSqr(mc.player) > 48 * 48) continue;
			if (e instanceof LivingEntity living && !(e instanceof ArmorStand)) mobs.add(living);
			Component name = e instanceof Display.TextDisplay ? ((TextDisplayAccessor) e).skyvisuals$text() : e.getCustomName();
			if (name == null) continue;
			String line = SlayerBoss.clean(name.getString());
			if (line.isBlank()) continue;
			Reading r = SlayerBoss.parseClean(line);
			if (r != null && r.boss() == SlayerBoss.ENDERMAN && e.distanceToSqr(mc.player) < 900) seraph = true;
			labels.add(new Label(e, line, r));
		}

		String user = mc.player.getGameProfile().name();
		Entity selected = null;
		Reading observed = null;
		double best = Double.MAX_VALUE;
		for (Label l : labels) {
			Reading r = l.reading;
			boolean marker = r == null;
			if (marker) {
				if (wanted == null || !(l.text.toUpperCase(Locale.ROOT).contains("SLAYER BOSS")
						|| l.text.equalsIgnoreCase("Spawned by: " + user))) continue;
				// Don't let an offset second line pick a different mob from the main label.
				if (labels.stream().anyMatch(a -> a.reading != null && nearby(l.entity, a.entity))) continue;
				r = wanted;
			}
			LivingEntity mob = match(l, r.boss(), mobs);
			if (mob != null) mark(mob, r.boss());
			if (wanted != null && (wanted.boss() != r.boss() || (!wanted.tier().isBlank()
					&& !r.tier().isBlank() && !wanted.tier().equals(r.tier())))) continue;
			Entity anchor = mob != null ? mob : l.entity;
			double score = anchor.distanceToSqr(mc.player);
			if (anchor.getUUID().equals(focus)) score -= 16;
			if (anchor == mc.crosshairPickEntity) score -= 25;
			for (Label extra : labels) {
				if (!nearby(extra.entity, l.entity)) continue;
				if (extra.text.equalsIgnoreCase("Spawned by: " + user) || extra.text.toUpperCase(Locale.ROOT).contains("YOUR SLAYER BOSS")) score -= 2500;
			}
			if (score < best) {
				selected = anchor;
				observed = r;
				best = score;
			}
		}

		// If only the boss bar is present, require a unique glowing, matching mob. Never scale an entire mob type.
		if (selected == null && bar != null) {
			LivingEntity target = null;
			for (LivingEntity mob : mobs) {
				if (!mob.isCurrentlyGlowing() || !matches(mob, bar.boss()) || mob.distanceToSqr(mc.player) > 24 * 24) continue;
				if (target != null) { target = null; break; }
				target = mob;
			}
			if (target != null) {
				mark(target, bar.boss());
				selected = target;
			}
		}
		if (!cfg.skyblock.slayerHealth) { endFight(); return; }
		long now = Util.getMillis();
		Reading r = bar == null ? observed : bar.supplement(observed);
		if (r == null || (cfg.skyblock.slayerQuestOnly && (quest == null || r.boss() != quest.boss()
				|| (!r.tier().isEmpty() && !quest.tier().isEmpty() && !r.tier().equals(quest.tier()))))) {
			if (now - lastSeen > 500) endFight();
			return;
		}
		String clock = "", signal = r.phase();
		if (selected != null) {
			for (Label l : labels) {
				if (!nearby(selected, l.entity)) continue;
				if (clock.isEmpty()) clock = SlayerBoss.clock(l.text);
				if (signal.isEmpty()) signal = r.boss().signal(l.text);
			}
		}
		// Adds such as pups and egg sacs carry separate labels a few blocks from the boss.
		if (selected != null && signal.isEmpty()) {
			for (Label l : labels) {
				if (l.reading != null || l.entity.distanceToSqr(selected) > 100) continue;
				signal = r.boss().addSignal(l.text);
				if (!signal.isEmpty()) break;
			}
		}
		var hud = (HudAccessor) mc.gui.hud;
		if (hud.skyvisuals$titleTime() > 0) {
			for (Component c : new Component[]{hud.skyvisuals$title(), hud.skyvisuals$subtitle()}) {
				if (c == null) continue;
				String warning = r.boss().signal(SlayerBoss.clean(c.getString()));
				if (!warning.isEmpty()) { signal = warning; break; }
			}
		}
		if (hud.skyvisuals$overlayMessageTime() > 0 && hud.skyvisuals$overlayMessage() != null) {
			String call = r.boss().signal(SlayerBoss.clean(hud.skyvisuals$overlayMessage().getString()));
			if (!call.isEmpty() && signal.isEmpty()) signal = call;
		}
		if (r.boss() == SlayerBoss.ENDERMAN) {
			if (selected instanceof EnderMan eman) {
				if (eman.getCarriedBlock() != null && eman.getCarriedBlock().is(Blocks.BEACON)) signal = "Beacon throw!";
				else if (eman.isPassenger() && r.tier().equals("IV") && signal.isEmpty()) signal = "Dodge beams";
			}
			if (SlayerHelper.beaconCount() > 0) signal = "Beacon!";
		}
		Reading reading = new Reading(r.boss(), r.name(), r.tier(), r.hp(), r.max(), signal);
		update(mc, reading, clock, selected, now);
	}

	private static void update(Minecraft mc, Reading r, String clock, Entity entity, long now) {
		var cfg = SkyVisualsClient.cfg().skyblock;
		boolean newBoss = fight == null || !fight.reading.title().equals(r.title()) || now - lastSeen > 1000
			|| (entity != null && focus != null && !entity.getUUID().equals(focus));
		if (newBoss) {
			start = now;
			samples.clear();
			focus = null;
		} else {
			if (r.max() < 0 && fight.reading.max() > 0) {
				r = new Reading(r.boss(), r.name(), r.tier(), r.hp(), fight.reading.max(), r.phase());
			}
			if (cfg.slayerPing && !r.phase().isEmpty() && !r.phase().equals(fight.reading.phase())
					&& !(r.phase().startsWith("Shield") && fight.reading.phase().startsWith("Shield")) && now - lastPing > 1500) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.4F, .7F));
				lastPing = now;
			}
		}
		lastSeen = now;
		if (entity != null) focus = entity.getUUID();
		if (clock.isEmpty()) clock = "+" + SlayerTracker.time(now - start);
		double rate = -1;
		if (cfg.slayerDps && r.hp() >= 0) {
			while (!samples.isEmpty() && now - samples.getFirst().time > 5000) samples.removeFirst();
			samples.addLast(new Sample(now, r.hp()));
			var first = samples.getFirst();
			if (now - first.time >= 1000) rate = Math.max(0, first.health - r.hp()) * 1000 / (now - first.time);
		} else samples.clear();
		fight = new Fight(r, clock, entity == null ? -1 : entity.distanceTo(mc.player), rate);
	}
}
