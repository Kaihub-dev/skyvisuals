package dev.skyvisuals.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;

/**
 * Numbers for the info panel, sampled once per client tick from data the client already has. Nothing is requested
 * from the server.
 */
public final class InfoStats {
	public static float speed;
	public static float tps = 20f;
	public static boolean tpsEstimated = true;

	private static long lastGameTime = -1;
	private static long lastNanos;

	private InfoStats() {}

	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			lastGameTime = -1;
			speed = 0;
			return;
		}
		double dx = p.getX() - p.xo;
		double dz = p.getZ() - p.zo;
		speed = (float) Math.sqrt(dx * dx + dz * dz) * 20f;

		MinecraftServer server = mc.getSingleplayerServer();
		if (server != null) {
			float mspt = server.getCurrentSmoothedTickTime();
			tps = mspt <= 0 ? 20f : Math.min(20f, 1000f / mspt);
			tpsEstimated = false;
			return;
		}
		// Multiplayer: estimate from how fast the server-synced game time advances over ~2 s of wall time.
		long now = System.nanoTime();
		long gameTime = mc.level.getGameTime();
		if (lastGameTime < 0) {
			lastGameTime = gameTime;
			lastNanos = now;
		} else if (now - lastNanos > 2_000_000_000L) {
			double seconds = (now - lastNanos) / 1e9;
			tps = (float) Math.max(0, Math.min(20, (gameTime - lastGameTime) / seconds));
			lastGameTime = gameTime;
			lastNanos = now;
		}
		tpsEstimated = true;
	}

	public static String ping(Minecraft mc) {
		if (mc.hasSingleplayerServer() || mc.getConnection() == null || mc.player == null) return "N/A";
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? "N/A" : info.getLatency() + " ms";
	}
}
