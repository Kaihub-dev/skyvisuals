package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.sky.SkyColors;
import dev.skyvisuals.sky.SkyboxManager;
import dev.skyvisuals.sky.SkyboxRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.material.FogType;

/** Fog distance and color. Only in air: water, lava, powder snow and blindness fog stay vanilla. */
public final class FogStyle {
	/** How strongly a sky preset tints the fog toward its horizon. */
	private static final float SKY_TINT = 0.7F;

	private FogStyle() {}

	public static FogData apply(FogData fog, Camera camera) {
		SkyVisualsConfig cfg = SkyVisualsClient.cfg();
		SkyVisualsConfig.World w = cfg.world;
		if (camera.getFluidInCamera() != FogType.NONE) return fog;
		float area = dev.skyvisuals.perf.AreaTweaks.fogFactor();
		if (area != 1.0F) {
			fog.environmentalStart *= area;
			fog.environmentalEnd *= area;
			fog.renderDistanceStart *= area;
			fog.renderDistanceEnd *= area;
			fog.skyEnd *= area;
			fog.cloudEnd *= area;
		}
		if (w.customFog && w.fogDistance != 1.0F) {
			float m = w.fogDistance;
			fog.environmentalStart *= m;
			fog.environmentalEnd *= m;
			fog.renderDistanceStart *= m;
			fog.renderDistanceEnd *= m;
			fog.skyEnd *= m;
			fog.cloudEnd *= m;
		}
		int target = 0;
		float strength = 0;
		if (w.customFog && w.customFogColor) {
			target = w.fogColor;
			strength = w.fogColorStrength;
		} else if (w.fogMatchesSky) {
			SkyVisualsConfig.SkyboxSettings sky = SkyboxManager.active();
			if (sky != null && sky.mode == SkyVisualsConfig.SkyboxMode.PRESET) {
				ThemePalette theme = ThemePalette.byName(cfg.theme.name);
				target = SkyColors.horizon(sky.preset, theme);
				if (sky.dayNightTransition) {
					target = Draw.lerpColor(target, SkyColors.horizon(sky.nightPreset, theme), SkyboxRenderer.nightBlend());
				}
				strength = SKY_TINT;
			}
		}
		if (strength > 0) {
			float r = (target >> 16 & 255) / 255F;
			float g = (target >> 8 & 255) / 255F;
			float b = (target & 255) / 255F;
			fog.color.set(lerp(fog.color.x(), r, strength), lerp(fog.color.y(), g, strength), lerp(fog.color.z(), b, strength), fog.color.w());
		}
		return fog;
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}
}
