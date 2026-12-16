package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.anim.Easing;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.Fonts;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/**
 * Custom-hotbar animations, timed on the real clock so they stay smooth at any frame rate:
 * the selection highlight slides to a new slot, and the selected item's name fades and slides in above the bar.
 */
public final class HotbarAnimations {
	private static final float SLIDE_PX = 6.0F;
	private static int lastSlot = -1;
	private static ItemStack lastStack = ItemStack.EMPTY;
	private static float from;
	private static float to;
	private static long slideStart;
	private static long popupStart = -1;
	private static ItemStack popupStack = ItemStack.EMPTY;

	private HotbarAnimations() {}

	public static void update(int selected, ItemStack stack) {
		long now = Util.getMillis();
		if (lastSlot < 0) {
			lastSlot = selected;
			from = to = selected;
			lastStack = stack.copy();
			return;
		}
		boolean slotChanged = selected != lastSlot;
		if (slotChanged) {
			from = highlightSlot();
			to = selected;
			slideStart = now;
		}
		boolean itemChanged = !ItemStack.isSameItemSameComponents(stack, lastStack);
		if (slotChanged || itemChanged) {
			if (stack.isEmpty()) {
				popupStart = -1;
			} else {
				popupStart = now;
				popupStack = stack.copy();
			}
		}
		lastSlot = selected;
		lastStack = stack.copy();
	}

	private static SkyVisualsConfig.Animations cfg() {
		return SkyVisualsClient.cfg().animations;
	}

	private static float slideAge() {
		return (Util.getMillis() - slideStart) / 1000f;
	}

	public static float highlightSlot() {
		SkyVisualsConfig.Animations a = cfg();
		if (!a.hotbarScroll) return to;
		return Easing.slide(from, to, slideAge(), a.hotbarScrollSeconds);
	}

	public static float highlightBump() {
		SkyVisualsConfig.Animations a = cfg();
		float t = slideAge() / a.hotbarScrollSeconds;
		if (!a.hotbarScroll || t >= 1 || from == to) return 0;
		return 0.12F * (float) Math.sin(Math.PI * t);
	}

	/** Replaces the vanilla held-item name when a custom hotbar style and the popup are on. */
	public static void renderPopup(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (popupStart < 0 || popupStack.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		SkyVisualsConfig cfg = SkyVisualsClient.cfg();
		SkyVisualsConfig.Animations a = cfg.animations;
		float age = (Util.getMillis() - popupStart) / 1000f;
		Easing.Popup p = Easing.namePopup(age, a.namePopupFadeIn, a.namePopupHold, a.namePopupFadeOut, SLIDE_PX);
		if (p.done()) {
			popupStart = -1;
			return;
		}
		if (p.alpha() <= 0.02F) return;
		MutableComponent name = Component.empty().append(popupStack.getHoverName()).withStyle(popupStack.getRarity().color());
		if (popupStack.has(DataComponents.CUSTOM_NAME)) name.withStyle(ChatFormatting.ITALIC);
		Component text = Fonts.wrap(name, cfg.hud.hudFontFamily);
		Font font = mc.font;
		int w = font.width(text);
		boolean hearts = mc.gameMode != null && mc.gameMode.canHurtPlayer();
		float cx = g.guiWidth() / 2f + cfg.hud.hotbarOffsetX;
		float y = g.guiHeight() + cfg.hud.hotbarOffsetY - (HotbarRenderer.HEIGHT + 1) * cfg.hud.hotbarScale - (hearts ? 34 : 16) + p.offsetY();
		int bg = Draw.withOpacity(cfg.hud.hotbarBackgroundColor | 0xFF000000, cfg.hud.hotbarOpacity * p.alpha());
		Draw.panel(g, cx - w / 2f - 6, y - 3, w + 12, 14, 7, bg, Draw.withOpacity(cfg.hud.borderColor, p.alpha()));
		int alpha = Math.max(5, Math.round(p.alpha() * 255));
		g.text(font, text, Math.round(cx - w / 2f), Math.round(y), alpha << 24 | 0xFFFFFF, false);
	}
}
