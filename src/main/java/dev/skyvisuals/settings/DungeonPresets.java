package dev.skyvisuals.settings;

import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.DungeonLayout;
import dev.skyvisuals.config.SkyVisualsConfig.DungeonPreset;
import dev.skyvisuals.config.SkyVisualsConfig.Offset;

import java.util.List;

/** Only dungeon widget visibility, position and styling belong to a preset. */
public final class DungeonPresets {
	private static final List<String> KEYS = List.of("party", "dungeon_score", "terminals", "dragons");

	private DungeonPresets() {}

	static void reset(SkyVisualsConfig cfg) {
		cfg.dungeons.layouts.clear();
		KEYS.forEach(cfg.hud.layout::remove);
	}

	public static void store(SkyVisualsConfig cfg) {
		var d = cfg.dungeons;
		DungeonLayout layout = new DungeonLayout();
		layout.party = d.partyDashboard;
		layout.score = d.scoreTracker;
		layout.terminals = d.terminalTracker;
		layout.dragons = d.dragonHud;
		layout.scale = d.hudScale;
		layout.opacity = d.hudOpacity;
		for (String key : KEYS) {
			Offset o = cfg.hud.layout.get(key);
			if (o != null) layout.offsets.put(key, new Offset(o.x, o.y));
		}
		d.layouts.put(d.preset.name(), layout);
	}

	public static void load(SkyVisualsConfig cfg) {
		var d = cfg.dungeons;
		DungeonLayout layout = d.layouts.get(d.preset.name());
		if (layout == null) {
			layout = new DungeonLayout();
			layout.score = true;
			layout.party = d.preset != DungeonPreset.MINIMAL;
			layout.terminals = layout.dragons = d.preset == DungeonPreset.FLOOR_7;
			layout.scale = d.preset == DungeonPreset.PARTY ? 1 : .8F;
		}
		d.partyDashboard = layout.party;
		d.scoreTracker = layout.score;
		d.terminalTracker = layout.terminals;
		d.dragonHud = layout.dragons;
		d.hudScale = layout.scale;
		d.hudOpacity = layout.opacity;
		for (String key : KEYS) {
			Offset o = layout.offsets.get(key);
			if (o == null) cfg.hud.layout.remove(key);
			else cfg.hud.layout.put(key, new Offset(o.x, o.y));
		}
	}
}
