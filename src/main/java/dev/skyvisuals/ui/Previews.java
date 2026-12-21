package dev.skyvisuals.ui;

import dev.skyvisuals.anim.SwingMath;
import dev.skyvisuals.blur.MotionBlurRenderer;
import dev.skyvisuals.chat.ChatTabs;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxSettings;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.cosmetics.Accessories;
import dev.skyvisuals.cosmetics.Cosmetics;
import dev.skyvisuals.hud.HotbarRenderer;
import dev.skyvisuals.hud.DungeonHud;
import dev.skyvisuals.skyblock.PartyDashboard;
import dev.skyvisuals.skyblock.DungeonParty;
import dev.skyvisuals.skyblock.SkySession;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.Fonts;
import dev.skyvisuals.render.RoundedRects;
import dev.skyvisuals.settings.Category;
import dev.skyvisuals.settings.SettingsRegistry;
import dev.skyvisuals.sky.SkyColors;
import dev.skyvisuals.sky.SkyboxManager;
import dev.skyvisuals.sky.SkyboxSelector;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Live previews in the right column of the settings panel. Each one is a small scene on a lit stage (a sky with hills,
 * or a spotlight), drawn with real game models and textures where it helps (your skin, a zombie, a textured block,
 * item icons, the hotbar), with the current values listed underneath. They read the config being edited.
 */
final class Previews {
	/** One line of the list under the stage; {@code swatch} is a colour shown before the value (0 for none). */
	private record Fact(String label, String value, int swatch) {
		Fact(String label, String value) {
			this(label, value, 0);
		}
	}

	/** The stage area. */
	private record Stage(int x, int y, int w, int h) {
		int cx() {
			return x + w / 2;
		}

		int cy() {
			return y + h / 2;
		}

		int bottom() {
			return y + h;
		}
	}

	private static final String[] HOTBAR_ICONS = {"diamond_sword", "bow", "arrow", "cooked_beef", "ender_pearl", "golden_apple", "diamond_pickaxe", "water_bucket", "emerald"};
	private static final int[] HOTBAR_COUNTS = {1, 1, 32, 12, 3, 5, 1, 1, 16};
	private static final Identifier ZOMBIE = Identifier.withDefaultNamespace("textures/entity/zombie/zombie.png");
	private static final Identifier GRASS_TOP = Identifier.withDefaultNamespace("textures/block/grass_block_top.png");
	private static final Identifier GRASS_SIDE = Identifier.withDefaultNamespace("textures/block/grass_block_side.png");
	private static final Identifier HALO = dev.skyvisuals.SkyVisualsClient.id("textures/cosmetics/halo.png");
	private static final int PANORAMA = 1024;
	private static final Identifier[] PANORAMA_FACES = new Identifier[4];
	static {
		for (int i = 0; i < 4; i++) PANORAMA_FACES[i] = Identifier.withDefaultNamespace("textures/gui/title/background/panorama_" + i + ".png");
	}
	private static final Identifier JOB_APPLICATION = dev.skyvisuals.SkyVisualsClient.id("textures/dungeons/job_application.png");
	private static final int[] LOGO_COLORS = {0xFFFF6FA5, 0xFF6EC6FF, 0xFFFFC94D, 0xFF7ED957, 0xFFB388FF};
	private static Figure figure;

	private Previews() {}

	private static Figure figure() {
		if (figure == null) figure = new Figure();
		return figure;
	}

	static Identifier itemTexture(String name) {
		return Identifier.withDefaultNamespace("textures/item/" + name + ".png");
	}

	static void render(Category category, GuiGraphicsExtractor g, Font font, SkyVisualsConfig cfg, int x, int y, int w, int h, float time,
			boolean expanded, boolean hover) {
		Draw.panel(g, x, y, w, h, 7, Draw.lerpColor(Draw.PANEL_SOLID, 0xFF090B19, .62f),
			hover ? Controls.headingColor() : 0x28FFFFFF);
		Draw.circle(g, x + 12, y + 12, 2.5f, 0xFF7AE3BC);
		String title = expanded ? category.title + " preview" : "Live preview";
		g.text(font, title, x + 20, y + 8, Draw.TEXT, false);
		String action = expanded ? "Close" : "Expand";
		g.text(font, action, x + w - font.width(action) - 9, y + 8, Controls.headingColor(), false);
		int rows = switch (category) {
			case COSMETICS -> 5;
			case SKYBOX, MOTION_BLUR -> 2;
			case MAIN_MENU, COMMANDS, ABOUT, DISCORD, NOW_PLAYING -> 3;
			default -> 4;
		};
		int sh = Math.max(80, h - 38 - rows * (h >= 228 ? 18 : 14));
		Stage st = new Stage(x + 7, y + 24, w - 14, sh);
		List<Fact> facts = new ArrayList<>();
		g.enableScissor(st.x, st.y, st.x + st.w, st.bottom());
		switch (category) {
			case THEME -> theme(g, font, cfg, st, time, facts);
			case ITEM_ANIMATION -> item(g, cfg.itemAnimation, st, time, facts);
			case ANIMATIONS -> animations(g, font, cfg.animations, st, time, facts);
			case COMBAT -> combat(g, font, cfg.combat, st, time, facts);
			case CHAT -> chat(g, font, cfg.chat, st, time, facts);
			case HUD -> hud(g, font, cfg.hud, st, time, facts);
			case MAIN_MENU -> mainMenu(g, font, cfg.mainMenu, st, time, facts);
			case WORLD -> world(g, cfg.world, st, time, facts);
			case CAMERA -> camera(g, font, cfg.camera, st, time, facts);
			case SKYBOX -> sky(g, font, cfg, st, time, facts);
			case MOTION_BLUR -> blur(g, cfg.motionBlur, st, time, facts);
			case SKYBLOCK -> skyblock(g, font, cfg.skyblock, st, time, facts);
			case SLAYERS -> {
				scenery(g, st, time, .45F);
				dev.skyvisuals.hud.SlayerHealthHud.preview(g, font, cfg.skyblock, st.cx(), st.cy(), st.w, st.h, time);
				facts.add(new Fact("Boss size", Math.round(cfg.world.slayerBossScale * 100) + "%"));
				facts.add(new Fact("Health HUD", onOff(cfg.skyblock.slayerHealth)));
				facts.add(new Fact("Panel scale", Math.round(cfg.skyblock.slayerScale * 100) + "%"));
				facts.add(new Fact("Preview", dev.skyvisuals.skyblock.SlayerEncounter.current() == null ? "Example" : "Live"));
			}
			case COMMANDS -> commands(g, font, cfg.commands, st, time, facts);
			case COSMETICS -> cosmetics(g, cfg.cosmetics, st, time, facts);
			case PERFORMANCE -> performance(g, font, cfg.performance, st, time, facts);
			case DUNGEONS -> dungeons(g, font, cfg.skyblock, st, time, facts);
			case DISCORD -> discord(g, font, cfg.discord, st, time, facts);
			case NOW_PLAYING -> nowPlaying(g, font, cfg.nowPlaying, st, time, facts);
			case SLOT_LOCKING -> slotLocking(g, cfg.slotLocks, st, time, facts);
			case ABOUT -> about(g, font, st, time, facts);
		}
		g.disableScissor();
		Draw.roundedOutline(g, st.x, st.y, st.w, st.h, 4, 0x30FFFFFF);
		drawFacts(g, font, facts, st.x, st.bottom() + 6, st.w, y + h - 4);
	}

	private static void drawFacts(GuiGraphicsExtractor g, Font font, List<Fact> facts, int x, int y, int w, int maxY) {
		int step = Math.clamp((maxY - y) / Math.max(1, facts.size()), 13, 23);
		for (int i = 0; i < facts.size() && y + 12 <= maxY; i++, y += step) {
			Fact f = facts.get(i);
			int ty = y + (step - 8) / 2;
			if (i > 0) g.fill(x + 2, y, x + w - 2, y + 1, 0x12FFFFFF);
			int chip = f.swatch() != 0 ? 13 : 0;
			int room = w - 12 - chip;
			String v = font.plainSubstrByWidth(f.value(), Math.max(room / 2, room - font.width(f.label())));
			int vx = x + w - 3 - font.width(v);
			g.text(font, font.plainSubstrByWidth(f.label(), room - font.width(v)), x + 3, ty, Draw.TEXT_DIM, false);
			g.text(font, v, vx, ty, Draw.TEXT, false);
			if (chip != 0) Draw.panel(g, vx - 11, ty - 1, 9, 9, 2, f.swatch() | 0xFF000000, 0x66FFFFFF);
		}
	}

	private static String onOff(boolean b) {
		return b ? "On" : "Off";
	}

	private static String pretty(String enumName) {
		return SettingsRegistry.prettyEnum(enumName);
	}

	// ---- stages ----

	/** Real game scenery: the title screen panorama (or the one your resource pack gives), slowly panning. */
	private static void daySky(GuiGraphicsExtractor g, Stage st, float time) {
		scenery(g, st, time, 0);
	}

	/**
	 * The four side faces of the panorama laid out as one strip, cropped to the band around the horizon and drifting
	 * sideways; {@code dim} 0..1 darkens it for scenes that put something in front.
	 */
	static void scenery(GuiGraphicsExtractor g, Stage st, float time, float dim) {
		float top = 0.22F, band = 0.62F;
		float scale = st.h / (PANORAMA * band);
		float faceW = PANORAMA * scale;
		float offset = (time * 6) % (faceW * 4);
		g.pose().pushMatrix();
		g.pose().translate(st.x - offset, st.y - PANORAMA * top * scale);
		g.pose().scale(scale, scale);
		for (int k = 0; k * faceW < offset + st.w + faceW; k++) {
			g.blit(RenderPipelines.GUI_TEXTURED, PANORAMA_FACES[k % 4], k * PANORAMA, 0, 0, 0, PANORAMA, PANORAMA, PANORAMA, PANORAMA);
		}
		g.pose().popMatrix();
		if (dim > 0) g.fill(st.x, st.y, st.x + st.w, st.bottom(), Math.round(dim * 255) << 24 | 0x0E0F13);
	}

	/** Dark studio stage: a soft spotlight in the accent colour and a floor shadow under the subject. */
	private static void spotlight(GuiGraphicsExtractor g, Stage st, float floorY) {
		scenery(g, st, 0, 0.72F);
		int glow = Draw.ACCENT_BRIGHT & 0xFFFFFF;
		Draw.circle(g, st.cx(), st.y + st.h * 0.45F, st.h * 0.48F, 0x10000000 | glow);
		Draw.circle(g, st.cx(), st.y + st.h * 0.45F, st.h * 0.32F, 0x14000000 | glow);
		g.fillGradient(st.x, (int) floorY, st.x + st.w, st.bottom(), 0x00000000, 0x40000000);
	}

	private static void shadow(GuiGraphicsExtractor g, float cx, float y, float w) {
		Draw.roundedRect(g, cx - w / 2, y - 3, w, 6, 3, 0x55000000);
	}

	static void icon(GuiGraphicsExtractor g, String item, float x, float y, float size, int color) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 16F, size / 16F);
		g.blit(RenderPipelines.GUI_TEXTURED, itemTexture(item), 0, 0, 0, 0, 16, 16, 16, 16, color);
		g.pose().popMatrix();
	}

	// ---- scenes ----

	private static void theme(GuiGraphicsExtractor g, Font font, SkyVisualsConfig cfg, Stage st, float time, List<Fact> facts) {
		ThemePalette t = ThemePalette.byName(cfg.theme.name);
		ThemeLandscape.draw(g, t, st.x, st.y, st.w, st.h);
		int bar = Math.min(182, st.w - 14);
		int bx = st.cx() - bar / 2;
		int by = st.bottom() - 26;
		Draw.panel(g, bx, by, bar, 20, 5, Draw.withOpacity(Draw.PANEL_SOLID, .94f), Draw.BORDER);
		float slot = bar / 9f;
		int current = (int) (time * .65f) % 9;
		Draw.roundedRect(g, bx + slot * current + 1, by + 1, slot - 2, 18, 4, Draw.ACCENT);
		Draw.roundedOutline(g, bx + slot * current + 1, by + 1, slot - 2, 18, 4, Draw.ACCENT_BRIGHT);
		float size = Math.min(16, slot - 2);
		for (int i = 0; i < 9; i++) icon(g, HOTBAR_ICONS[i], bx + slot * (i + .5f) - size / 2, by + 10 - size / 2, size, 0xFFFFFFFF);
		if (st.h > 95) {
			String name = pretty(HOTBAR_ICONS[current].toUpperCase(Locale.ROOT));
			int tw = font.width(name);
			Draw.panel(g, st.cx() - tw / 2 - 6, by - 20, tw + 12, 15, 4, Draw.withOpacity(Draw.PANEL_SOLID, .88f), Draw.BORDER);
			g.text(font, name, st.cx() - tw / 2, by - 16, t.text, false);
		}
		facts.add(new Fact("Theme", pretty(cfg.theme.custom ? cfg.theme.slot.name() : cfg.theme.name)));
		facts.add(new Fact(cfg.theme.custom ? "Slot fill" : "Accent", dev.skyvisuals.config.HexColorAdapter.toHex(Draw.ACCENT).replace("#FF", "#"), Draw.ACCENT));
		facts.add(new Fact(cfg.theme.custom ? "Accent" : "Highlight", dev.skyvisuals.config.HexColorAdapter.toHex(Draw.ACCENT_BRIGHT).replace("#FF", "#"), Draw.ACCENT_BRIGHT));
		facts.add(new Fact("Sky", pretty(t.skyPreset.name())));
	}

	private static void item(GuiGraphicsExtractor g, SkyVisualsConfig.ItemAnimation a, Stage st, float time, List<Fact> facts) {
		daySky(g, st, time);
		// crosshair
		g.fill(st.cx() - 4, st.cy(), st.cx() + 5, st.cy() + 1, 0xDDFFFFFF);
		g.fill(st.cx(), st.cy() - 4, st.cx() + 1, st.cy() + 5, 0xDDFFFFFF);
		// swing loop: one visual swing then a short rest, at the configured speed (haste ignored here)
		int duration = SwingMath.visualDurationTicks(6, -1, -1, a.ignoreHaste);
		float ticks = (time * 20f) % (duration / a.swingSpeedMultiplier + 16f);
		float p = SwingMath.progress(ticks, duration, a.swingSpeedMultiplier);
		float swing = p < 0 ? 0 : (float) Math.sin(Math.sqrt(p) * Math.PI);
		float bob = a.bobbing ? (float) Math.sin(time * 3) * st.h * 0.012F : 0;
		float size = st.h * 0.5F * a.itemScale;
		float hx = st.x + st.w * 0.72F + a.itemOffsetX * st.w * 0.2F;
		float hy = st.y + st.h * 0.74F - a.itemOffsetY * st.h * 0.2F + bob;
		g.pose().pushMatrix();
		if (a.minimalSwing) {
			g.pose().translate(hx, hy);
			g.pose().rotate((float) Math.toRadians(-40 * swing * a.minimalSwingStrength));
		} else {
			g.pose().translate(hx - st.w * 0.16F * swing, hy - st.h * 0.1F * (float) Math.sin(swing * Math.PI));
			g.pose().rotate((float) Math.toRadians(-75 * swing));
		}
		icon(g, "diamond_sword", -size / 2, -size / 2, size, 0xFFFFFFFF);
		g.pose().popMatrix();
		facts.add(new Fact("Swing speed", String.format(Locale.ROOT, "%.2fx", a.swingSpeedMultiplier)));
		facts.add(new Fact("Swing", a.minimalSwing ? "Minimal" : "Full"));
		facts.add(new Fact("Item size", String.format(Locale.ROOT, "%.2fx", a.itemScale)));
		facts.add(new Fact("Per item", onOff(a.perItem)));
	}

	private static void animations(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Animations a, Stage st, float time, List<Fact> facts) {
		daySky(g, st, time);
		if (a.inventoryOpen) {
			float cycle = 1.45F + a.inventoryOpenSeconds;
			boolean chest = a.animateChests && (int) (time / cycle) % 2 == 1;
			var motion = chest ? a.chestMotion : a.inventoryMotion;
			float progress = dev.skyvisuals.anim.Easing.outCubic((time % cycle) / a.inventoryOpenSeconds);
			float k = Math.min((st.w - 14) / 176F, (st.h - 45) / 76F);
			if (k > 0) {
				g.pose().pushMatrix();
				g.pose().translate(st.cx(), st.y + (st.h - 39) / 2F + motion.offset(progress) * k);
				g.pose().scale(k * motion.scale(progress), k * motion.scale(progress));
				g.pose().translate(-88, -38);
				Draw.panel(g, 0, 0, 176, 76, 4, 0xFFC6C6C6, 0xFF363636);
				g.text(font, chest ? "Chest" : "Inventory", 8, 6, 0xFF404040, false);
				for (int i = 0; i < 27; i++) {
					int x = 7 + i % 9 * 18, y = 17 + i / 9 * 18;
					g.fill(x, y, x + 18, y + 18, 0xFFFFFFFF);
					g.fill(x, y, x + 17, y + 17, 0xFF505050);
					g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
					if (chest ? i % 3 == 1 : i % 4 == 0) icon(g, HOTBAR_ICONS[(i / 3) % 9], x + 1, y + 1, 16, 0xFFFFFFFF);
				}
				if (progress < 1) g.fill(0, 0, 176, 76, motion.shade(progress));
				g.pose().popMatrix();
			}
		}
		int slots = 9;
		float scale = Math.min(1.2F, (st.w - 10) / 182F);
		float bx = st.cx() - 91 * scale;
		float by = st.bottom() - 30 * scale;
		float hop = (time * 0.9F) % slots;
		int from = (int) hop;
		float frac = hop - from;
		float slide = a.hotbarScroll ? dev.skyvisuals.anim.Easing.outCubic(Math.min(1, frac / Math.max(0.01F, a.hotbarScrollSeconds * 0.9F))) : 1;
		float pos = from + Math.min(1, slide);
		g.pose().pushMatrix();
		g.pose().translate(bx, by);
		g.pose().scale(scale, scale);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/hotbar"), 0, 1, 182, 22);
		for (int i = 0; i < slots; i++) icon(g, HOTBAR_ICONS[i], 3 + i * 20, 4, 16, 0xFFFFFFFF);
		g.pose().translate((pos % slots) * 20 - 1, 0);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/hotbar_selection"), 0, 0, 24, 23);
		g.pose().popMatrix();
		// item name popup over the bar, restarting with each new slot
		if (a.namePopup) {
			dev.skyvisuals.anim.Easing.Popup pp = dev.skyvisuals.anim.Easing.namePopup(frac / 0.9F * 1.1F, a.namePopupFadeIn, a.namePopupHold, a.namePopupFadeOut, 6);
			if (pp.alpha() > 0.02F) {
				String n = pretty(HOTBAR_ICONS[(from + 1) % slots]);
				int tw = font.width(n);
				float py = by - 18 + pp.offsetY();
				Draw.panel(g, st.cx() - tw / 2F - 6, py - 3, tw + 12, 14, 7, Draw.withOpacity(0xFF1E1F24, pp.alpha() * 0.85F), Draw.withOpacity(0x44FFFFFF, pp.alpha()));
				g.text(font, n, st.cx() - tw / 2, Math.round(py), Math.max(5, Math.round(pp.alpha() * 255)) << 24 | 0xFFFFFF, false);
			}
		}
		facts.add(new Fact("Smooth swing", onOff(a.smoothSwing)));
		facts.add(new Fact("Name popup", onOff(a.namePopup)));
		if (a.inventoryOpen) {
			facts.add(new Fact("Inventory", dev.skyvisuals.settings.SettingsRegistry.prettyEnum(a.inventoryMotion.name())));
			facts.add(new Fact("Chests", a.animateChests ? dev.skyvisuals.settings.SettingsRegistry.prettyEnum(a.chestMotion.name()) : "Off"));
		} else {
			facts.add(new Fact("Hotbar slide", onOff(a.hotbarScroll)));
			facts.add(new Fact("Inventory open", "Off"));
		}
	}

	private static void combat(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Combat c, Stage st, float time, List<Fact> facts) {
		float floor = st.y + st.h * 0.9F;
		spotlight(g, st, floor);
		float cycle = 1.4F;
		float t = (time % cycle) / cycle;
		float hit = t < 0.22F ? 1 - t / 0.22F : 0;
		int hitColor = c.hitColorEnabled ? c.hitColor : dev.skyvisuals.combat.HitEffects.VANILLA_HIT_COLOR;
		int boxH = (int) (st.h * 0.78F);
		int boxW = boxH / 2;
		float knock = hit * st.w * 0.05F;
		int cx = (int) (st.cx() + knock);
		shadow(g, cx, floor, boxW * 0.8F);
		if (hit > 0) Draw.circle(g, cx, floor - boxH * 0.5F, boxH * 0.42F, Draw.withOpacity(hitColor | 0xFF000000, 0.35F * hit));
		figure().draw(g, ZOMBIE, false, m -> {
			m.rightArm.xRot = -1.45F + (float) Math.sin(time * 2) * 0.08F;
			m.leftArm.xRot = -1.45F - (float) Math.sin(time * 2) * 0.08F;
			m.head.xRot = hit * -0.3F;
			m.hat.xRot = m.head.xRot;
		}, -5 - hit * 8, -32 + hit * 10, cx - boxW / 2, (int) floor - boxH, cx + boxW / 2, (int) floor);
		if (c.hitParticles && t < 0.5F) {
			int col = switch (c.hitParticleType) {
				case HEART -> 0xFFFF5A7A;
				case FLAME -> 0xFFFF9A3C;
				case SOUL_FIRE -> 0xFF5AE0FF;
				case END_ROD -> 0xFFFFFFFF;
				case ENCHANTED_HIT -> 0xFFB38CFF;
				default -> 0xFFFFE27A;
			};
			float pt = t / 0.5F;
			for (int i = 0; i < Math.min(c.hitParticleCount, 18); i++) {
				double ang = i * 2.39996;
				float r = boxH * (0.12F + pt * 0.32F);
				float px = cx + (float) Math.cos(ang) * r;
				float py = floor - boxH * 0.6F + (float) Math.sin(ang) * r * 0.7F + pt * pt * boxH * 0.15F;
				Draw.circle(g, px, py, 1.8F * (1 - pt) + 0.6F, Draw.withOpacity(col, 1 - pt));
			}
		}
		if (c.damageNumbers) {
			int col = Draw.withOpacity(c.damageNumberColor | 0xFF000000, 1 - t);
			g.pose().pushMatrix();
			g.pose().translate(cx + boxW * 0.55F, floor - boxH * 0.95F - t * st.h * 0.12F);
			float s = c.damageNumberScale * (1 + 0.4F * hit);
			g.pose().scale(s, s);
			g.text(font, "12.5k", -font.width("12.5k") / 2, 0, col, true);
			g.pose().popMatrix();
		}
		facts.add(new Fact("Hit color", c.hitColorEnabled ? "" : "Vanilla", c.hitColorEnabled ? c.hitColor : 0));
		facts.add(new Fact("Damage numbers", onOff(c.damageNumbers)));
		facts.add(new Fact("Hit sound", pretty(c.hitSound)));
		facts.add(new Fact("Kill sound", pretty(c.killSound)));
	}

	private static void chat(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Chat c, Stage st, float time, List<Fact> facts) {
		daySky(g, st, time);
		g.fill(st.x, st.y, st.x + st.w, st.bottom(), 0x30000000);
		String fam = c.fontFamily;
		int x = st.x + 5;
		int w = st.w - 10;
		String[] lines = {"<Steve> hello there!", "Party > Alex: ready?", "From Notch: hi", "<Kai> nice sky"};
		int lineH = 9 + c.messageSpacing;
		int panelH = lines.length * lineH + 6;
		int y = st.bottom() - panelH - 24 - (c.tabsEnabled ? 14 : 0);
		if (c.tabsEnabled) {
			int tx = x;
			for (ChatTabs.Tab t : ChatTabs.Tab.values()) {
				Component label = Fonts.literal(t.label, fam);
				int tw = font.width(label) + 8;
				if (tx + tw > x + w) break;
				boolean sel = t == ChatTabs.Tab.ALL;
				Draw.panel(g, tx, y, tw, 11, 5.5F, sel ? c.accentColor | 0xFF000000 : 0xE62A2B32, c.borderColor);
				g.text(font, label, tx + 4, y + 2, Draw.TEXT, false);
				tx += tw + 2;
			}
			y += 14;
		}
		// messages slide in one after another
		int shown = Math.min(lines.length, 1 + (int) ((time % 6F) / 0.7F));
		if (c.backgroundEnabled) {
			Draw.panel(g, x, y, w, panelH, c.cornerRadius, RoundedRects.withAlpha(c.backgroundColor | 0xFF000000, c.backgroundOpacity), c.borderColor);
		}
		for (int i = 0; i < shown; i++) {
			int ly = y + 3 + i * lineH;
			if (!c.backgroundEnabled) g.fill(x, ly, x + w, ly + lineH, 0x66000000);
			MutableComponent line = Component.empty();
			if (c.timestamps) line.append(Component.literal("[12:0" + i + "] ").withStyle(ChatFormatting.GRAY));
			line.append(lines[i]);
			g.text(font, Fonts.wrap(line, fam), x + 4, ly + c.messageSpacing / 2, 0xFFFFFFFF, c.textShadow);
		}
		int iy = st.bottom() - 18;
		if (c.roundedInput) Draw.panel(g, x, iy, w, 14, Math.min(c.cornerRadius, 7), RoundedRects.withAlpha(c.backgroundColor | 0xFF000000, c.backgroundOpacity), c.borderColor);
		else g.fill(x, iy, x + w, iy + 14, 0x80000000);
		g.text(font, Fonts.literal("Type a message" + ((int) (time * 2) % 2 == 0 ? "_" : ""), fam), x + 4, iy + 3, Draw.TEXT_DIM, c.textShadow);
		facts.add(new Fact("Font", pretty(fam)));
		facts.add(new Fact("Background", onOff(c.backgroundEnabled), c.backgroundEnabled ? c.backgroundColor : 0));
		facts.add(new Fact("Tabs", onOff(c.tabsEnabled)));
		facts.add(new Fact("Fade after", c.fadeOutSeconds + " s"));
	}

	private static void hud(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Hud hud, Stage st, float time, List<Fact> facts) {
		daySky(g, st, time);
		float scale = Math.min(1F, (st.w - 10) / (float) HotbarRenderer.WIDTH);
		boolean vanilla = hud.hotbarStyle == SkyVisualsConfig.HotbarStyle.VANILLA;
		float barScale = vanilla ? scale : Math.min((st.w - 6f) / HotbarRenderer.WIDTH, scale * hud.hotbarScale);
		int barY = st.bottom() - Math.round(24 * barScale) - 5;
		g.pose().pushMatrix();
		g.pose().translate(st.x + (st.w - HotbarRenderer.WIDTH * barScale) / 2F, barY);
		g.pose().scale(barScale, barScale);
		if (vanilla) {
			g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/hotbar"), 1, 1, 182, 22);
			g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/hotbar_selection"), 0, 0, 24, 23);
			for (int i = 0; i < 9; i++) {
				icon(g, HOTBAR_ICONS[i], 4 + i * 20, 4, 16, 0xFFFFFFFF);
				if (HOTBAR_COUNTS[i] > 1) {
					String n = String.valueOf(HOTBAR_COUNTS[i]);
					g.text(font, n, 4 + i * 20 + 17 - font.width(n), 13, 0xFFFFFFFF, true);
				}
			}
		} else {
			HotbarRenderer.drawBar(g, font, hud, 0, i -> ItemStack.EMPTY, null);
			for (int i = 0; i < 9; i++) icon(g, HOTBAR_ICONS[i], 4 + i * 20, 4, 16, 0xFFFFFFFF);
		}
		g.pose().popMatrix();
		g.pose().pushMatrix();
		g.pose().translate(st.cx() - 91 * scale, barY - 12);
		g.pose().scale(scale, scale);
		for (int i = 0; i < 10; i++) {
			if (hud.healthStyle == SkyVisualsConfig.StatStyle.VANILLA) {
				int y = i == (int) (time * 4) % 10 ? -1 : 0;
				g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/heart/container"), i * 8, y, 9, 9);
				g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/heart/full"), i * 8, y, 9, 9);
			}
			if (hud.hungerStyle == SkyVisualsConfig.StatStyle.VANILLA) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/food_empty"), 173 - i * 8, 0, 9, 9);
				g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/food_full"), 173 - i * 8, 0, 9, 9);
			}
		}
		dev.skyvisuals.hud.StatRenderer.preview(g, hud);
		g.pose().popMatrix();
		facts.add(new Fact("Hotbar", pretty(hud.hotbarStyle.name())));
		facts.add(new Fact("Health", pretty(hud.healthStyle.name())));
		facts.add(new Fact("Hunger", pretty(hud.hungerStyle.name())));
		facts.add(new Fact("Hotbar size", String.format(Locale.ROOT, "%.2fx", hud.hotbarScale)));
	}

	private static void mainMenu(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.MainMenu m, Stage st, float time, List<Fact> facts) {
		g.fill(st.x, st.y, st.x + st.w, st.bottom(), 0xFFFFF6FA);
		float shift = (time * 5) % 16;
		for (int row = -1; row * 16 < st.h + 16; row++) {
			for (int col = -1; col * 16 < st.w + 16; col++) {
				Draw.circle(g, st.x + col * 16 + (row % 2 == 0 ? 0 : 8) + shift, st.y + row * 16 + shift / 2, 4, 0xFFFBD3E6);
			}
		}
		int side = st.w * 2 / 5;
		g.fill(st.x, st.y, st.x + side, st.bottom(), 0xEBFFFFFF);
		g.fill(st.x + side, st.y, st.x + side + 1, st.bottom(), 0xFFF4A6C8);
		Draw.panel(g, st.x + 4, st.y + 5, side - 8, 18, 7, 0xFFFFE6F1, 0xFFF4A6C8);
		String logo = "Sky";
		int lx = st.x + (side - font.width(logo)) / 2;
		for (int i = 0; i < logo.length(); i++) {
			String ch = String.valueOf(logo.charAt(i));
			g.text(font, ch, lx, st.y + 10 + Math.round((float) Math.sin(time * 3 + i) * 1.2F), LOGO_COLORS[i], true);
			lx += font.width(ch);
		}
		String[] labels = {"Singleplayer", "Multiplayer", "Options", "Quit"};
		int sel = (int) (time / 1.2F) % labels.length;
		for (int i = 0; i < labels.length; i++) {
			int ly = st.y + 32 + i * 12;
			if (i == sel) g.text(font, "♥", st.x + 3, ly, 0xFFFF6FA5, false);
			g.text(font, font.plainSubstrByWidth(labels[i], side - 14), st.x + 11 + (i == sel ? 2 : 0), ly, i == sel ? 0xFFFF6FA5 : 0xFFC2457E, false);
		}
		int boxH = (int) (st.h * 0.72F);
		int cx = st.x + side + (st.w - side) / 2;
		int bottom = st.bottom() - 8 + (int) (Math.sin(time * 2.2) * 1.5);
		Draw.roundedRect(g, cx - boxH * 0.18F, st.bottom() - 11, boxH * 0.36F, 5, 2.5F, 0x33C2457E);
		figure().draw(g, Figure.yourSkin(), md -> {
			Figure.idle(md, time);
			if (time % 5 < 2) md.leftArm.zRot = -2.55F - (float) Math.sin(time * 9) * 0.35F;
		}, -4, -20, cx - boxH / 4, bottom - boxH, cx + boxH / 4, bottom);
		if (!m.enabled) {
			g.fill(st.x, st.y, st.x + st.w, st.bottom(), 0x99000000);
			g.text(font, "Off", st.cx() - font.width("Off") / 2, st.cy() - 4, 0xFFFFFFFF, true);
		}
		facts.add(new Fact("Custom menu", onOff(m.enabled)));
		facts.add(new Fact("Join button", m.quickJoinServer.isBlank() ? "None" : m.quickJoinServer));
		facts.add(new Fact("Vanilla button", onOff(m.showVanillaButton)));
	}

	private static void world(GuiGraphicsExtractor g, SkyVisualsConfig.World w, Stage st, float time, List<Fact> facts) {
		daySky(g, st, time);
		if (w.customFog) {
			int fog = w.customFogColor ? w.fogColor : 0xFFC8D8F0;
			g.fillGradient(st.x, st.y + st.h / 3, st.x + st.w, st.bottom(), fog & 0xFFFFFF, Draw.withOpacity(fog | 0xFF000000, 0.65F));
		}
		if (w.showRain) {
			for (int i = 0; i < 26; i++) {
				float rx = st.x + (i * 37 % st.w) + (time * 20) % 6;
				float ry = st.y + ((time * 160 + i * 53) % (st.h + 20)) - 20;
				g.fill((int) rx, (int) ry, (int) rx + 1, (int) ry + 6, 0x66C8DCFF);
			}
		}
		if (w.selfScale < 1 || w.playerScale < 1) {
			int ground = st.bottom() - 10;
			for (int i = 0; i < 2; i++) {
				int x = st.x + st.w * (1 + 2 * i) / 4;
				int size = Math.round(Math.min(st.w * .6F, st.h * .76F) * (i == 0 ? w.selfScale : w.playerScale));
				shadow(g, x, ground, size * .4F);
				figure().draw(g, Figure.yourSkin(), m -> Figure.idle(m, time), -4, i == 0 ? 20 : -20,
					x - size / 4, ground - size, x + size / 4, ground);
			}
			facts.add(new Fact("You", Math.round(w.selfScale * 100) + "%"));
			facts.add(new Fact("Others", Math.round(w.playerScale * 100) + "%"));

			return;
		}
		float size = Math.min(st.w * 0.3F, st.h * 0.32F);
		float bob = (float) Math.sin(time * 1.5) * 2;
		shadow(g, st.cx(), st.cy() + size * 1.25F, size * 1.4F);
		cube(g, st.cx(), st.cy() + bob, size, w.customOutline, w.outlineColor, w.outlineWidth, w.customOutline && w.outlineFill ? w.outlineFillColor : 0);
		facts.add(new Fact("Block outline", w.customOutline ? "" : "Vanilla", w.customOutline ? w.outlineColor : 0));
		facts.add(new Fact("Outline width", w.customOutline ? String.format(Locale.ROOT, "%.1f", w.outlineWidth) : "-"));
		facts.add(new Fact("Fog", onOff(w.customFog)));
		facts.add(new Fact("Rain", w.showRain ? "Shown" : "Hidden"));
	}

	/**
	 * An isometric grass block drawn from the real block textures: each face is a 64x64 square mapped onto the screen by
	 * an affine matrix. The outline is drawn on the faces' edges.
	 */
	private static void cube(GuiGraphicsExtractor g, float cx, float cy, float s, boolean custom, int outline, float width, int fill) {
		float c = 0.866F * s / 64;
		float h = 0.5F * s / 64;
		float v = s / 64;
		Matrix3x2f top = new Matrix3x2f(c, h, -c, h, 0, -s);
		Matrix3x2f left = new Matrix3x2f(c, h, 0, v, -0.866F * s, -0.5F * s);
		Matrix3x2f right = new Matrix3x2f(c, -h, 0, v, 0, 0);
		int edge = custom ? outline : 0xAA000000;
		int t = custom ? Math.max(1, Math.round(width * 0.8F)) : 1;
		face(g, cx, cy, top, GRASS_TOP, 0xFF86C46A, fill, edge, t);
		face(g, cx, cy, left, GRASS_SIDE, 0xFFE0E0E0, fill, edge, t);
		face(g, cx, cy, right, GRASS_SIDE, 0xFFB4B4B4, fill, edge, t);
	}

	private static void face(GuiGraphicsExtractor g, float cx, float cy, Matrix3x2f m, Identifier tex, int color, int fill, int edge, int t) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().mul(m);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0, 0, 64, 64, 16, 16, 16, 16, color);
		if (fill != 0) g.fill(0, 0, 64, 64, fill);
		g.fill(0, 0, 64, t, edge);
		g.fill(0, 64 - t, 64, 64, edge);
		g.fill(0, t, t, 64 - t, edge);
		g.fill(64 - t, t, 64, 64 - t, edge);
		g.pose().popMatrix();
	}

	private static void camera(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Camera c, Stage st, float time, List<Fact> facts) {
		// the landscape zooms in and out between 1x and the zoom strength
		float wave = 0.5F - 0.5F * (float) Math.cos(time * 1.2);
		float zoom = 1 + (c.zoomFactor - 1) * wave;
		g.pose().pushMatrix();
		g.pose().translate(st.cx(), st.cy());
		g.pose().scale(zoom, zoom);
		g.pose().translate(-st.cx(), -st.cy());
		daySky(g, st, time);
		cube(g, st.cx(), st.cy() + st.h * 0.12F, st.h * 0.08F, false, 0, 0, 0);
		g.pose().popMatrix();
		if (!c.fullbright) {
			float night = 0.5F + 0.5F * (float) Math.sin(time * 0.6);
			g.fill(st.x, st.y, st.x + st.w, st.bottom(), Math.round(night * 0x90) << 24 | 0x0A0A28);
		}
		g.fill(st.cx() - 4, st.cy(), st.cx() + 5, st.cy() + 1, 0xDDFFFFFF);
		g.fill(st.cx(), st.cy() - 4, st.cx() + 1, st.cy() + 5, 0xDDFFFFFF);
		if (c.lowHealthWarning) {
			int a = Math.round(0x70 * (0.5F + 0.5F * (float) Math.sin(time * 4)));
			int edge = a << 24 | 0xE01010;
			g.fillGradient(st.x, st.y, st.x + st.w, st.y + 14, edge, 0x00E01010);
			g.fillGradient(st.x, st.bottom() - 14, st.x + st.w, st.bottom(), 0x00E01010, edge);
		}
		String label = String.format(Locale.ROOT, "%.1fx", zoom);
		Draw.panel(g, st.x + 4, st.y + 4, font.width(label) + 8, 12, 6, 0xAA1E1F24, 0x44FFFFFF);
		g.text(font, label, st.x + 8, st.y + 6, 0xFFFFFFFF, false);
		int hidden = (c.hideNausea ? 1 : 0) + (c.hidePortalSwirl ? 1 : 0) + (c.hidePumpkin ? 1 : 0) + (c.hideBlindness ? 1 : 0) + (c.hideDarkness ? 1 : 0);
		facts.add(new Fact("Zoom", String.format(Locale.ROOT, "%.1fx", c.zoomFactor)));
		facts.add(new Fact("Fullbright", onOff(c.fullbright)));
		facts.add(new Fact("Hidden overlays", hidden + " of 5"));
		facts.add(new Fact("Low health glow", onOff(c.lowHealthWarning)));
	}

	private static void sky(GuiGraphicsExtractor g, Font font, SkyVisualsConfig cfg, Stage st, float time, List<Fact> facts) {
		SkyboxSettings s = SkyboxSelector.select(cfg.skybox, dev.skyvisuals.SkyVisualsClient.settings().skyTarget());
		if (s == null) {
			daySky(g, st, time);
			facts.add(new Fact("Sky", "Vanilla"));
			return;
		}
		float b = s.brightness;
		int tint = 0xFF000000
			| Math.min(255, Math.round((s.tint >> 16 & 255) * b)) << 16
			| Math.min(255, Math.round((s.tint >> 8 & 255) * b)) << 8
			| Math.min(255, Math.round((s.tint & 255) * b));
		String mode;
		switch (s.mode) {
			case PRESET -> {
				int[] stops = SkyColors.stops(s.preset, ThemePalette.byName(cfg.theme.name));
				int band = st.h / (stops.length - 1) + 1;
				for (int i = 0; i < stops.length - 1; i++) {
					g.fillGradient(st.x, st.y + i * band, st.x + st.w, st.y + (i + 1) * band, mul(stops[i], tint), mul(stops[i + 1], tint));
				}
				for (int i = 0; i < 40; i++) {
					float tw = 0.5F + 0.5F * (float) Math.sin(time * 2 + i);
					int sx = st.x + (i * 47 % st.w);
					int sy = st.y + (i * 29 % Math.max(1, st.h / 2));
					g.fill(sx, sy, sx + 1, sy + 1, Math.round(tw * 120) << 24 | 0xFFFFFF);
				}
				mode = pretty(s.preset.name());
			}
			case DAY_NIGHT_BLEND -> {
				thumb(g, SkyboxManager.textureId(s.dayImagePath), st.x, st.y, st.w / 2, st.h, 0, tint);
				thumb(g, SkyboxManager.textureId(s.nightImagePath), st.x + st.w / 2, st.y, st.w - st.w / 2, st.h, 0, tint);
				mode = "Day / night";
			}
			case FRAME_SEQUENCE -> {
				g.fill(st.x, st.y, st.x + st.w, st.bottom(), 0xFF202128);
				String status = SkyboxManager.sequenceStatus();
				g.textWithWordWrap(font, Component.literal(status.isEmpty() ? "Frames load when the sky is first drawn in a world" : status),
					st.x + 6, st.y + 6, st.w - 12, Draw.TEXT_DIM, false);
				mode = "Frames";
			}
			default -> {
				thumb(g, SkyboxManager.textureId(s.staticImagePath), st.x, st.y, st.w, st.h, SkyboxSelector.uOffset(s, time), tint);
				mode = pretty(s.mode.name());
			}
		}
		if (s.mode == SkyVisualsConfig.SkyboxMode.PRESET) ThemeLandscape.treeline(g, st.x, st.y, st.w, st.h);
		facts.add(new Fact("Sky", mode));
		facts.add(new Fact("Brightness", String.format(Locale.ROOT, "%.2f", s.brightness)));
	}

	private static void thumb(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, float u, int tint) {
		if (id == null) {
			g.fill(x, y, x + w, y + h, 0xFF3A1F24);
			g.text(net.minecraft.client.Minecraft.getInstance().font, "Image missing", x + 4, y + 4, Draw.ERROR, false);
			return;
		}
		g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, u * 256f, 0f, w, h, 256, 128, 256, 128, tint);
	}

	private static int mul(int a, int b) {
		int r = (a >> 16 & 255) * (b >> 16 & 255) / 255;
		int gg = (a >> 8 & 255) * (b >> 8 & 255) / 255;
		int bb = (a & 255) * (b & 255) / 255;
		return 0xFF000000 | r << 16 | gg << 8 | bb;
	}

	private static void blur(GuiGraphicsExtractor g, SkyVisualsConfig.MotionBlur m, Stage st, float time, List<Fact> facts) {
		daySky(g, st, time);
		float weight = m.enabled ? MotionBlurRenderer.weight(m) : 0;
		float travel = st.w - 36;
		float frameDt = 1 / 60f;
		float size = Math.min(28, st.h * 0.3F);
		// ghosts at earlier frames with exponentially decaying weight, like the accumulation buffer
		for (int i = 14; i >= 0; i--) {
			float a = i == 0 ? 1f : (float) Math.pow(weight, i) * (1 - weight);
			if (a < 0.03f) continue;
			float t = time - i * frameDt;
			float px = st.x + 18 + (float) (Math.sin(t * 2.6) * 0.5 + 0.5) * travel;
			g.pose().pushMatrix();
			g.pose().translate(px, st.cy());
			g.pose().rotate(t * 5);
			icon(g, "ender_pearl", -size / 2, -size / 2, size, Draw.withOpacity(0xFFFFFFFF, Math.min(1, a * (i == 0 ? 1 : 1.6F))));
			g.pose().popMatrix();
		}
		facts.add(new Fact("Motion blur", onOff(m.enabled)));
		facts.add(new Fact("Strength", String.format(Locale.ROOT, "%.2f", m.strength)));
	}

	private static void skyblock(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.SkyBlock sb, Stage st, float time, List<Fact> facts) {
		daySky(g, st, time);
		if (sb.sessionTracker) {
			var stats = SkySession.stats();
			DungeonHud.drawSession(g, font, st.cx() - DungeonHud.SESSION_W / 2, st.cy() - DungeonHud.SESSION_H / 2, stats);
			facts.add(new Fact("Time", stats.time()));
			facts.add(new Fact("Gained", stats.earned()));
			facts.add(new Fact("Spent", stats.spent()));
			facts.add(new Fact("Coins / h", stats.hourly()));
			return;
		}
		float size = Math.min(st.w * 0.2F, st.h * 0.2F);
		float cy = st.y + st.h * 0.68F;
		boolean valid = (time % 3) < 2.2F;
		int col = valid ? sb.etherWarpColor : sb.etherWarpInvalidColor;
		cube(g, st.cx(), cy, size, sb.etherWarp, col, 2.5F, sb.etherWarp && sb.etherWarpFill ? (col & 0xFFFFFF) | 0x44000000 : 0);
		int pw = st.w - 12;
		int px = st.x + 6;
		int py = st.y + 6;
		Draw.panel(g, px, py, pw, 46, 6, 0xDD1E1F24, 0x44FFFFFF);
		g.text(font, "Slayer", px + 6, py + 4, Draw.ACCENT_BRIGHT, false);
		int secs = 24 + (int) time % 30;
		String[][] rows = {{"Boss", "0:" + secs}, {"Kills", "14 (22.4/h)"}, {"RNG", "1,204 XP"}};
		for (int i = 0; i < rows.length; i++) {
			g.text(font, rows[i][0], px + 6, py + 15 + i * 10, Draw.TEXT_DIM, false);
			g.text(font, rows[i][1], px + pw - 6 - font.width(rows[i][1]), py + 15 + i * 10, Draw.TEXT, false);
		}
		facts.add(new Fact("Ether warp", onOff(sb.etherWarp), sb.etherWarp ? sb.etherWarpColor : 0));
		facts.add(new Fact("Slayer tracker", onOff(sb.slayerTracker)));
		facts.add(new Fact("Ability cooldowns", onOff(sb.abilityCooldowns)));
		facts.add(new Fact("Beacon helper", onOff(sb.beaconHelper)));
	}

	private static void commands(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Commands c, Stage st, float time, List<Fact> facts) {
		spotlight(g, st, st.bottom());
		String[][] rows = {{"Alex", "!f7", "/joininstance CATACOMBS_FLOOR_SEVEN"}, {"Alex", "!tps", "/pc TPS: 20.0"}, {"Bob", "!warp", "/p warp"}};
		int shown = Math.min(rows.length * 2, 1 + (int) ((time % 7F) / 0.8F));
		int y = st.y + 8;
		int maxW = st.w - 30;
		for (int i = 0; i < shown && y + 14 < st.bottom(); i++) {
			String[] r = rows[i / 2];
			boolean reply = i % 2 == 1;
			String text = font.plainSubstrByWidth(reply ? "→ " + r[2] : r[0] + ": " + r[1], maxW - 10);
			int bw = font.width(text) + 10;
			int bx = reply ? st.x + st.w - 6 - bw : st.x + 6;
			Draw.panel(g, bx, y, bw, 14, 7, reply ? Draw.ACCENT | 0xFF000000 : 0xFF2E5FAF, reply ? Draw.ACCENT_BRIGHT : 0xFF5B8CDF);
			g.text(font, text, bx + 5, y + 3, 0xFFFFFFFF, false);
			y += 18;
		}
		facts.add(new Fact("Party commands", onOff(c.enabled)));
		facts.add(new Fact("Cooldown", String.format(Locale.ROOT, "%.1f s", c.globalCooldownSeconds)));
		facts.add(new Fact("Whitelist", onOff(c.whitelistEnabled)));
	}

	private static void cosmetics(GuiGraphicsExtractor g, SkyVisualsConfig.Cosmetics c, Stage st, float time, List<Fact> facts) {
		float floor = st.y + st.h * 0.92F;
		spotlight(g, st, floor);
		int boxH = (int) Math.min(st.h * 0.75F, st.w * .7F);
		int cx = st.cx();
		shadow(g, cx, floor, boxH * 0.4F);
		// your skin, seen turning through a full rotation, wearing the outfit exactly as the world draws it
		float yaw = 150 + time * 28;
		figure().draw(g, Figure.yourSkin(), m -> Figure.idle(m, time), Figure.Outfit.of(c, time * 20), -5, yaw,
			cx - boxH / 4, (int) floor - boxH, cx + boxH / 4, (int) floor);
		facts.add(new Fact("Cape", pretty(c.cape)));
		facts.add(new Fact("Wings", pretty(c.wings)));
		facts.add(new Fact("Hat", Accessories.ALL.containsKey(c.hat) ? Accessories.get(c.hat).name() : "None"));
		facts.add(new Fact("Back", Accessories.ALL.containsKey(c.back) ? Accessories.get(c.back).name() : "None"));
		facts.add(new Fact("Buddy", Accessories.ALL.containsKey(c.shoulder) ? Accessories.get(c.shoulder).name() : "None"));
	}

	private static void performance(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Performance p, Stage st, float time, List<Fact> facts) {
		g.fillGradient(st.x, st.y, st.x + st.w, st.bottom(), 0xFF14261C, 0xFF0D1812);
		// top-down radar: you in the middle, things beyond their limit are not drawn (faded here)
		float r = Math.min(st.w, st.h) * 0.44F;
		float cx = st.cx();
		float cy = st.cy();
		for (int i = 1; i <= 3; i++) Draw.roundedOutline(g, cx - r * i / 3, cy - r * i / 3, r * 2 * i / 3, r * 2 * i / 3, r * i / 3, 0x3355FF99);
		float sweep = time * 1.6F;
		for (int i = 0; i < 14; i++) {
			float a = sweep - i * 0.05F;
			float len = r;
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate(a);
			g.fill(0, 0, (int) len, 1, Math.round(0x50 * (1 - i / 14F)) << 24 | 0x55FF99);
			g.pose().popMatrix();
		}
		float maxBlocks = 64;
		int[][] things = {{0, 12}, {0, 40}, {1, 20}, {1, 55}, {2, 30}, {3, 8}, {3, 48}, {1, 34}, {0, 60}, {2, 14}};
		int[] limits = {p.armorStandDistance, p.entityDistance, p.nameTagDistance, p.blockEntityDistance};
		int[] colors = {0xFFE0C080, 0xFFFF6A6A, 0xFF80C8FF, 0xFFC890FF};
		for (int i = 0; i < things.length; i++) {
			int kind = things[i][0];
			float dist = things[i][1];
			double ang = i * 2.1 + 0.4;
			float d = dist / maxBlocks * r;
			boolean drawn = limits[kind] <= 0 || dist <= limits[kind];
			Draw.circle(g, cx + (float) Math.cos(ang) * d, cy + (float) Math.sin(ang) * d, 2.5F, drawn ? colors[kind] : 0x33FFFFFF);
		}
		Draw.circle(g, cx, cy, 3.5F, 0xFFFFFFFF);
		facts.add(new Fact("Armor stands", dist(p.armorStandDistance), colors[0]));
		facts.add(new Fact("Entities", dist(p.entityDistance), colors[1]));
		facts.add(new Fact("Name tags", p.nameTagDistance > 0 ? p.nameTagDistance + " blocks" : "64 blocks", colors[2]));
		facts.add(new Fact("Heads / signs", dist(p.blockEntityDistance), colors[3]));
	}

	private static void about(GuiGraphicsExtractor g, Font font, Stage st, float time, List<Fact> facts) {
		g.fill(st.x, st.y, st.x + st.w, st.bottom(), 0xFFFFF6FA);
		for (int row = 0; row * 18 < st.h + 18; row++) {
			for (int col = 0; col * 18 < st.w + 18; col++) Draw.circle(g, st.x + col * 18 + (row % 2) * 9, st.y + row * 18, 4.5F, 0xFFFBD3E6);
		}
		String word = "Sky Visuals";
		float scale = Math.min(2.2F, (st.w - 16) / (float) font.width(word));
		float x = st.cx() - font.width(word) * scale / 2;
		for (int i = 0; i < word.length(); i++) {
			String ch = String.valueOf(word.charAt(i));
			float bob = (float) Math.sin(time * 3 + i * 0.7) * 1.5F;
			g.pose().pushMatrix();
			g.pose().translate(x, st.cy() - 6 + bob);
			g.pose().scale(scale, scale);
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) if (dx != 0 || dy != 0) g.text(font, ch, dx, dy, 0xFF5A2A4A, false);
			g.text(font, ch, 0, 0, LOGO_COLORS[i % LOGO_COLORS.length], false);
			g.pose().popMatrix();
			x += font.width(ch) * scale;
		}
		facts.add(new Fact("Version", dev.skyvisuals.SkyVisualsClient.version()));
		facts.add(new Fact("Minecraft", SharedConstants.getCurrentVersion().name()));
		facts.add(new Fact("Loader", "Fabric"));
	}

	/** The Wither King room: the job application over the altar, dragon outlines counting down, a terracotta timer. */
	private static void dungeons(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.SkyBlock sb, Stage st, float time, List<Fact> facts) {
		scenery(g, st, time, 0.55F);
		var d = dev.skyvisuals.SkyVisualsClient.cfg().dungeons;
		if (d.partyDashboard) {
			PartyDashboard party = SkySession.PARTY;
			if (party.members().isEmpty()) {
				party = new PartyDashboard();
				party.update(List.of(new DungeonParty.Member("You", "Mage", 32), new DungeonParty.Member("Alex", "Tank", 28),
					new DungeonParty.Member("Sam", "Archer", 35)));
				party.onLine("You are ready!", "You");
				party.onLine("Alex is not ready!", "You");
				g.text(font, "Example", st.x + 5, st.y + 4, Draw.TEXT_DIM, false);
			}
			float scale = Math.min(d.hudScale, (st.w - 6f) / DungeonHud.PARTY_W);
			g.pose().pushMatrix();
			g.pose().translate(st.cx() - DungeonHud.PARTY_W * scale / 2, st.cy() - 27 * scale);
			g.pose().scale(scale, scale);
			DungeonHud.drawParty(g, font, 0, 0, party);
			g.pose().popMatrix();
			facts.add(new Fact("HUD scale", Math.round(d.hudScale * 100) + "%"));
			facts.add(new Fact("Score", onOff(d.scoreTracker)));
			facts.add(new Fact("Terminals", onOff(d.terminalTracker)));
			facts.add(new Fact("Dragons", onOff(d.dragonHud)));
			return;
		}
		if (sb.relicJobSign) {
			int h = (int) (st.h * 0.62F);
			int w = h * 512 / 704;
			g.blit(RenderPipelines.GUI_TEXTURED, JOB_APPLICATION, st.cx() - w / 2, st.y + 6, 0, 0, w, h, w, h);
		}
		if (sb.dragonTimers) {
			int[] colors = {0xFFFF5555, 0xFFFFAA00, 0xFF55FF55, 0xFF55FFFF, 0xFFAA00AA};
			int spawning = (int) (time / 2.5F) % colors.length;
			float bw = (st.w - 16) / 5F;
			for (int i = 0; i < colors.length; i++) {
				float bx = st.x + 8 + i * bw;
				float by = st.bottom() - 26;
				if (i == spawning) Draw.roundedRect(g, bx + 1, by, bw - 2, 18, 3, (colors[i] & 0xFFFFFF) | 0x40000000);
				Draw.roundedOutline(g, bx + 1, by, bw - 2, 18, 3, colors[i]);
				if (i == spawning) {
					String t = String.format(Locale.ROOT, "%.1f", 5 - (time % 2.5F) * 2);
					g.text(font, t, Math.round(bx + (bw - font.width(t)) / 2), Math.round(by + 5), colors[i], true);
				}
			}
		}
		if (sb.terracottaTimers) {
			String t = String.format(Locale.ROOT, "%.1fs", 15 - (time * 2) % 15);
			g.text(font, t, st.x + 6, st.y + 6, 0xFF7CFC40, true);
		}
		facts.add(new Fact("Job application", onOff(sb.relicJobSign)));
		facts.add(new Fact("Necron's notice", onOff(sb.necronNotice)));
		facts.add(new Fact("Dragon timers", onOff(sb.dragonTimers)));
		facts.add(new Fact("Terracotta timers", onOff(sb.terracottaTimers)));
	}

	/** Your Discord profile card as others see it. */
	private static void discord(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.Discord d, Stage st, float time, List<Fact> facts) {
		scenery(g, st, time, 0.6F);
		int cw = st.w - 16;
		int cx = st.x + 8;
		int cy = st.y + (st.h - 74) / 2;
		Draw.panel(g, cx, cy, cw, 74, 8, 0xF2232428, 0x33FFFFFF);
		Draw.roundedRect(g, cx, cy, cw, 18, 8, 0xFF5865F2);
		g.fill(cx, cy + 10, cx + cw, cy + 18, 0xFF5865F2);
		g.text(font, "PLAYING A GAME", cx + 6, cy + 5, 0xFFFFFFFF, false);
		int icon = 30;
		int ix = cx + 6;
		int iy = cy + 26;
		Draw.roundedRect(g, ix, iy, icon, icon, 6, 0xFF2B2D31);
		Draw.circle(g, ix + icon / 2F, iy + icon / 2F, 8, Draw.lerpColor(Draw.ACCENT_BRIGHT, 0xFFFFFFFF, 0.35F));
		Draw.roundedRect(g, ix + 4, iy + icon / 2F - 1, icon - 8, 2.5F, 1.25F, 0xDDFFFFFF);
		int tx = ix + icon + 6;
		int room = cx + cw - 6 - tx;
		boolean on = d.enabled;
		String[] lines = on
			? new String[] {"Sky Visuals", d.showLocation ? "Dungeons: Master Mode 7" : "Hypixel", "Hypixel SkyBlock",
				String.format(Locale.ROOT, "%02d:%02d elapsed", (int) (time / 60) % 60, (int) time % 60)}
			: new String[] {"Presence off", "", "", ""};
		int[] colors = {0xFFFFFFFF, 0xFFDBDEE1, 0xFFB5BAC1, 0xFFB5BAC1};
		for (int i = 0; i < lines.length; i++) g.text(font, font.plainSubstrByWidth(lines[i], room), tx, iy - 2 + i * 9, colors[i], false);
		facts.add(new Fact("Rich Presence", onOff(d.enabled)));
		facts.add(new Fact("Location", onOff(d.showLocation)));
		facts.add(new Fact("Application", d.applicationId.isBlank() ? "Not set" : "Set"));
	}

	/** A small inventory: two locked slots (one in the hotbar) and a bound pair whose line pulses. */
	private static void slotLocking(GuiGraphicsExtractor g, SkyVisualsConfig.SlotLocks s, Stage st, float time, List<Fact> facts) {
		scenery(g, st, time, 0.6F);
		float k = Math.min(1.4F, (st.w - 16) / 166F);
		int pw = Math.round(166 * k);
		int ph = Math.round(84 * k);
		g.pose().pushMatrix();
		g.pose().translate(st.cx() - pw / 2F, st.cy() - ph / 2F);
		g.pose().scale(k, k);
		Draw.panel(g, 0, 0, 166, 84, 4, 0xF0C6C6C6, 0xFF555555);
		int[] items = {0xFF7ED957, 0, 0xFFFF6FA5, 0, 0, 0xFF6EC6FF, 0, 0, 0xFFFFC94D};
		for (int i = 0; i < 36; i++) {
			int x = 4 + (i % 9) * 18;
			int y = i < 9 ? 64 : 4 + (i / 9 - 1) * 18;
			g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
			int item = items[(i * 7) % 9];
			if (item != 0 && i % 4 != 1) Draw.roundedRect(g, x + 3, y + 3, 10, 10, 3, item);
			boolean locked = s.enabled && (i == 2 || i == 22);
			if (locked) {
				g.fill(x, y, x + 16, y + 16, 0x55000000);
				g.fill(x + 10, y + 8, x + 15, y + 9, 0xFFFFD24A);
				g.fill(x + 10, y + 8, x + 11, y + 12, 0xFFFFD24A);
				g.fill(x + 14, y + 8, x + 15, y + 12, 0xFFFFD24A);
				g.fill(x + 9, y + 11, x + 16, y + 16, 0xFFFFD24A);
			}
			if (s.enabled && (i == 7 || i == 34)) Draw.roundedOutline(g, x - 1, y - 1, 18, 18, 3, 0xFFFFFFFF);
		}
		if (s.enabled) {
			float a = 0.55F + 0.45F * (float) Math.sin(time * 3);
			float x0 = 4 + 7 * 18 + 8;
			float y0 = 4 + 2 * 18 + 8;
			float y1 = 64 + 8;
			Draw.roundedRect(g, x0 - 1, y0, 2, y1 - y0, 1, Draw.withOpacity(0xFFFFFFFF, a));
		}
		g.pose().popMatrix();
		facts.add(new Fact("Slot locking", onOff(s.enabled)));
		facts.add(new Fact("Locked slots", String.valueOf(s.locked.size())));
		facts.add(new Fact("Bound pairs", String.valueOf(s.binds.size())));
		facts.add(new Fact("Key", dev.skyvisuals.inventory.SlotLocks.key == null ? "-" : dev.skyvisuals.inventory.SlotLocks.key.getTranslatedKeyMessage().getString()));
	}

	/** The now-playing card over the scenery: the real song when Spotify is open, else a demo song. */
	private static void nowPlaying(GuiGraphicsExtractor g, Font font, SkyVisualsConfig.NowPlaying n, Stage st, float time, List<Fact> facts) {
		scenery(g, st, time, 0.6F);
		var live = dev.skyvisuals.music.SpotifyWatcher.current();
		long now = net.minecraft.util.Util.getMillis();
		boolean real = live.track() != null;
		var track = real ? live.track() : new dev.skyvisuals.music.NowPlaying.Track("Midnight Drive", "Sky Visuals", 0, 214_000);
		var state = real ? live.state() : dev.skyvisuals.music.NowPlaying.State.PLAYING;
		long pos = real ? live.positionMs(now) : (long) (time * 1000) % 214_000;
		long since = real ? now - live.changedAt() : (long) (time * 1000) % 8_000;
		int w = dev.skyvisuals.hud.NowPlayingWidget.WIDTH;
		int h = dev.skyvisuals.hud.NowPlayingWidget.HEIGHT;
		float s = Math.min(n.scale, (st.w - 12) / (float) w);
		g.pose().pushMatrix();
		g.pose().translate(st.cx() - w * s / 2, st.cy() - h * s / 2);
		g.pose().scale(s, s);
		dev.skyvisuals.hud.NowPlayingWidget.draw(g, font, state, track, pos, since, now, n.enabled ? 1 : 0.45F);
		g.pose().popMatrix();
		facts.add(new Fact("Card", onOff(n.enabled)));
		facts.add(new Fact("Spotify", switch (live.state()) {
			case PLAYING -> "Playing";
			case PAUSED -> "Paused";
			case NOT_RUNNING -> n.enabled ? "Not open" : "Not watched";
		}));
		facts.add(new Fact("Shown", n.popupOnly ? "On song change" : "Always"));
	}

	private static String dist(int blocks) {
		return blocks > 0 ? blocks + " blocks" : "No limit";
	}
}
