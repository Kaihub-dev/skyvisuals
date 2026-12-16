package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.hud.RarityGlow;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Dropped items get a soft box in their rarity colour: the SkyBlock rarity from the lore, else the colour of the
 * item's name. Depth-tested like every world overlay, so nothing shows through walls.
 */
public final class ItemDropGlow {
	private ItemDropGlow() {}

	static void emitGizmos(float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (!SkyVisualsClient.cfg().world.itemDropGlow || mc.level == null || mc.player == null) return;
		for (ItemEntity item : mc.level.getEntitiesOfClass(ItemEntity.class, mc.player.getBoundingBox().inflate(32))) {
			int rgb = color(item.getItem());
			double x = item.xOld + (item.getX() - item.xOld) * partial;
			double y = item.yOld + (item.getY() - item.yOld) * partial;
			double z = item.zOld + (item.getZ() - item.zOld) * partial;
			AABB box = new AABB(x - 0.25, y, z - 0.25, x + 0.25, y + 0.5, z + 0.25);
			WorldDraw.box(box, 0xC0000000 | rgb, 1.5F, 0x30000000 | rgb);
		}
	}

	/** The colour for a stack: rarity, else its name colour, else white. */
	static int color(ItemStack stack) {
		RarityGlow.Rarity r = RarityGlow.of(stack);
		if (r != null) return r.rgb;
		Integer c = firstColor(stack.getHoverName());
		return c != null ? c : 0xFFFFFF;
	}

	private static Integer firstColor(Component c) {
		TextColor color = c.getStyle().getColor();
		if (color != null) return color.getValue() & 0xFFFFFF;
		for (Component s : c.getSiblings()) {
			Integer inner = firstColor(s);
			if (inner != null) return inner;
		}
		return null;
	}
}
