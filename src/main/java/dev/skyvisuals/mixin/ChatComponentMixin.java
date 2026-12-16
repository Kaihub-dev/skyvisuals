package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.skyvisuals.chat.ChatFeatures;
import dev.skyvisuals.chat.ChatLineAccess;
import dev.skyvisuals.chat.ChatStyler;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Unique;
import dev.skyvisuals.chat.ChatTabs;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Chat look. Messages are still received, logged and stored exactly as in vanilla; only display is affected.
 * <p>
 * Target class: {@link ChatComponent} (net.minecraft.client.gui.components.ChatComponent, 26.2).
 */
@Mixin(ChatComponent.class)
abstract class ChatComponentMixin implements ChatLineAccess {
	private static final String RENDER = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V";

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	@Shadow
	private int chatScrollbarPos;

	@Shadow
	public abstract int getLinesPerPage();

	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private double getScale() {
		throw new AssertionError();
	}

	@Shadow
	private int getWidth() {
		throw new AssertionError();
	}

	@Unique
	private GuiMessage skyvisuals$lastAdded;

	/**
	 * Target: private {@code addMessage(Component, MessageSignature, GuiMessageSource, GuiMessageTag)}, the
	 * {@code Component} argument at HEAD. Collapses an exact repeat of the newest message into one line with a counter
	 * (the older copy is removed from display and history) and recolors highlight keywords. Display only.
	 */
	/** Target: same method, HEAD (cancellable). Chat filters: matching spam lines are not shown. */
	@Inject(method = "addMessage", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$filter(Component contents, net.minecraft.network.chat.MessageSignature signature,
			net.minecraft.client.multiplayer.chat.GuiMessageSource source, net.minecraft.client.multiplayer.chat.GuiMessageTag tag, CallbackInfo ci) {
		if (dev.skyvisuals.Guard.call("chat filters", () -> dev.skyvisuals.chat.ChatFilters.hide(contents.getString()), false)) ci.cancel();
	}

	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true)
	private Component skyvisuals$chatExtras(Component contents) {
		return dev.skyvisuals.Guard.call("chat collapse and highlight", () -> skyvisuals$chatExtrasUnguarded(contents), contents);
	}

	@Unique
	private Component skyvisuals$chatExtrasUnguarded(Component contents) {
		int count = ChatFeatures.repeatCount(contents);
		if (count > 1) {
			GuiMessage old = this.skyvisuals$lastAdded;
			if (old != null && !this.allMessages.isEmpty() && this.allMessages.getFirst() == old) {
				this.allMessages.removeFirst();
				this.trimmedMessages.removeIf(line -> line.parent() == old);
				contents = ChatFeatures.withCounter(contents, count);
			} else {
				ChatFeatures.resetRepeat();
				ChatFeatures.repeatCount(contents);
			}
		}
		return ChatFeatures.highlight(contents);
	}

	/** Target: {@code addMessageToQueue(GuiMessage)}, HEAD. Remembers the newest message for duplicate collapsing. */
	@Inject(method = "addMessageToQueue", at = @At("HEAD"))
	private void skyvisuals$rememberLast(GuiMessage message, CallbackInfo ci) {
		this.skyvisuals$lastAdded = message;
	}

	/** Same line geometry as {@code extractRenderState}: the message whose line is under the given GUI position. */
	@Override
	public GuiMessage skyvisuals$messageAt(double mouseX, double mouseY, int screenHeight) {
		double scale = this.getScale();
		int maxWidth = Mth.ceil(this.getWidth() / scale);
		int chatBottom = Mth.floor((screenHeight - 40) / scale);
		double spacing = this.minecraft.options.chatLineSpacing().get();
		int entryHeight = (int) (9 * (spacing + 1.0)) + ChatStyler.extraSpacing();
		double lx = mouseX / scale - 4;
		double ly = mouseY / scale;
		if (lx < -4 || lx > maxWidth + 8 || ly > chatBottom) return null;
		int index = (int) Math.floor((chatBottom - ly) / entryHeight);
		int visible = Math.min(this.trimmedMessages.size() - this.chatScrollbarPos, this.getLinesPerPage());
		if (index < 0 || index >= visible) return null;
		return this.trimmedMessages.get(index + this.chatScrollbarPos).parent();
	}

	/**
	 * Target: {@code addMessageToDisplayQueue(GuiMessage)}, HEAD. Lines hidden by the selected chat tab are not
	 * added to the visible list (the message stays in history and reappears when switching to "All").
	 */
	@Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$tabFilter(GuiMessage message, CallbackInfo ci) {
		if (!dev.skyvisuals.Guard.call("chat tabs", () -> ChatTabs.accepts(message), true)) ci.cancel();
	}

	/**
	 * Target: {@code addMessageToDisplayQueue(GuiMessage)}, call {@code GuiMessage.splitLines(Font, int)}. Wraps a
	 * restyled copy (font, shadow, timestamp) so wrapping uses the chosen font's real widths.
	 */
	@WrapOperation(method = "addMessageToDisplayQueue",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"))
	private List<FormattedCharSequence> skyvisuals$restyle(GuiMessage message, Font font, int maxWidth, Operation<List<FormattedCharSequence>> original) {
		return original.call(dev.skyvisuals.Guard.call("chat style", () -> ChatStyler.restyle(message), message), font, maxWidth);
	}

	/** Target: private {@code extractRenderState(ChatGraphicsAccess, int, int, DisplayMode)}, HEAD. Records mode/clock for the fade hook. */
	@Inject(method = RENDER, at = @At("HEAD"))
	private void skyvisuals$renderStart(ChatComponent.ChatGraphicsAccess graphics, int screenHeight, int ticks,
			ChatComponent.DisplayMode displayMode, CallbackInfo ci) {
		ChatStyler.renderingForeground = displayMode.foreground;
		ChatStyler.renderTicks = ticks;
	}

	/** Target: same method, local {@code backgroundOpacity}. Removes vanilla per-line backgrounds when the rounded panel is on. */
	@ModifyVariable(method = RENDER, at = @At("STORE"), name = "backgroundOpacity")
	private float skyvisuals$noLineBackground(float value) {
		return ChatStyler.cfg().backgroundEnabled ? 0.0F : value;
	}

	/** Target: same method, local {@code entryHeight}. Adds message spacing. */
	@ModifyVariable(method = RENDER, at = @At("STORE"), name = "entryHeight")
	private int skyvisuals$entryHeight(int value) {
		return value + ChatStyler.extraSpacing();
	}

	/** Target: same method, local {@code entryBottomToMessageY}. Keeps text centred in the taller entry. */
	@ModifyVariable(method = RENDER, at = @At("STORE"), name = "entryBottomToMessageY")
	private int skyvisuals$textOffset(int value) {
		return value + ChatStyler.extraSpacing() / 2;
	}

	/**
	 * Target: same method, before the second {@code forEachLine(...)} call (the text pass), i.e. after the vanilla
	 * background pass. Draws the rounded panel under the text.
	 */
	@Inject(method = RENDER, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/components/ChatComponent;forEachLine(Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;Lnet/minecraft/client/gui/components/ChatComponent$LineConsumer;)I",
		ordinal = 1))
	private void skyvisuals$panel(ChatComponent.ChatGraphicsAccess graphics, int screenHeight, int ticks, ChatComponent.DisplayMode displayMode,
			CallbackInfo ci, @Local(name = "count") int count, @Local(name = "chatBottom") int chatBottom,
			@Local(name = "entryHeight") int entryHeight, @Local(name = "maxWidth") int maxWidth) {
		if (!ChatStyler.cfg().backgroundEnabled) return;
		int lines;
		float alpha;
		if (displayMode.foreground) {
			lines = Math.max(count, this.getLinesPerPage());
			alpha = 1.0F;
		} else {
			lines = count;
			int newest = Math.min(this.chatScrollbarPos, this.trimmedMessages.size() - 1);
			alpha = newest < 0 ? 0 : ChatStyler.backgroundAlpha(ticks, this.trimmedMessages.get(newest).addedTime());
		}
		if (lines <= 0) return;
		ChatStyler.drawPanel(graphics, ChatStyler.chatPixelDensity(), -4, chatBottom - lines * entryHeight - 2, maxWidth + 8, chatBottom + 2, alpha);
	}

	/**
	 * Target: {@code forEachLine(AlphaCalculator, LineConsumer)}, call {@code AlphaCalculator.calculate(Line)}.
	 * Replaces the 10 s fade with the configured duration (unfocused chat only).
	 */
	@ModifyExpressionValue(method = "forEachLine", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/components/ChatComponent$AlphaCalculator;calculate(Lnet/minecraft/client/multiplayer/chat/GuiMessage$Line;)F"))
	private float skyvisuals$fade(float original, @Local GuiMessage.Line line) {
		if (ChatStyler.renderingForeground || !ChatStyler.customFade()) return original;
		return ChatStyler.backgroundAlpha(ChatStyler.renderTicks, line.addedTime());
	}

	/**
	 * Target: {@code addMessageToDisplayQueue(GuiMessage)} and {@code addMessageToQueue(GuiMessage)}, int constant
	 * {@code 100} — vanilla's chat history cap (visible lines and stored messages).
	 * Optional ({@code require = 0}): when another mod already changes this cap (sbcm, stfu, ...), that mod's limit is
	 * used and Sky Visuals' unlimited history setting has no effect, instead of the game failing to start.
	 */
	@ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100), require = 0)
	private int skyvisuals$historyLimit(int original) {
		return ChatStyler.cfg().unlimitedHistory ? ChatStyler.HISTORY_LIMIT : original;
	}

	/** Target: private {@code getWidth()}. Optional width override in GUI pixels. */
	@ModifyReturnValue(method = "getWidth()I", at = @At("RETURN"))
	private int skyvisuals$width(int original) {
		int w = ChatStyler.cfg().chatWidth;
		return w > 0 ? w : original;
	}

	/** Target: private {@code getHeight()}. Optional height override in GUI pixels. */
	@ModifyReturnValue(method = "getHeight()I", at = @At("RETURN"))
	private int skyvisuals$height(int original) {
		int h = ChatStyler.cfg().chatHeight;
		return h > 0 ? h : original;
	}

	/** Target: private {@code getLineHeight()}. Keeps lines-per-page consistent with the added spacing. */
	@ModifyReturnValue(method = "getLineHeight", at = @At("RETURN"))
	private int skyvisuals$lineHeight(int original) {
		return original + ChatStyler.extraSpacing();
	}
}
