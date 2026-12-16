package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.renderer.fog.environment.BlindnessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.DarknessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Blindness / darkness fog switches. Target: {@link MobEffectFogEnvironment#isApplicable} (26.2). */
@Mixin(MobEffectFogEnvironment.class)
abstract class MobEffectFogEnvironmentMixin {
	@ModifyReturnValue(method = "isApplicable", at = @At("RETURN"))
	private boolean skyvisuals$hideEffectFog(boolean applies) {
		if (!applies) return false;
		SkyVisualsConfig.Camera c = SkyVisualsClient.cfg().camera;
		Object self = this;
		if (self instanceof BlindnessFogEnvironment) return !c.hideBlindness;
		if (self instanceof DarknessFogEnvironment) return !c.hideDarkness;
		return true;
	}
}
