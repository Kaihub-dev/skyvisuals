package dev.skyvisuals.mixin;

import dev.skyvisuals.Guard;
import dev.skyvisuals.inventory.ItemRenames;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Local item names ({@link ItemRenames}), shown only on this screen.
 * <p>
 * Target class: {@link ItemStack} (26.2), {@code getHoverName()}, RETURN.
 */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
	private void skyvisuals$rename(CallbackInfoReturnable<Component> cir) {
		Component name = cir.getReturnValue();
		Component renamed = Guard.call("item renames", () -> ItemRenames.rename((ItemStack) (Object) this, name), name);
		if (renamed != name) cir.setReturnValue(renamed);
	}
}
