package dev.skyvisuals.view;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyvisuals.SkyVisualsClient;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Zoom (C), freelook (Left Alt) and fullbright toggle (unbound) keys. */
public final class ViewKeys {
	public static KeyMapping fullbright;

	private ViewKeys() {}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(SkyVisualsClient.id("camera"));
		Zoom.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyvisuals.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
		Freelook.key = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.skyvisuals.freelook", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, category));
		fullbright = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.skyvisuals.fullbright", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
	}

	public static KeyMapping zoom() {
		return Zoom.key;
	}

	public static KeyMapping freelook() {
		return Freelook.key;
	}

	public static void tick(Minecraft mc) {
		Zoom.tick(mc);
		Freelook.tick(mc);
		while (fullbright.consumeClick()) {
			SkyVisualsClient.cfg().camera.fullbright = !SkyVisualsClient.cfg().camera.fullbright;
			SkyVisualsClient.configManager().save();
		}
	}
}
