package dev.skyvisuals.combat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.mixin.OverlayTextureAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Hit feedback, all client-side: a recolored hurt flash, particles on the mob you hit and floating numbers from that
 * mob's health drop. Nothing here sends packets or changes how attacks work; it only reacts to the attack the game
 * already made and to health values the client already has.
 */
public final class HitEffects {
	/** How long after your hit a mob's health drops count as your damage. */
	private static final long TRACK_MS = 3_000L;
	private static final RandomSource RANDOM = RandomSource.create();
	private static final Map<Integer, Tracked> TRACKED = new HashMap<>();
	private static final List<Number> NUMBERS = new ArrayList<>();

	private record Tracked(float health, long until) {}

	private record Number(String text, float value, Vec3 pos, long start) {}

	private HitEffects() {}

	private static SkyVisualsConfig.Combat cfg() {
		return SkyVisualsClient.cfg().combat;
	}

	/** Called when the local player attacks an entity (after the game already sent the attack). */
	public static void onAttack(Entity target) {
		SkyVisualsConfig.Combat c = cfg();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (c.hitParticles) {
			AABB box = target.getBoundingBox();
			SimpleParticleType type = particle(c.hitParticleType);
			for (int i = 0; i < c.hitParticleCount; i++) {
				double x = box.minX + RANDOM.nextDouble() * box.getXsize();
				double y = box.minY + RANDOM.nextDouble() * box.getYsize();
				double z = box.minZ + RANDOM.nextDouble() * box.getZsize();
				mc.level.addParticle(type, x, y, z, (RANDOM.nextDouble() - 0.5) * 0.3, RANDOM.nextDouble() * 0.2, (RANDOM.nextDouble() - 0.5) * 0.3);
			}
		}
		if (c.damageNumbers && target instanceof LivingEntity living) {
			TRACKED.put(target.getId(), new Tracked(living.getHealth(), System.currentTimeMillis() + TRACK_MS));
		}
	}

	static SimpleParticleType particle(SkyVisualsConfig.HitParticle p) {
		return switch (p) {
			case CRIT -> ParticleTypes.CRIT;
			case ENCHANTED_HIT -> ParticleTypes.ENCHANTED_HIT;
			case HEART -> ParticleTypes.HEART;
			case FLAME -> ParticleTypes.FLAME;
			case SOUL_FIRE -> ParticleTypes.SOUL_FIRE_FLAME;
			case END_ROD -> ParticleTypes.END_ROD;
		};
	}

	/** Every client tick: turn health drops of recently hit mobs into numbers. */
	public static void tick(Minecraft mc) {
		if (mc.level == null || !cfg().damageNumbers) {
			TRACKED.clear();
			return;
		}
		long now = System.currentTimeMillis();
		Iterator<Map.Entry<Integer, Tracked>> it = TRACKED.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Tracked> e = it.next();
			Entity entity = mc.level.getEntity(e.getKey());
			if (!(entity instanceof LivingEntity living) || now > e.getValue().until()) {
				it.remove();
				continue;
			}
			float health = living.getHealth();
			float drop = e.getValue().health() - health;
			if (drop > 0.01F) {
				Vec3 at = living.position().add((RANDOM.nextDouble() - 0.5) * 0.6, living.getBbHeight() + 0.2, (RANDOM.nextDouble() - 0.5) * 0.6);
				NUMBERS.add(new Number(cfg().damageStyle == SkyVisualsConfig.DamageStyle.CRIT_STARS ? "✧ " + format(drop) + " ✧" : format(drop), drop, at, now));
				if (NUMBERS.size() > 64) NUMBERS.removeFirst();
			}
			if (Math.abs(drop) > 0.01F) e.setValue(new Tracked(health, e.getValue().until()));
		}
	}

	/** Floating numbers currently shown (read by the client game test). */
	public static int activeNumbers() {
		return NUMBERS.size();
	}

	public static String format(float damage) {
		if (damage >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", damage / 1_000_000F);
		if (damage >= 10_000) return String.format(Locale.ROOT, "%.1fk", damage / 1_000F);
		if (damage >= 10) return String.valueOf(Math.round(damage));
		return String.format(Locale.ROOT, "%.1f", damage);
	}

	/** Each frame during level extraction: floating numbers rise and fade. */
	public static void emitGizmos() {
		if (NUMBERS.isEmpty()) return;
		SkyVisualsConfig.Combat c = cfg();
		long now = System.currentTimeMillis();
		long life = (long) (c.damageNumberSeconds * 1000);
		NUMBERS.removeIf(n -> now - n.start() > life);
		for (Number n : NUMBERS) {
			float t = (now - n.start()) / (float) life;
			float alpha = t < 0.7F ? 1.0F : 1.0F - (t - 0.7F) / 0.3F;
			int base = c.damageStyle == SkyVisualsConfig.DamageStyle.SIZE_COLORS ? NameTags.sizeColor(n.value()) : c.damageNumberColor;
			int color = ARGB.multiplyAlpha(base | 0xFF000000, alpha);
			dev.skyvisuals.world.WorldDraw.text(n.pos().add(0, t * 0.6, 0), n.text(), color, c.damageNumberScale);
		}
	}

	/** Writes the configured hurt-flash color into the entity overlay texture (rows 0-7, vanilla red otherwise). */
	public static void applyHitColor() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameRenderer == null) return;
		SkyVisualsConfig.Combat c = cfg();
		int color = c.hitColorEnabled ? c.hitColor : VANILLA_HIT_COLOR;
		var texture = ((OverlayTextureAccessor) mc.gameRenderer.overlayTexture()).skyvisuals$texture();
		var pixels = texture.getPixels();
		if (pixels == null) return;
		for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) pixels.setPixel(x, y, color);
		texture.upload();
	}

	/** The vanilla hurt overlay color (ARGB), from {@code OverlayTexture}'s constructor. */
	public static final int VANILLA_HIT_COLOR = -1291911168;
}
