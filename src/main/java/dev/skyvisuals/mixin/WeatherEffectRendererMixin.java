package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rain and snow columns, hidden with the rain setting (splashes and sound: ClientLevelMixin).
 * <p>
 * Target class: {@link WeatherEffectRenderer} (26.2).
 */
@Mixin(WeatherEffectRenderer.class)
abstract class WeatherEffectRendererMixin {
	/** Target: {@code render(Vec3, WeatherRenderState)}, HEAD (cancellable): no rain/snow columns when rain is hidden. */
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$hideRain(Vec3 cameraPos, WeatherRenderState state, CallbackInfo ci) {
		if (!SkyVisualsClient.cfg().world.showRain) ci.cancel();
	}
}
