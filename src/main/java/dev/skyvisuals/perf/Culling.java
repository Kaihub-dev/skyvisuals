package dev.skyvisuals.perf;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Extra render culling. Every check here can only skip drawing something vanilla (or another mod) already decided to
 * draw; nothing is replaced, so it stacks with Sodium, EntityCulling and ImmediatelyFast. Players and the camera
 * entity are never hidden. Only the client's drawing changes; the entities still exist and work normally.
 */
public final class Culling {
	private static final boolean DYNAMIC_FPS = FabricLoader.getInstance().isModLoaded("dynamic_fps");

	private Culling() {}

	private static SkyVisualsConfig.Performance cfg() {
		return SkyVisualsClient.cfg().performance;
	}

	/** True when {@code distance} (blocks) is past a limit; a limit of 0 means no limit. Pure (unit-tested). */
	public static boolean beyond(double distanceSq, int limit) {
		return limit > 0 && distanceSq > (double) limit * limit;
	}

	/** Whether an entity the renderer would draw should be skipped. */
	public static boolean hideEntity(Entity entity, double camX, double camY, double camZ) {
		if (entity instanceof Player || entity == Minecraft.getInstance().getCameraEntity()) return false;
		SkyVisualsConfig.Performance p = cfg();
		double d = entity.distanceToSqr(camX, camY, camZ);
		if (entity instanceof ArmorStand stand) {
			if (p.skipEmptyArmorStands && isEmpty(stand)) return true;
			if (!AreaTweaks.standAllowed(stand)) return true;
			return beyond(d, p.armorStandDistance);
		}
		return beyond(d, p.entityDistance);
	}

	/** Invisible, nameless and holding or wearing nothing: there is nothing to draw. */
	private static boolean isEmpty(ArmorStand stand) {
		if (!stand.isInvisible() || stand.isCustomNameVisible() || stand.isCurrentlyGlowing()) return false;
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (!stand.getItemBySlot(slot).isEmpty()) return false;
		}
		return true;
	}

	public static boolean hideBlockEntity(BlockEntity be, Vec3 camera) {
		int limit = cfg().blockEntityDistance;
		return limit > 0 && beyond(net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos()).distanceToSqr(camera), limit);
	}

	/** Squared name tag distance (vanilla 64 blocks). */
	public static double nameTagDistanceSq(double vanilla) {
		int limit = cfg().nameTagDistance;
		return limit > 0 ? Math.min(vanilla, (double) limit * limit) : vanilla;
	}

	/** Frame cap while the window is in the background; Dynamic FPS takes over this when it is installed. */
	public static int framerateLimit(int vanilla) {
		int cap = cfg().backgroundFps;
		if (cap <= 0 || DYNAMIC_FPS || Minecraft.getInstance().isWindowActive()) return vanilla;
		return Math.min(vanilla, cap);
	}

	public static boolean dynamicFpsInstalled() {
		return DYNAMIC_FPS;
	}
}
