package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.HotbarStyle;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.Fonts;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Custom hotbar styles. Shows the same information as vanilla: 9 slots, offhand, counts/durability, attack indicator. */
public final class HotbarRenderer {
	public static final int SLOT = 20;
	public static final int WIDTH = 9 * SLOT + 4;
	public static final int HEIGHT = 24;

	private HotbarRenderer() {}

	public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.getCameraEntity() instanceof Player player)) return;
		SkyVisualsConfig.Hud cfg = SkyVisualsClient.cfg().hud;
		float cx = g.guiWidth() / 2f + cfg.hotbarOffsetX;
		float bottom = g.guiHeight() + cfg.hotbarOffsetY;
		g.pose().pushMatrix();
		g.pose().translate(cx, bottom);
		g.pose().scale(cfg.hotbarScale, cfg.hotbarScale);
		g.pose().translate(-WIDTH / 2f, -HEIGHT - 1);
		int selected = player.getInventory().getSelectedSlot();
		HotbarAnimations.update(selected, player.getInventory().getItem(selected));
		drawBar(g, mc.font, cfg, selected, HotbarAnimations.highlightSlot(), HotbarAnimations.highlightBump(), i -> player.getInventory().getItem(i), player);

		ItemStack offhand = player.getOffhandItem();
		boolean offLeft = player.getMainArm().getOpposite() == HumanoidArm.LEFT;
		if (!offhand.isEmpty()) {
			int ox = offLeft ? -SLOT - 8 : WIDTH + 4;
			slotBackground(g, cfg, ox, 0, SLOT + 4, HEIGHT, false);
			g.item(player, offhand, ox + 4, 4, 10);
			g.itemDecorations(mc.font, offhand, ox + 4, 4);
		}

		if (mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR && mc.player != null) {
			float strength = mc.player.getAttackStrengthScale(0.0F);
			if (strength < 1.0F) {
				int ax = offLeft ? WIDTH + 6 : -12;
				Draw.roundedRect(g, ax, 2, 6, HEIGHT - 4, 3, Draw.withOpacity(cfg.hotbarBackgroundColor | 0xFF000000, cfg.hotbarOpacity));
				int h = Math.round((HEIGHT - 6) * strength);
				Draw.roundedRect(g, ax + 1, HEIGHT - 3 - h, 4, h, 2, cfg.selectedSlotColor | 0xFF000000);
			}
		}
		g.pose().popMatrix();
	}

	public interface Items {
		ItemStack get(int slot);
	}

	/** Draws the bar at the current pose origin. Shared with the settings preview (player may be null there). */
	public static void drawBar(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Hud cfg, int selected, Items items, Player player) {
		drawBar(g, font, cfg, selected, selected, 0, items, player);
	}

	/**
	 * @param highlightSlot slot position of the selection highlight (fractional while it slides)
	 * @param bump extra highlight scale while sliding (0 = none)
	 */
	public static void drawBar(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Hud cfg, int selected, float highlightSlot, float bump,
			Items items, Player player) {
		HotbarStyle style = cfg.hotbarStyle == HotbarStyle.VANILLA ? HotbarStyle.ROUNDED : cfg.hotbarStyle;
		int bg = Draw.withOpacity(cfg.hotbarBackgroundColor | 0xFF000000, cfg.hotbarOpacity);
		int border = Draw.withOpacity(cfg.borderColor, cfg.hotbarOpacity);
		float r = Math.min(cfg.cornerRadius, HEIGHT / 2f);
		switch (style) {
			case ROUNDED -> Draw.panel(g, 0, 0, WIDTH, HEIGHT, r, bg, border);
			case BAR -> {
				g.fill(0, 0, WIDTH, HEIGHT, bg);
				g.fill(0, 0, WIDTH, 1, border);
			}
			case MINIMAL -> {
				for (int i = 0; i < 9; i++) slotBackground(g, cfg, 2 + i * SLOT + 1, 3, SLOT - 2, SLOT - 2, true);
			}
			default -> { }
		}

		// selected slot
		float s = cfg.selectedSlotScale * (1 + bump);
		float size = SLOT * s;
		float sx = 2 + highlightSlot * SLOT + (SLOT - size) / 2f;
		float sy = 2 + (SLOT - size) / 2f;
		int accent = cfg.selectedSlotColor | 0xFF000000;
		if (style == HotbarStyle.BAR) {
			g.fill(Math.round(sx), Math.round(sy), Math.round(sx + size), Math.round(sy + size), Draw.withOpacity(accent, 0.45f));
			g.fill(Math.round(sx), HEIGHT - 2, Math.round(sx + size), HEIGHT, accent);
		} else {
			Draw.panel(g, sx, sy, size, size, Math.min(r * 0.7f, size / 2f), accent, 0xAAE6E6EA);
		}

		String family = cfg.hudFontFamily;
		for (int i = 0; i < 9; i++) {
			int x = 2 + i * SLOT + 2;
			int y = 4;
			ItemStack stack = items.get(i);
			if (stack != null && !stack.isEmpty()) {
				RarityGlow.drawInHotbar(g, stack, x, y);
				if (player != null) g.item(player, stack, x, y, i + 1);
				else g.fakeItem(stack, x, y);
				g.itemDecorations(font, stack, x, y);
				dev.skyvisuals.skyblock.AbilityCooldowns.draw(g, stack, x, y);
			}
			if (cfg.showSlotNumbers) {
				g.pose().pushMatrix();
				g.pose().translate(x - 1, y - 2);
				g.pose().scale(0.5f, 0.5f);
				g.text(font, Fonts.literal(Integer.toString(i + 1), family), 0, 0, i == selected ? 0xFFFFFFFF : Draw.TEXT_DIM, false);
				g.pose().popMatrix();
			}
		}
	}

	private static void slotBackground(GuiGraphicsExtractor g, SkyVisualsConfig.Hud cfg, float x, float y, float w, float h, boolean small) {
		int bg = Draw.withOpacity(cfg.hotbarBackgroundColor | 0xFF000000, cfg.hotbarOpacity);
		int border = Draw.withOpacity(cfg.borderColor, cfg.hotbarOpacity);
		float r = Math.min(cfg.cornerRadius * (small ? 0.6f : 1f), Math.min(w, h) / 2f);
		if (cfg.hotbarStyle == HotbarStyle.BAR) {
			g.fill(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), bg);
		} else {
			Draw.panel(g, x, y, w, h, r, bg, border);
		}
	}
}
