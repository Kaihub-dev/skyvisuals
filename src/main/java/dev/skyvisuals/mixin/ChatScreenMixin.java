package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyvisuals.chat.ChatLineAccess;
import dev.skyvisuals.chat.ChatStyler;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.chat.ImagePreview;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Unique;
import dev.skyvisuals.chat.ChatTabs;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Chat screen look and input. With the rounded input on, the input box is limited to the chat panel, can lose
 * focus, only takes typing while focused, and is clipped to its box.
 * <p>
 * Target class: {@link ChatScreen} (net.minecraft.client.gui.screens.ChatScreen, 26.2).
 */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin extends Screen {
	@Shadow
	protected EditBox input;

	@Shadow
	private ChatComponent.DisplayMode displayMode;

	@Unique
	private long skyvisuals$copiedAt;
	@Unique
	private int skyvisuals$copiedX;
	@Unique
	private int skyvisuals$copiedY;

	protected ChatScreenMixin(Component title) {
		super(title);
	}

	/** Target: {@code init()}, TAIL. Shrinks the input to the chat panel width and lets it lose focus. */
	@Inject(method = "init", at = @At("TAIL"))
	private void skyvisuals$panelInput(CallbackInfo ci) {
		if (!ChatStyler.cfg().roundedInput) return;
		this.input.setWidth(Math.max(40, ChatStyler.panelRight() - 4 - this.input.getX()));
		this.input.setCanLoseFocus(true);
	}

	/**
	 * Target: {@code extractRenderState(GuiGraphicsExtractor, int, int, float)}, the first
	 * {@code GuiGraphicsExtractor.fill(int, int, int, int, int)} — the input box background. Replaced by a rounded box
	 * the width of the chat panel.
	 */
	@WrapWithCondition(method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V", ordinal = 0))
	private boolean skyvisuals$inputBackground(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
		if (!ChatStyler.cfg().roundedInput) return true;
		int right = ChatStyler.panelRight();
		int r = Math.min(ChatStyler.cfg().cornerRadius, (y1 - y0) / 2);
		int border = this.input.isFocused() ? Draw.lerpColor(ChatStyler.borderColor(), ChatStyler.accent(), 0.7f) : ChatStyler.borderColor();
		Draw.panel(graphics, x0, y0 - 1, right - x0, y1 - y0 + 2, r, ChatStyler.panelColor(), border);
		return false;
	}

	/** Target: {@code extractRenderState(...)}, before {@code Screen.extractRenderState} (widgets): clip the input box. */
	@Inject(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private void skyvisuals$clipStart(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (ChatStyler.cfg().roundedInput) graphics.enableScissor(2, this.height - 15, ChatStyler.panelRight(), this.height - 1);
	}

	/** Target: same call, after it returns: end the clip. */
	@Inject(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
		shift = At.Shift.AFTER))
	private void skyvisuals$clipEnd(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (ChatStyler.cfg().roundedInput) graphics.disableScissor();
	}

	/** Target: {@code keyPressed(KeyEvent)}, HEAD. Ctrl+F turns chat search on and off; Enter sends nothing while searching. */
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$search(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!dev.skyvisuals.chat.ChatSearch.enabled()) return;
		if (event.key() == GLFW.GLFW_KEY_F && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
			dev.skyvisuals.chat.ChatSearch.toggle(this.input);
			cir.setReturnValue(true);
		} else if (dev.skyvisuals.chat.ChatSearch.active() && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
			cir.setReturnValue(true);
		}
	}

	/** Target: {@code removed()}, HEAD: closing chat ends the search. */
	@Inject(method = "removed", at = @At("HEAD"))
	private void skyvisuals$searchEnd(CallbackInfo ci) {
		dev.skyvisuals.chat.ChatSearch.stop();
		dev.skyvisuals.chat.NameMenu.close();
	}

	/** Target: {@code extractRenderState(...)}, TAIL. Draws the tab row above the chat. */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void skyvisuals$tabs(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ChatTabs.render(graphics, this.font, this.height, mouseX, mouseY);
		if (dev.skyvisuals.chat.ChatSearch.active()) {
			dev.skyvisuals.chat.ChatSearch.update(this.input.getValue());
			String label = "Search (Ctrl+F to stop)";
			int w = this.font.width(label) + 10;
			Draw.panel(graphics, 2, this.height - 30, w, 13, 5, Draw.PANEL, Draw.ACCENT_BRIGHT);
			graphics.text(this.font, label, 7, this.height - 27, Draw.TEXT, false);
		} else {
			String target = ChatTabs.targetLabel();
			if (target != null && !this.input.getValue().startsWith("/")) {
				int w = this.font.width(target) + 10;
				Draw.panel(graphics, 2, this.height - 30, w, 13, 5, Draw.PANEL, ChatStyler.accent());
				graphics.text(this.font, target, 7, this.height - 27, Draw.TEXT, false);
			}
		}
		dev.skyvisuals.chat.EmotePicker.render(graphics, this.font, this.input, this.height, mouseX, mouseY);
		if (Util.getMillis() - skyvisuals$copiedAt < 1200) {
			String note = "Copied";
			int w = this.font.width(note) + 10;
			Draw.panel(graphics, skyvisuals$copiedX + 6, skyvisuals$copiedY - 16, w, 13, 5, Draw.PANEL, Draw.BORDER);
			graphics.text(this.font, note, skyvisuals$copiedX + 11, skyvisuals$copiedY - 13, Draw.TEXT, false);
		}
		if (ChatStyler.cfg().imagePreviews) {
			Style hovered = skyvisuals$clickableAt(mouseX, mouseY);
			if (hovered != null && hovered.getClickEvent() instanceof ClickEvent.OpenUrl(java.net.URI uri) && ImagePreview.isImageLink(uri)) {
				ImagePreview.render(graphics, this.font, uri, mouseX, mouseY);
			}
		}
		dev.skyvisuals.chat.NameMenu.render(graphics, this.font, mouseX, mouseY);
	}

	/**
	 * Target: {@code handleChatInput(String, boolean)}, the call {@code ClientPacketListener.sendChat(String)} (typed
	 * text that is not a command). In the Party / Guild / Messages tab the line goes to that chat as /pc, /gc or /msg.
	 * The chat history keeps what you typed.
	 */
	@WrapOperation(method = "handleChatInput",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;sendChat(Ljava/lang/String;)V"))
	private void skyvisuals$tabChannel(ClientPacketListener connection, String message, Operation<Void> original) {
		String routed = dev.skyvisuals.Guard.call("chat tab channel", () -> ChatTabs.route(message), message);
		if (routed != null && !routed.equals(message) && routed.startsWith("/")) connection.sendCommand(routed.substring(1));
		else original.call(connection, message);
	}

	/** True when nothing under the mouse in the chat has its own click action. */
	@Unique
	private boolean skyvisuals$noClickAction(double mouseX, double mouseY) {
		Style style = skyvisuals$clickableAt(mouseX, mouseY);
		return style == null || style.getClickEvent() == null;
	}

	/** The style with a click or hover action under the mouse in the chat, or null. */
	@Unique
	private Style skyvisuals$clickableAt(double mouseX, double mouseY) {
		ActiveTextCollector.ClickableStyleFinder finder = new ActiveTextCollector.ClickableStyleFinder(this.font, (int) mouseX, (int) mouseY);
		this.minecraft.gui.hud.getChat().captureClickableText(finder, this.minecraft.getWindow().getGuiScaledHeight(), this.minecraft.gui.hud.getGuiTicks(), this.displayMode);
		return finder.result();
	}

	/**
	 * Target: {@code mouseClicked(MouseButtonEvent, boolean)}, HEAD. Tabs take the click; with the name menu on, a click
	 * or right-click on a player's line opens it; otherwise right-click on a chat line copies it (plain text);
	 * with the rounded input, clicking the input focuses it and clicking elsewhere unfocuses it.
	 */
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$click(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (dev.skyvisuals.chat.NameMenu.click(event.x(), event.y(), this.input)) {
			cir.setReturnValue(true);
			return;
		}
		if (event.button() == 0 && dev.skyvisuals.chat.EmotePicker.mouseClicked(this.input, this.font, this.height, event.x(), event.y())) {
			cir.setReturnValue(true);
			return;
		}
		if (event.button() == 1 && dev.skyvisuals.chat.NameMenu.enabled()) {
			GuiMessage message = ((ChatLineAccess) this.minecraft.gui.hud.getChat())
				.skyvisuals$messageAt(event.x(), event.y(), this.minecraft.getWindow().getGuiScaledHeight());
			if (message != null && dev.skyvisuals.chat.NameMenu.open(ChatText.plain(message.content().getString()), event.x(), event.y(), this.width, this.height)) {
				cir.setReturnValue(true);
				return;
			}
		}
		if (event.button() == 1 && ChatStyler.cfg().copyOnRightClick) {
			GuiMessage message = ((ChatLineAccess) this.minecraft.gui.hud.getChat())
				.skyvisuals$messageAt(event.x(), event.y(), this.minecraft.getWindow().getGuiScaledHeight());
			if (message != null) {
				this.minecraft.keyboardHandler.setClipboard(ChatText.plain(message.content().getString()));
				skyvisuals$copiedAt = Util.getMillis();
				skyvisuals$copiedX = (int) event.x();
				skyvisuals$copiedY = (int) event.y();
				cir.setReturnValue(true);
				return;
			}
		}
		if (event.button() != 0) return;
		if (ChatStyler.cfg().tabsEnabled) {
			ChatTabs.Tab tab = ChatTabs.layout(this.font, this.height).hit(event.x(), event.y());
			if (tab != null) {
				ChatTabs.select(tab);
				cir.setReturnValue(true);
				return;
			}
		}
		if (dev.skyvisuals.chat.NameMenu.enabled() && skyvisuals$noClickAction(event.x(), event.y())) {
			GuiMessage message = ((ChatLineAccess) this.minecraft.gui.hud.getChat())
				.skyvisuals$messageAt(event.x(), event.y(), this.minecraft.getWindow().getGuiScaledHeight());
			if (message != null && dev.skyvisuals.chat.NameMenu.open(ChatText.plain(message.content().getString()), event.x(), event.y(), this.width, this.height)) {
				cir.setReturnValue(true);
				return;
			}
		}
		if (ChatStyler.cfg().roundedInput) {
			boolean onInput = event.x() >= 2 && event.x() < ChatStyler.panelRight() && event.y() >= this.height - 15 && event.y() < this.height - 1;
			this.input.setFocused(onInput);
			this.setFocused(onInput ? this.input : null);
			if (onInput) {
				this.input.mouseClicked(event, doubleClick);
				cir.setReturnValue(true);
			}
		}
	}

	/**
	 * Target: {@code keyPressed(KeyEvent)}, HEAD. The emote picker takes Up/Down/Tab while it is open. While the input is unfocused it takes no keys: Enter/Tab refocus
	 * it instead of sending, Escape still closes the screen.
	 */
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void skyvisuals$unfocusedKeys(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (this.input.isFocused() && dev.skyvisuals.chat.EmotePicker.keyPressed(this.input, event.key())) {
			cir.setReturnValue(true);
			return;
		}
		if (!ChatStyler.cfg().roundedInput || this.input.isFocused() || event.isEscape()) return;
		int key = event.key();
		if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_TAB) {
			this.input.setFocused(true);
			this.setFocused(this.input);
		}
		cir.setReturnValue(true);
	}
}
