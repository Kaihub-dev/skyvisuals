package dev.skyvisuals.chat;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.jspecify.annotations.Nullable;

/** Implemented on ChatComponent by ChatComponentMixin: finds the message drawn under a screen position. */
public interface ChatLineAccess {
	@Nullable GuiMessage skyvisuals$messageAt(double mouseX, double mouseY, int screenHeight);
}
