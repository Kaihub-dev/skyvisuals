package dev.skyvisuals.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.ui.TextInput;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Map;

/**
 * Your own names for items, shown only on your screen. Hover an item in any menu and press the rename key: a box
 * opens, Enter keeps the name, an empty name puts the real one back, Escape cancels. {@code &} colour codes work.
 * <p>
 * A SkyBlock item is remembered by its own uuid, so only that one item is renamed; other items by item type and
 * their real name. The name is swapped in {@code ItemStack.getHoverName} (ItemStackMixin) on the render thread only.
 */
public final class ItemRenames {
	public static final int MAX_LENGTH = 48;
	private static final int WIDTH = 250;

	public static KeyMapping key;
	private static @Nullable String editingKey;
	private static @Nullable TextInput input;
	private static boolean resolving;

	private ItemRenames() {}

	private static SkyVisualsConfig.SkyBlock cfg() {
		return SkyVisualsClient.cfg().skyblock;
	}

	public static void register(KeyMapping.Category category) {
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyvisuals.rename_item", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, category));
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
				if (input != null) {
					keyWhileEditing(event.key(), (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0);
					return false;
				}
				if (!cfg().itemRenames || !key.matches(event)) return true;
				Slot slot = SlotLocks.hovered(s);
				if (slot == null || !slot.hasItem()) return true;
				start(slot.getItem());
				return false;
			});
			ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> {
				if (input == null) return true;
				if (Character.isValidCodePoint(event.codepoint()) && event.codepoint() >= ' ') input.insert(Character.toString(event.codepoint()));
				return false;
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> input == null);
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> render(g, mc.font));
			ScreenEvents.remove(screen).register(s -> cancel());
		});
	}

	public static boolean editing() {
		return input != null;
	}

	static void start(ItemStack stack) {
		editingKey = keyOf(stack, original(stack));
		input = new TextInput(cfg().itemNames.getOrDefault(editingKey, ""), MAX_LENGTH, c -> c >= ' ');
	}

	static void cancel() {
		input = null;
		editingKey = null;
	}

	private static void keyWhileEditing(int k, boolean ctrl) {
		TextInput in = input;
		if (in == null) return;
		switch (k) {
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				set(editingKey, in.text());
				SkyVisualsClient.configManager().save();
				cancel();
			}
			case GLFW.GLFW_KEY_ESCAPE -> cancel();
			case GLFW.GLFW_KEY_BACKSPACE -> in.backspace();
			case GLFW.GLFW_KEY_DELETE -> in.delete();
			case GLFW.GLFW_KEY_LEFT -> in.left();
			case GLFW.GLFW_KEY_RIGHT -> in.right();
			case GLFW.GLFW_KEY_HOME -> in.home();
			case GLFW.GLFW_KEY_END -> in.end();
			case GLFW.GLFW_KEY_V -> {
				if (ctrl) in.insert(Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("[\\r\\n]", ""));
			}
			default -> { }
		}
	}

	/** Stores (or with a blank name, removes) a name. */
	static void set(@Nullable String itemKey, String name) {
		if (itemKey == null) return;
		String n = name == null ? "" : name.strip();
		if (n.length() > MAX_LENGTH) n = n.substring(0, MAX_LENGTH);
		if (n.isEmpty()) cfg().itemNames.remove(itemKey);
		else cfg().itemNames.put(itemKey, n);
	}

	private static void render(GuiGraphicsExtractor g, Font font) {
		TextInput in = input;
		if (in == null) return;
		int x = (g.guiWidth() - WIDTH) / 2;
		int y = g.guiHeight() / 2 - 30;
		Draw.panel(g, x, y, WIDTH, 52, 6, Draw.PANEL_SOLID, Draw.ACCENT_BRIGHT);
		g.text(font, "Rename (only you see it)", x + 8, y + 7, Draw.TEXT, false);
		Draw.panel(g, x + 6, y + 19, WIDTH - 12, 14, 4, 0xFF000000, Draw.BORDER);
		String text = in.text();
		String before = text.substring(0, in.cursor());
		g.enableScissor(x + 8, y + 19, x + WIDTH - 8, y + 33);
		int shift = Math.max(0, font.width(before) - (WIDTH - 22));
		g.text(font, text, x + 10 - shift, y + 22, Draw.TEXT, false);
		if ((net.minecraft.util.Util.getMillis() / 500) % 2 == 0) g.fill(x + 10 - shift + font.width(before), y + 21, x + 11 - shift + font.width(before), y + 31, Draw.TEXT);
		g.disableScissor();
		g.text(font, "Enter keep · empty = real name · Esc cancel", x + 8, y + 38, Draw.TEXT_DIM, false);
	}

	// ---- names ----------------------------------------------------------------------------------------------------

	/** The real name, with any rename of ours left out. */
	static Component original(ItemStack stack) {
		resolving = true;
		try {
			return stack.getHoverName();
		} finally {
			resolving = false;
		}
	}

	/** Called with the name {@code ItemStack.getHoverName} is about to return; gives the rename, if any. */
	public static Component rename(ItemStack stack, Component name) {
		if (resolving || !cfg().itemRenames) return name;
		Map<String, String> names = cfg().itemNames;
		if (names.isEmpty() || !Minecraft.getInstance().isSameThread()) return name;
		String custom = names.get(keyOf(stack, name));
		return custom == null ? name : display(custom);
	}

	static String keyOf(ItemStack stack, Component realName) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		String uuid = data == null ? "" : data.copyTag().getStringOr("uuid", "");
		return key(uuid, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), realName.getString());
	}

	/** {@code uuid:<uuid>} for a SkyBlock item, else {@code item:<id>|<plain name>}. */
	public static String key(String uuid, String itemId, String plainName) {
		if (uuid != null && !uuid.isBlank()) return "uuid:" + uuid;
		return "item:" + itemId + "|" + dev.skyvisuals.chat.ChatText.plain(plainName);
	}

	/** A stored name as text: {@code &} colour codes become colours. */
	public static Component display(String name) {
		return Component.literal(name.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1"));
	}
}
