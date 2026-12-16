package dev.skyvisuals.settings;

import dev.skyvisuals.config.SkyVisualsConfig;

import java.util.Arrays;
import java.util.List;

/** One-click item animation styles. Each sets the Item Animation values; they stay editable afterwards. Pure Java. */
public enum SwingPresets {
	VANILLA(1.0F, 0, 0, 0, 1.0F, false, 1.0F, true, true, false, true, false),
	SMOOTH(1.0F, 0, 0, 0, 0.85F, true, 1.25F, true, false, false, true, false),
	OLD_1_7(1.0F, 0, 0.04F, 0, 1.0F, true, 1.0F, true, true, true, true, false),
	LOW_SWORD(0.9F, 0.06F, -0.18F, 0.06F, 1.0F, false, 1.0F, true, true, false, true, false),
	CLEAN(1.0F, 0, 0, 0, 1.0F, true, 1.0F, true, true, false, true, true),
	SMALL_ITEMS(0.65F, 0.1F, -0.05F, 0, 1.0F, false, 1.0F, true, true, false, true, false);

	final float scale, x, y, z, swing;
	final boolean ignoreHaste;
	final float equip;
	final boolean bobbing, sway, blockhit, smoothSwing, minimalSwing;

	SwingPresets(float scale, float x, float y, float z, float swing, boolean ignoreHaste, float equip,
			boolean bobbing, boolean sway, boolean blockhit, boolean smoothSwing, boolean minimalSwing) {
		this.scale = scale;
		this.x = x;
		this.y = y;
		this.z = z;
		this.swing = swing;
		this.ignoreHaste = ignoreHaste;
		this.equip = equip;
		this.bobbing = bobbing;
		this.sway = sway;
		this.blockhit = blockhit;
		this.smoothSwing = smoothSwing;
		this.minimalSwing = minimalSwing;
	}

	public static List<String> names() {
		return Arrays.stream(values()).map(Enum::name).toList();
	}

	public static SwingPresets byName(String name) {
		for (SwingPresets p : values()) if (p.name().equals(name)) return p;
		return VANILLA;
	}

	public void applyTo(SkyVisualsConfig cfg) {
		SkyVisualsConfig.ItemAnimation a = cfg.itemAnimation;
		a.preset = name();
		a.itemScale = scale;
		a.itemOffsetX = x;
		a.itemOffsetY = y;
		a.itemOffsetZ = z;
		a.swingSpeedMultiplier = swing;
		a.ignoreHaste = ignoreHaste;
		a.equipSpeedMultiplier = equip;
		a.bobbing = bobbing;
		a.sway = sway;
		a.blockhit = blockhit;
		a.minimalSwing = minimalSwing;
		cfg.animations.smoothSwing = smoothSwing;
	}
}
