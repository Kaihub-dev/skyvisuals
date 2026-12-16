package dev.skyvisuals.cosmetics;

import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Things that exist only on your screen: a small pet that floats along beside you (a client-side entity with no AI,
 * never sent to the server), and a particle trail behind you while you move.
 */
public final class Companions {
	/** Pet and trail choices (names only, so they load without the game running). */
	public static final List<String> PET_NAMES = List.of("NONE", "ALLAY", "BEE", "FOX", "AXOLOTL", "PARROT", "CAT", "FROG", "WOLF");
	public static final List<String> TRAIL_NAMES = List.of("NONE", "FLAME", "SOUL_FIRE", "HEARTS", "NOTES", "SPARKLES", "ENCHANT", "CHERRY", "CLOUD");
	/** Entity id for the pet: negative, so it never matches an entity the server sends. */
	static final int PET_ID = -424_242;
	private static final RandomSource RANDOM = RandomSource.create();

	static EntityType<?> petType(String name) {
		return switch (name) {
			case "ALLAY" -> EntityTypes.ALLAY;
			case "BEE" -> EntityTypes.BEE;
			case "FOX" -> EntityTypes.FOX;
			case "AXOLOTL" -> EntityTypes.AXOLOTL;
			case "PARROT" -> EntityTypes.PARROT;
			case "CAT" -> EntityTypes.CAT;
			case "FROG" -> EntityTypes.FROG;
			case "WOLF" -> EntityTypes.WOLF;
			default -> null;
		};
	}

	static ParticleOptions trailParticle(String name) {
		return switch (name) {
			case "FLAME" -> ParticleTypes.FLAME;
			case "SOUL_FIRE" -> ParticleTypes.SOUL_FIRE_FLAME;
			case "HEARTS" -> ParticleTypes.HEART;
			case "NOTES" -> ParticleTypes.NOTE;
			case "SPARKLES" -> ParticleTypes.END_ROD;
			case "ENCHANT" -> ParticleTypes.ENCHANT;
			case "CHERRY" -> ParticleTypes.CHERRY_LEAVES;
			case "CLOUD" -> ParticleTypes.CLOUD;
			default -> null;
		};
	}

	private static Entity pet;
	private static String petKind = "NONE";
	private static Vec3 lastPos;

	private Companions() {}

	public static List<String> petNames() {
		return PET_NAMES;
	}

	public static List<String> trailNames() {
		return TRAIL_NAMES;
	}

	/** The pet entity while one is out (for tests). */
	public static Entity pet() {
		return pet;
	}

	public static void tick(Minecraft mc) {
		var c = SkyVisualsClient.cfg().cosmetics;
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) {
			pet = null;
			lastPos = null;
			return;
		}
		pet(level, mc, c.pet);
		trail(level, mc, c.trail);
	}

	private static void pet(ClientLevel level, Minecraft mc, String kind) {
		EntityType<?> type = petType(kind);
		if (pet != null && (type == null || !kind.equals(petKind) || pet.level() != level || pet.isRemoved())) {
			if (pet.level() == level && !pet.isRemoved()) level.removeEntity(pet.getId(), Entity.RemovalReason.DISCARDED);
			pet = null;
		}
		if (type == null) return;
		if (pet == null) {
			Entity e = type.create(level, EntitySpawnReason.COMMAND);
			if (e == null) return;
			e.setId(PET_ID);
			e.setSilent(true);
			e.setNoGravity(true);
			e.setInvulnerable(true);
			if (e instanceof Mob mob) mob.setNoAi(true);
			if (e instanceof AgeableMob baby) baby.setAge(-24000);
			Vec3 at = target(mc);
			e.snapTo(at.x, at.y, at.z, mc.player.getYRot(), 0);
			level.addEntity(e);
			pet = e;
			petKind = kind;
		}
		Vec3 now = pet.position();
		Vec3 goal = target(mc);
		Vec3 next = now.lerp(goal, now.distanceToSqr(goal) > 64 ? 1 : 0.25);
		pet.setPos(next.x, next.y, next.z);
		Vec3 look = mc.player.position().subtract(next);
		float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90;
		pet.setYRot(yaw);
		pet.setYHeadRot(yaw);
		pet.setYBodyRot(yaw);
	}

	/** Where the pet floats: behind your right shoulder, bobbing a little. */
	static Vec3 target(Minecraft mc) {
		float yaw = mc.player.getYRot() * Mth.DEG_TO_RAD;
		Vec3 back = new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)).scale(1.1);
		Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(0.9);
		double bob = Math.sin(mc.player.tickCount * 0.12) * 0.12;
		return mc.player.position().add(back).add(side).add(0, 1.1 + bob, 0);
	}

	private static void trail(ClientLevel level, Minecraft mc, String kind) {
		ParticleOptions p = trailParticle(kind);
		Vec3 pos = mc.player.position();
		boolean moved = lastPos != null && lastPos.distanceToSqr(pos) > 0.004;
		lastPos = pos;
		if (p == null || !moved || mc.player.tickCount % 2 != 0) return;
		for (int i = 0; i < 2; i++) {
			level.addParticle(p, pos.x + (RANDOM.nextDouble() - 0.5) * 0.4, pos.y + 0.1 + RANDOM.nextDouble() * 0.3,
				pos.z + (RANDOM.nextDouble() - 0.5) * 0.4, 0, 0.01, 0);
		}
	}
}
