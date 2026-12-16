package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.skyblock.DungeonFloor;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.phys.Vec3;

/**
 * Necron's "two weeks' notice": when he says his last line on Floor 7 / Master Mode 7, a resignation letter floats
 * above him (the nearest wither) and turns to face you, until he is gone or {@link #SHOWN_MS} has passed.
 */
public final class NecronNotice {
	private static final Identifier TEXTURE = SkyVisualsClient.id("textures/dungeons/two_weeks_notice.png");
	/** Necron's last words in the boss fight. */
	static final String DYING_LINE = "[BOSS] Necron: All this, for nothing...";
	static final long SHOWN_MS = 20_000;
	/** Letter size in blocks (the picture is 384 by 512) and how far above the wither's head it floats. */
	static final float WIDTH = 3, HEIGHT = 4, ABOVE = 1;
	static final double SEARCH = 64;
	private static long until;

	private NecronNotice() {}

	public static void onChat(Component message) {
		if (!SkyVisualsClient.cfg().skyblock.necronNotice) return;
		if (!isDyingLine(ChatText.plain(message.getString()))) return;
		if (!DungeonFloor.floorSeven(Minecraft.getInstance())) return;
		until = Util.getMillis() + SHOWN_MS;
	}

	/** Pure (unit-tested). */
	static boolean isDyingLine(String plain) {
		return DungeonFloor.ascii(plain).strip().startsWith(DYING_LINE);
	}

	static void emitGizmos(float partial) {
		if (until == 0) return;
		if (Util.getMillis() > until || !SkyVisualsClient.cfg().skyblock.necronNotice) {
			until = 0;
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		WitherBoss necron = null;
		double best = SEARCH * SEARCH;
		for (WitherBoss w : mc.level.getEntitiesOfClass(WitherBoss.class, mc.player.getBoundingBox().inflate(SEARCH))) {
			double d = w.distanceToSqr(mc.player);
			if (d < best) {
				best = d;
				necron = w;
			}
		}
		if (necron == null) return;
		Vec3 pos = necron.getPosition(partial);
		Vec3 bottom = pos.add(0, necron.getBbHeight() + ABOVE, 0);
		Vec3 eye = WorldDraw.cameraPos();
		if (eye == null) return;
		WorldDraw.image(TEXTURE, bottom, WIDTH, HEIGHT, facing(bottom, eye));
	}

	/** Yaw (Minecraft degrees) that points the front of a picture at {@code bottom} towards {@code eye}. Pure. */
	static float facing(Vec3 bottom, Vec3 eye) {
		return (float) Math.toDegrees(Math.atan2(-(eye.x - bottom.x), eye.z - bottom.z));
	}
}
