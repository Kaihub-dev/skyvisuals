package dev.skyvisuals.perf;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Per-area settings: in the Hub and in dungeons your render distance, fog distance and particle budget can differ
 * from everywhere else (your own render distance comes back when you leave). Also the armor stand limit: only the
 * nearest N armor stands are drawn.
 */
public final class AreaTweaks {
	public enum Area { HUB, DUNGEON, OTHER }

	private static Area area = Area.OTHER;
	private static long readAt = Long.MIN_VALUE;
	/** Your render distance before an area changed it (0: not changed). */
	private static int savedRenderDistance;
	private static final Set<Integer> NEAREST_STANDS = new HashSet<>();

	private AreaTweaks() {}

	public static Area area() {
		return area;
	}

	/** The area from the tab list's "Area:" line. Pure (unit-tested). */
	static Area areaFrom(List<String> tab, boolean dungeon) {
		if (dungeon) return Area.DUNGEON;
		for (String line : tab) {
			String l = line.strip();
			if (l.startsWith("Area:")) return l.substring(5).strip().equals("Hub") ? Area.HUB : Area.OTHER;
		}
		return Area.OTHER;
	}

	public static void tick(Minecraft mc) {
		SkyVisualsConfig.Performance p = SkyVisualsClient.cfg().performance;
		if (mc.level == null || mc.getConnection() == null) {
			area = Area.OTHER;
			restore(mc);
			NEAREST_STANDS.clear();
			return;
		}
		long now = mc.level.getGameTime();
		if (Math.abs(now - readAt) >= 20) {
			readAt = now;
			List<String> tab = new ArrayList<>();
			for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
				tab.add(ChatText.plain(mc.gui.hud.getTabList().getNameForDisplay(info).getString()));
			}
			area = areaFrom(tab, DungeonFloor.inDungeon(mc));
			renderDistance(mc, p);
		}
		nearestStands(mc, p.maxArmorStands);
	}

	private static void renderDistance(Minecraft mc, SkyVisualsConfig.Performance p) {
		int want = !p.areaTweaks ? 0 : switch (area) {
			case HUB -> p.hubRenderDistance;
			case DUNGEON -> p.dungeonRenderDistance;
			case OTHER -> 0;
		};
		if (want <= 0) {
			restore(mc);
			return;
		}
		var option = mc.options.renderDistance();
		if (option.get() == want) return;
		if (savedRenderDistance == 0) savedRenderDistance = option.get();
		option.set(want);
	}

	private static void restore(Minecraft mc) {
		if (savedRenderDistance == 0 || mc.options == null) return;
		mc.options.renderDistance().set(savedRenderDistance);
		savedRenderDistance = 0;
	}

	/** Fog distance multiplier for the current area (1: unchanged). */
	public static float fogFactor() {
		SkyVisualsConfig.Performance p = SkyVisualsClient.cfg().performance;
		if (!p.areaTweaks) return 1;
		return switch (area) {
			case HUB -> p.hubFog;
			case DUNGEON -> p.dungeonFog;
			case OTHER -> 1;
		};
	}

	/** New particles per tick allowed in the current area (0: no extra limit). */
	public static int particleCap() {
		SkyVisualsConfig.Performance p = SkyVisualsClient.cfg().performance;
		if (!p.areaTweaks) return 0;
		return switch (area) {
			case HUB -> p.hubParticles;
			case DUNGEON -> p.dungeonParticles;
			case OTHER -> 0;
		};
	}

	private static void nearestStands(Minecraft mc, int max) {
		NEAREST_STANDS.clear();
		if (max <= 0 || mc.player == null) return;
		List<ArmorStand> stands = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof ArmorStand s) stands.add(s);
		if (stands.size() <= max) {
			for (ArmorStand s : stands) NEAREST_STANDS.add(s.getId());
			return;
		}
		stands.sort(java.util.Comparator.comparingDouble(s -> s.distanceToSqr(mc.player)));
		for (int i = 0; i < max; i++) NEAREST_STANDS.add(stands.get(i).getId());
	}

	/** With the armor stand limit on: whether this stand is one of the nearest. */
	public static boolean standAllowed(ArmorStand stand) {
		return SkyVisualsClient.cfg().performance.maxArmorStands <= 0 || NEAREST_STANDS.contains(stand.getId());
	}
}
