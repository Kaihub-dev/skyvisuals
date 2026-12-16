package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import java.util.HashSet;
import java.util.Set;

/** Hides chosen particle types and caps how many new particles start per client tick. Client-side visuals only. */
public final class ParticleLimiter {
	private static int startedThisTick;
	private static int areaStartedThisTick;
	private static String cachedList;
	private static Set<Identifier> hiddenIds = Set.of();
	/** Particles skipped this session (read by the client game test). */
	public static long skipped;

	private ParticleLimiter() {}

	public static void tick() {
		startedThisTick = 0;
		areaStartedThisTick = 0;
	}

	/** Parses "minecraft:witch, crit" into ids (namespace defaults to minecraft). Pure (unit-tested). */
	public static Set<Identifier> parse(String list) {
		Set<Identifier> out = new HashSet<>();
		for (String part : list.split(",")) {
			String t = part.strip().toLowerCase(java.util.Locale.ROOT);
			if (t.isEmpty()) continue;
			Identifier id = Identifier.tryParse(t.contains(":") ? t : "minecraft:" + t);
			if (id != null) out.add(id);
		}
		return out;
	}

	public static boolean allow(ParticleOptions options) {
		SkyVisualsConfig.Combat c = SkyVisualsClient.cfg().combat;
		int areaCap = dev.skyvisuals.perf.AreaTweaks.particleCap();
		if (areaCap > 0 && ++areaStartedThisTick > areaCap) return skip();
		if (!c.particleLimiter) return true;
		var type = options.getType();
		if (c.hideExplosions && (type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER)) return skip();
		if (!c.hiddenParticles.equals(cachedList)) {
			cachedList = c.hiddenParticles;
			hiddenIds = parse(cachedList);
		}
		if (!hiddenIds.isEmpty() && hiddenIds.contains(BuiltInRegistries.PARTICLE_TYPE.getKey(type))) return skip();
		if (++startedThisTick > c.maxNewParticlesPerTick) return skip();
		return true;
	}

	private static boolean skip() {
		skipped++;
		return false;
	}
}
