package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.combat.HitEffects;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.skyblock.EtherWarp;
import dev.skyvisuals.skyblock.SlayerHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * World-space overlays (boxes, lines, billboard text), submitted once per frame with the world's features, using
 * the level pose stack. They are depth-tested, so nothing shows through walls.
 */
public final class WorldOverlays {
	private WorldOverlays() {}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
			float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
			WorldDraw.begin(ctx);
			outlineFill();
			HitEffects.emitGizmos();
			EtherWarp.emitGizmos(partial);
			SlayerHelper.emitGizmos();
			RelicJobSign.emitGizmos();
			NecronNotice.emitGizmos(partial);
			WitherDragons.emitGizmos();
			TerracottaTimers.emitGizmos();
			ItemDropGlow.emitGizmos(partial);
			WorldDraw.end();
		});
	}

	private static void outlineFill() {
		SkyVisualsConfig.World w = SkyVisualsClient.cfg().world;
		Minecraft mc = Minecraft.getInstance();
		if (!w.customOutline || !w.outlineFill || mc.level == null) return;
		if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos pos = hit.getBlockPos();
		VoxelShape shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
		if (shape.isEmpty()) return;
		AABB box = shape.bounds().move(pos).inflate(0.002);
		WorldDraw.box(box, 0, 0, w.outlineFillColor);
	}
}
