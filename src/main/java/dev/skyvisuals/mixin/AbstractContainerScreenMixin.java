package dev.skyvisuals.mixin;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.hud.RarityGlow;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import dev.skyvisuals.inventory.SlotLocks;
import dev.skyvisuals.skyblock.LeapMenu;
import dev.skyvisuals.skyblock.TerminalHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Final;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inventory look: rarity glow behind items and a themed hovered-slot highlight; slot locking and binding
 * ({@link SlotLocks}): clicks are checked before they are sent, and locks and bindings are drawn over the slots.
 * <p>
 * Target class: {@link AbstractContainerScreen} (26.2).
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin implements SlotLocks.Hovered {
	@Shadow
	protected @Nullable Slot hoveredSlot;
	@Shadow
	protected int leftPos;
	@Shadow
	protected int topPos;
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Shadow
	protected abstract void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput containerInput);

	@Override
	public @Nullable Slot skyvisuals$hoveredSlot() {
		return this.hoveredSlot;
	}

	/**
	 * Target: {@code slotClicked(Slot, int, int, ContainerInput)}, HEAD (cancellable): every click of a container
	 * screen goes through here before it is sent. Locked slots refuse it; a shift-click on a bound slot becomes a swap.
	 */
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$slotLocks(Slot slot, int slotId, int buttonNum, ContainerInput input, CallbackInfo ci) {
		if (TerminalHelper.blocks(self(), this.menu, slot, input)) {
			ci.cancel();
			return;
		}
		if (SlotLocks.onClick(this.menu, slot, buttonNum, input, (s, hotbar) -> this.slotClicked(s, s.index, hotbar, ContainerInput.SWAP))) ci.cancel();
	}

	private Screen self() {
		return (Screen) (Object) this;
	}

	/** Target: {@code extractSlots(GuiGraphicsExtractor, int, int)}, TAIL (pose at the screen corner): locks, bindings, terminal hints. */
	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void skyvisuals$drawSlotLocks(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		TerminalHelper.draw(graphics, self(), this.menu);
		SlotLocks.draw(graphics, this.menu, this.hoveredSlot, mouseX - this.leftPos, mouseY - this.topPos);
	}

	/** Target: {@code extractRenderState(GuiGraphicsExtractor, int, int, float)}, HEAD (cancellable): the leap menu replaces the chest. */
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$leapMenu(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		Screen s = self();
		if (!LeapMenu.handles(s)) return;
		this.hoveredSlot = null;
		LeapMenu.render(graphics, this.menu, s.width, s.height, mouseX, mouseY);
		ci.cancel();
	}

	/** Target: {@code mouseClicked(MouseButtonEvent, boolean)}, HEAD (cancellable): clicks pick a leap card. */
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$leapClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		Screen s = self();
		if (!LeapMenu.handles(s)) return;
		LeapMenu.click(this.menu, s.width, s.height, event.x(), event.y(), slot -> this.slotClicked(slot, slot.index, 0, ContainerInput.PICKUP));
		cir.setReturnValue(true);
	}

	/** Target: {@code mouseReleased(MouseButtonEvent)}, HEAD (cancellable): nothing under the leap menu sees the release. */
	@Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$leapRelease(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (LeapMenu.handles(self())) cir.setReturnValue(true);
	}

	/** Target: {@code keyPressed(KeyEvent)}, HEAD (cancellable): keys 1-5 pick a leap card. */
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$leapKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (LeapMenu.handles(self()) && LeapMenu.key(this.menu, event.key(), slot -> this.slotClicked(slot, slot.index, 0, ContainerInput.PICKUP))) {
			cir.setReturnValue(true);
		}
	}

	/** Target: {@code extractSlot(GuiGraphicsExtractor, Slot, int, int)}, HEAD: the glow goes under the item. */
	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void skyvisuals$rarity(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		RarityGlow.draw(graphics, slot.getItem(), slot.x, slot.y);
	}

	/** Target: private {@code extractSlotHighlightBack(GuiGraphicsExtractor)}, HEAD (cancellable): rounded accent highlight. */
	@Inject(method = "extractSlotHighlightBack", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$highlightBack(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!SkyVisualsClient.cfg().animations.themedSlotHighlight) return;
		ci.cancel();
		Slot s = this.hoveredSlot;
		if (s == null || !s.isHighlightable()) return;
		Draw.roundedRect(graphics, s.x - 1, s.y - 1, 18, 18, 4, Draw.withOpacity(Draw.ACCENT | 0xFF000000, 0.75F));
		Draw.roundedOutline(graphics, s.x - 1, s.y - 1, 18, 18, 4, Draw.ACCENT_BRIGHT);
	}

	/** Target: private {@code extractSlotHighlightFront(GuiGraphicsExtractor)}, HEAD (cancellable): a light sheen instead. */
	@Inject(method = "extractSlotHighlightFront", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$highlightFront(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!SkyVisualsClient.cfg().animations.themedSlotHighlight) return;
		ci.cancel();
		Slot s = this.hoveredSlot;
		if (s == null || !s.isHighlightable()) return;
		Draw.roundedRect(graphics, s.x - 1, s.y - 1, 18, 18, 4, 0x26FFFFFF);
	}
}
