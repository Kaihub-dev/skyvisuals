package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.skyvisuals.world.ParticleLimiter;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particle limiter: particles of hidden types, or over the per-tick cap, are not shown (client-side only).
 * <p>
 * Target class: {@link ParticleEngine} (26.2), method {@code createParticle(ParticleOptions, double x6)}, the
 * {@code add(Particle)} call. The particle is still made and returned, because callers use it right away (fireworks
 * set up each spark and crash on null); a blocked particle is just never added, so it is not ticked or drawn.
 */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
	@WrapWithCondition(method = "createParticle", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V"))
	private boolean skyvisuals$limit(ParticleEngine engine, Particle particle, @Local(argsOnly = true) ParticleOptions options) {
		return ParticleLimiter.allow(options);
	}

	/** Every particle the client makes, with where, for the Wither King dragon spawn timers and the Diana guess. */
	@Inject(method = "createParticle", at = @At("HEAD"))
	private void skyvisuals$seen(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd,
			CallbackInfoReturnable<Particle> cir) {
		dev.skyvisuals.Guard.run("dragon timers", () -> dev.skyvisuals.world.WitherDragons.onParticle(options, x, y, z));
		dev.skyvisuals.Guard.run("diana helper", () -> dev.skyvisuals.world.DianaHelper.onParticle(options, x, y, z));
	}
}
