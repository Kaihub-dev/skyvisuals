package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The rain splashes and sound (client-side
 * only; the weather itself is unchanged).
 * <p>
 * Target class: {@link ClientLevel} (26.2).
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	/** Target: {@code tickWeatherEffects()}, call {@code addParticle}: no splashes when rain is hidden. */
	@WrapWithCondition(method = "tickWeatherEffects", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean skyvisuals$splash(ClientLevel level, ParticleOptions particle, double x, double y, double z, double dx, double dy, double dz) {
		return SkyVisualsClient.cfg().world.showRain;
	}

	/** Target: {@code tickWeatherEffects()}, both {@code playLocalSound} calls (rain sounds). */
	@WrapWithCondition(method = "tickWeatherEffects", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
	private boolean skyvisuals$rainSound(ClientLevel level, BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch, boolean distanceDelay) {
		return SkyVisualsClient.cfg().world.rainSound;
	}
}
