package dev.skyvisuals.commands;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Key bindings: requeue, one per instance command (f1-f7, m1-m7, k1-k5) and 8 SkyBlock shortcuts (/wardrobe, /pets,
 * ...). All unbound by default; one press = one command.
 */
public final class CommandKeys {
	public static KeyMapping requeue;
	/** f1..f7, m1..m7, k1..k5 */
	public static final Map<String, KeyMapping> INSTANCE = new LinkedHashMap<>();
	/** SkyBlock shortcut keys (Shortcut 1-8), commands set in SkyBlock settings. */
	public static final java.util.List<KeyMapping> SHORTCUTS = new java.util.ArrayList<>();

	private CommandKeys() {}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(SkyVisualsClient.id("commands"));
		requeue = KeyMappingHelper.registerKeyMapping(unbound("key.skyvisuals.requeue", category));
		KeyMapping.Category shortcuts = KeyMapping.Category.register(SkyVisualsClient.id("shortcuts"));
		for (int i = 0; i < SkyVisualsConfig.SHORTCUT_COUNT; i++) {
			SHORTCUTS.add(KeyMappingHelper.registerKeyMapping(unbound("key.skyvisuals.shortcut." + (i + 1), shortcuts)));
		}
		for (String key : SkyVisualsConfig.Commands.defaultInstanceCommands().keySet()) {
			INSTANCE.put(key, KeyMappingHelper.registerKeyMapping(unbound("key.skyvisuals.instance." + key, category)));
		}
	}

	private static KeyMapping unbound(String name, KeyMapping.Category category) {
		return new KeyMapping(name, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category);
	}

	public static List<KeyMapping> all() {
		List<KeyMapping> out = new java.util.ArrayList<>();
		out.add(requeue);
		out.addAll(INSTANCE.values());
		out.addAll(SHORTCUTS);
		return out;
	}

	/** Called every client tick: consume presses and act on them. */
	public static void tick(Minecraft mc) {
		while (requeue.consumeClick()) PartyCommands.requeue();
		for (Map.Entry<String, KeyMapping> e : INSTANCE.entrySet()) {
			while (e.getValue().consumeClick()) PartyCommands.sendInstance(e.getKey());
		}
		for (int i = 0; i < SHORTCUTS.size(); i++) {
			while (SHORTCUTS.get(i).consumeClick()) PartyCommands.sendShortcut(SkyVisualsClient.cfg().skyblock.shortcuts.get(i));
		}
		PartyCommands.tick(mc);
	}
}
