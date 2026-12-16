package dev.skyvisuals.anim;

import dev.skyvisuals.config.SkyVisualsConfig.ItemKind;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Sorts a held item into the per-item animation groups. */
public final class ItemKinds {
	private ItemKinds() {}

	public static ItemKind of(ItemStack stack) {
		if (stack.is(ItemTags.SWORDS)) return ItemKind.SWORD;
		if (stack.is(Items.BOW) || stack.is(Items.CROSSBOW)) return ItemKind.BOW;
		if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) return ItemKind.TOOL;
		return ItemKind.OTHER;
	}
}
