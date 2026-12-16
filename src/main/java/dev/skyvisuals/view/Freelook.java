package dev.skyvisuals.view;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Hold-to-freelook: switches to the third person view and turns the camera with the mouse while your character keeps
 * facing where it was. Releasing the key puts the old view back. Camera only; nothing is sent.
 */
public final class Freelook {
	static KeyMapping key;
	private static boolean active;
	private static float yaw;
	private static float pitch;
	private static CameraType previous = CameraType.FIRST_PERSON;

	private Freelook() {}

	public static void tick(Minecraft mc) {
		boolean want = key.isDown() && mc.player != null && mc.gui.screen() == null;
		if (want && !active) {
			active = true;
			yaw = mc.player.getYRot();
			pitch = mc.player.getXRot();
			previous = mc.options.getCameraType();
			if (previous.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else if (!want && active) {
			active = false;
			mc.options.setCameraType(previous);
		}
	}

	public static boolean active() {
		return active;
	}

	/** Mouse movement while freelooking turns the camera instead of the player (same scale as vanilla's turn). */
	public static void turn(double dx, double dy) {
		yaw += (float) dx * 0.15F;
		pitch = Mth.clamp(pitch + (float) dy * 0.15F, -90.0F, 90.0F);
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}
}
