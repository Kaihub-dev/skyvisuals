package dev.skyvisuals.chat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Client-side chat tabs. Filtering only hides lines in the chat view; every message is still received, logged and
 * kept in history exactly as vanilla does. Patterns are matched against the plain message text.
 */
public final class ChatTabs {
	public enum Tab { ALL("All"), MESSAGES("Messages"), PARTY("Party"), PUBLIC("Public"), GUILD("Guild");
		public final String label;
		Tab(String label) { this.label = label; }
	}

	private static Tab current = Tab.ALL;
	private static final Map<String, Pattern> PATTERNS = new HashMap<>();
	public static final int TAB_HEIGHT = 12;

	private ChatTabs() {}

	public static Tab current() {
		return SkyVisualsClient.cfg().chat.tabsEnabled ? current : Tab.ALL;
	}

	public static void select(Tab tab) {
		if (tab == current) return;
		current = tab;
		Minecraft.getInstance().gui.hud.getChat().rescaleChat();
	}

	public static boolean accepts(GuiMessage message) {
		if (ChatSearch.active() && !ChatSearch.accepts(ChatText.plain(message.content().getString()))) return false;
		Tab tab = current();
		if (tab == Tab.ALL) return true;
		return accepts(tab, ChatText.plain(message.content().getString()), SkyVisualsClient.cfg().chat);
	}

	/** Pure rule, exposed for tests and previews. */
	public static boolean accepts(Tab tab, String text, SkyVisualsConfig.Chat c) {
		boolean msg = matches(c.messagesPattern, text);
		boolean party = matches(c.partyPattern, text);
		boolean guild = matches(c.guildPattern, text);
		return switch (tab) {
			case ALL -> true;
			case MESSAGES -> msg;
			case PARTY -> party;
			case GUILD -> guild;
			case PUBLIC -> !msg && !party && !guild;
		};
	}

	private static boolean matches(String regex, String text) {
		if (regex == null || regex.isEmpty()) return false;
		Pattern p = PATTERNS.computeIfAbsent(regex, r -> {
			try {
				return Pattern.compile(r);
			} catch (PatternSyntaxException e) {
				return null;
			}
		});
		return p != null && p.matcher(text).matches();
	}

	/** Geometry of the tab row: x positions in GUI units. */
	public record Layout(int y, int[] x, int[] w) {
		public Tab hit(double mx, double my) {
			if (my < y || my >= y + TAB_HEIGHT) return null;
			for (int i = 0; i < x.length; i++) if (mx >= x[i] && mx < x[i] + w[i]) return Tab.values()[i];
			return null;
		}
	}

	public static Layout layout(Font font, int screenHeight) {
		Minecraft mc = Minecraft.getInstance();
		double scale = mc.options.chatScale().get();
		int lineH = (int) (9.0 * (mc.options.chatLineSpacing().get() + 1.0)) + ChatStyler.extraSpacing();
		int lines = mc.gui.hud.getChat().getLinesPerPage();
		int chatBottom = (int) Math.floor((screenHeight - 40) / scale);
		int topScaled = chatBottom - lines * lineH;
		int y = (int) Math.floor(topScaled * scale) - TAB_HEIGHT - 4;
		String family = SkyVisualsClient.cfg().chat.fontFamily;
		int[] xs = new int[Tab.values().length];
		int[] ws = new int[Tab.values().length];
		int x = 2;
		for (int i = 0; i < xs.length; i++) {
			int tw = font.width(Fonts.literal(Tab.values()[i].label, family)) + 12;
			xs[i] = x;
			ws[i] = tw;
			x += tw + 3;
		}
		return new Layout(Math.max(2, y), xs, ws);
	}

	public static void render(GuiGraphicsExtractor g, Font font, int screenHeight, int mouseX, int mouseY) {
		if (!SkyVisualsClient.cfg().chat.tabsEnabled) return;
		Layout l = layout(font, screenHeight);
		String family = SkyVisualsClient.cfg().chat.fontFamily;
		Tab sel = current();
		for (int i = 0; i < l.x.length; i++) {
			Tab t = Tab.values()[i];
			boolean hover = mouseX >= l.x[i] && mouseX < l.x[i] + l.w[i] && mouseY >= l.y && mouseY < l.y + TAB_HEIGHT;
			int bg = t == sel ? ChatStyler.accent() : (hover ? 0xE62A2B32 : ChatStyler.panelColor());
			Draw.panel(g, l.x[i], l.y, l.w[i], TAB_HEIGHT, TAB_HEIGHT / 2f, bg, ChatStyler.borderColor());
			Component label = Fonts.literal(t.label, family);
			g.text(font, label, l.x[i] + (l.w[i] - font.width(label)) / 2, l.y + 2, t == sel ? 0xFFFFFFFF : Draw.TEXT, false);
		}
	}
}
