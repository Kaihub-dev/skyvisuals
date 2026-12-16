package dev.skyvisuals.hud;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.chat.ChatText;
import dev.skyvisuals.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Your active pet from SkyBlock's tab list "Pet:" widget: name, level and XP to the next level. */
public final class PetHud {
	public static final int WIDTH = 140, HEIGHT = 30;
	static final Pattern NAME = Pattern.compile("^\\[Lvl (\\d+)] (.+)$");
	static final Pattern XP = Pattern.compile("^([\\d,.]+[kM]?)/([\\d,.]+[kM]?) XP \\(([\\d.]+)%\\)");

	/** What the widget says: level, name, XP text ("1.2k/5k" or "MAX LEVEL") and progress 0..1. */
	public record Pet(int level, String name, String xp, float progress) {}

	private static Pet pet;
	private static long readAt = Long.MIN_VALUE;

	private PetHud() {}

	public static void tick(Minecraft mc) {
		if (!SkyVisualsClient.cfg().hud.petHud || mc.getConnection() == null || mc.level == null) {
			pet = null;
			return;
		}
		long now = mc.level.getGameTime();
		if (Math.abs(now - readAt) < 20) return;
		readAt = now;
		List<String> lines = new ArrayList<>();
		for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
			lines.add(ChatText.plain(mc.gui.hud.getTabList().getNameForDisplay(info).getString()));
		}
		pet = parse(lines);
	}

	/** The pet in tab list lines (in tab order), or null. Pure (unit-tested). */
	static Pet parse(List<String> lines) {
		for (int i = 0; i < lines.size(); i++) {
			if (!lines.get(i).strip().equals("Pet:")) continue;
			for (int j = i + 1; j < Math.min(lines.size(), i + 4); j++) {
				Matcher m = NAME.matcher(lines.get(j).strip());
				if (!m.find()) continue;
				String xp = "";
				float progress = 0;
				if (j + 1 < lines.size()) {
					String next = lines.get(j + 1).strip();
					Matcher x = XP.matcher(next);
					if (x.find()) {
						xp = x.group(1) + "/" + x.group(2);
						progress = Float.parseFloat(x.group(3)) / 100F;
					} else if (next.contains("MAX LEVEL")) {
						xp = "MAX LEVEL";
						progress = 1;
					}
				}
				return new Pet(Integer.parseInt(m.group(1)), m.group(2).strip(), xp, Math.clamp(progress, 0, 1));
			}
		}
		return null;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Pet p = pet;
		if (p == null || mc.getDebugOverlay().showDebugScreen()) return;
		int[] b = HudLayout.PET.base(g.guiWidth(), g.guiHeight());
		Font f = mc.font;
		int x = b[0], y = b[1];
		Draw.panel(g, x, y, WIDTH, HEIGHT, 5, 0xC0141517, 0x30FFFFFF);
		String lvl = "Lvl " + p.level();
		g.text(f, f.plainSubstrByWidth(p.name(), WIDTH - 14 - f.width(lvl)), x + 5, y + 4, 0xFFFFFFFF, false);
		g.text(f, lvl, x + WIDTH - 5 - f.width(lvl), y + 4, 0xFFFFD24A, false);
		int barW = WIDTH - 10;
		g.fill(x + 5, y + 16, x + 5 + barW, y + 19, 0x50FFFFFF);
		g.fill(x + 5, y + 16, x + 5 + Math.round(barW * p.progress()), y + 19, 0xFF7ED957);
		if (!p.xp().isEmpty()) g.text(f, p.xp(), x + 5, y + 20, Draw.TEXT_DIM, false);
	}
}
