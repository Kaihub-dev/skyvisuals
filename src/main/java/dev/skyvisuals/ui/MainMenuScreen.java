package dev.skyvisuals.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.render.GpuImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The Sky Visuals title screen, a pastel visual-novel style: big pink polka dots, a pale side panel with a round logo
 * badge and the menu, and four characters (you, second from the left, and three default skins). They start as
 * solid-colour silhouettes and pop into their skins one after another, while a line of words appears word by word in
 * a wavy arc above their heads and a second line below. Then they idle; you look at the mouse, and clicking a
 * character makes it hop; clicking your name tag opens the account switcher ({@link AccountSwitcher}). It opens the same screens as the vanilla menu; "Vanilla menu" shows the original until
 * restart.
 */
public final class MainMenuScreen extends Screen {
	/** Set by the "Vanilla menu" button: the original title screen is shown until the game restarts. */
	public static boolean showVanilla;

	/** Two-line captions shown in turn over the characters. */
	static final List<String[]> CAPTIONS = List.of(
		new String[] {"Who is carrying", "this dungeon?"},
		new String[] {"One more run", "just one more!"},
		new String[] {"RNG please", "be nice today"},
		new String[] {"Grinding is", "self care"},
		new String[] {"Pet your pets", "they earned it"});
	/** Seconds each caption stays, from the first word to the end of its fade. */
	static final float CAPTION_SECONDS = 9F;
	/** When the first silhouette turns into its skin, and the gap between characters. */
	static final float REVEAL_START = 2.4F;
	static final float REVEAL_GAP = 1.5F;
	/** After its reveal, when each armor piece pops on (helmet, chestplate, leggings, boots) and how long the pop takes. */
	static final float ARMOR_START = 0.35F;
	static final float ARMOR_GAP = 0.28F;
	static final float ARMOR_POP = 0.22F;
	/** Index of your character in the row. */
	static final int YOU = 1;

	private static final int[] SILHOUETTES = {0xFF1EDC22, 0xFFF2EA12, 0xFF1F33EA, 0xFFE81C1C};
	private static final String[] OTHER_SKINS = {"wide/kai", "slim/zuri", "wide/noor"};
	/**
	 * The SkyBlock Wither armor sets, in the row's order (you wear Maxor): helmet head texture (textures.minecraft.net
	 * hash) and the chestplate, leggings and boots leather colors, as listed in the NotEnoughUpdates item repository:
	 * Goldor, Maxor, Necron, Storm.
	 */
	private static final String[] HEADS = {
		"d4923e28a187fe6af2278b7394ef253a96331fa2dc0731879c780bfee244228a",
		"dbfb0ed5959190d415e726a15f2984007a67a5fd4ea5671d0d676f9f641b5bac",
		"2bbb2fa7a6ca087280ea0cb564b41ef1ae404a19f7a8128d3d28c519a85e063f",
		"f83159c5bb7d80454d2d646b15774b7116aabcb3af5b6777a27573fc45f7854f"};
	private static final int[][] LEATHER = {
		{0xFF45413C, 0xFF65605A, 0xFF88837E},
		{0xFF4A14B7, 0xFF5D2FB9, 0xFF8969C8},
		{0xFFE7413C, 0xFFE75C3C, 0xFFE76E3C},
		{0xFF1793C4, 0xFF17A8C4, 0xFF1CD4E4}};
	private static final int[] LOGO_COLORS = {0xFFFF6FA5, 0xFF6EC6FF, 0xFFFFC94D, 0xFF7ED957, 0xFFB388FF};
	private static final int PINK = 0xFFFF6FA5;
	private static final int PINK_DARK = 0xFFC2457E;
	private static final int PINK_LINE = 0xFFF3AFCD;
	private static final int WORDS = 0xFFB236D9;
	private static Identifier[] silhouetteTextures;

	private record Button(String label, Runnable action) {}

	private final List<Button> buttons = new ArrayList<>();
	private final long openedAt = Util.getMillis();
	private final int firstCaption = (int) (Util.getMillis() / 1000 % CAPTIONS.size());
	private final Figure[] figures = new Figure[4];
	/** When each character was last clicked, in seconds since the screen opened. */
	private final float[] pokedAt = {-10, -10, -10, -10};
	/** Characters whose pop sound has played, and armor pieces whose equip sound has played per character. */
	private int revealedSounds;
	private final int[] armorSounds = new int[4];
	private int focused = -1;
	private final AccountSwitcher accounts = new AccountSwitcher();
	/** Your name tag {x, y, w, h} as last drawn (w 0: not shown), which opens the account switcher. */
	private final int[] nameTag = new int[4];

	public MainMenuScreen() {
		super(Component.translatable("narrator.screen.title"));
	}

	@Override
	protected void init() {
		buttons.clear();
		SkyVisualsConfig.MainMenu m = SkyVisualsClient.cfg().mainMenu;
		buttons.add(new Button("Singleplayer", () -> minecraft.gui.setScreen(new SelectWorldScreen(this))));
		buttons.add(new Button("Multiplayer", () -> minecraft.gui.setScreen(minecraft.options.skipMultiplayerWarning
			? new JoinMultiplayerScreen(this) : new SafetyScreen(this))));
		if (!m.quickJoinAddress.isBlank()) {
			String name = m.quickJoinName.isBlank() ? m.quickJoinAddress : m.quickJoinName;
			buttons.add(new Button("Join " + name, () -> {
				ServerData data = new ServerData(name, m.quickJoinAddress.strip(), ServerData.Type.OTHER);
				ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(data.ip), data, false, null);
			}));
		}
		if (FabricLoader.getInstance().isModLoaded("modmenu")) buttons.add(new Button("Mods", this::openModMenu));
		buttons.add(new Button("Sky Visuals", () -> minecraft.gui.setScreen(new SettingsScreen(this))));
		buttons.add(new Button("Options", () -> minecraft.gui.setScreen(new OptionsScreen(this, minecraft.options, false))));
		if (m.showVanillaButton) buttons.add(new Button("Vanilla menu", () -> {
			showVanilla = true;
			minecraft.gui.setScreen(new TitleScreen());
		}));
		buttons.add(new Button("Quit", () -> minecraft.stop()));
		for (int i = 0; i < figures.length; i++) if (figures[i] == null) figures[i] = new Figure();
		for (String hash : HEADS) Figure.headTexture(hash); // start downloading the helmet heads now
	}

	private void openModMenu() {
		try {
			Screen s = (Screen) Class.forName("com.terraformersmc.modmenu.gui.ModsScreen").getConstructor(Screen.class).newInstance(this);
			minecraft.gui.setScreen(s);
		} catch (ReflectiveOperationException | RuntimeException e) {
			SkyVisualsClient.LOGGER.warn("Could not open Mod Menu", e);
		}
	}

	@Override
	public void removed() {
		accounts.close();
		super.removed();
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	private float time() {
		return (Util.getMillis() - openedAt) / 1000f;
	}

	static float easeOut(float x) {
		x = Math.clamp(x, 0, 1);
		return 1 - (1 - x) * (1 - x) * (1 - x);
	}

	/** Overshooting ease (pops slightly past 1, then settles). */
	static float easeBack(float x) {
		x = Math.clamp(x, 0, 1);
		float c = 1.9F;
		return 1 + (c + 1) * (float) Math.pow(x - 1, 3) + c * (float) Math.pow(x - 1, 2);
	}

	/** Seconds since character i turned from silhouette into its skin (negative before). */
	static float revealAge(int i, float t) {
		return t - (REVEAL_START + i * REVEAL_GAP);
	}

	/** When armor piece j pops on, in seconds after its character's reveal. */
	static float armorStart(int j) {
		return ARMOR_START + j * ARMOR_GAP;
	}

	/** Character i's armor {age} seconds after its reveal: each piece pops from nothing past full size, then settles. */
	static Figure.Armor armor(int i, float age) {
		float[] size = new float[Figure.SLOTS.length];
		for (int j = 0; j < size.length; j++) size[j] = easeBack((age - armorStart(j)) / ARMOR_POP);
		return new Figure.Armor(HEADS[i], LEATHER[i][0], LEATHER[i][1], LEATHER[i][2], size);
	}

	/** One solid-colour 64x64 texture per silhouette (the whole model, hat layer included, draws in that colour). */
	private static Identifier silhouette(int i) {
		if (silhouetteTextures == null) {
			silhouetteTextures = new Identifier[SILHOUETTES.length];
			for (int k = 0; k < SILHOUETTES.length; k++) {
				NativeImage img = new NativeImage(64, 64, false);
				img.fillRect(0, 0, 64, 64, SILHOUETTES[k]);
				silhouetteTextures[k] = SkyVisualsClient.id("dynamic/menu_silhouette_" + k);
				Minecraft.getInstance().getTextureManager().register(silhouetteTextures[k], new GpuImage("Sky Visuals silhouette", img));
			}
		}
		return silhouetteTextures[i];
	}

	// ---- layout ----

	/** Width of the side panel at its widest (the middle of its curved edge). */
	private int sideWidth() {
		return Math.clamp((int) (width * 0.27F), 130, 200);
	}

	private int itemY(int i) {
		int top = Math.max(sideWidth() + 4, (int) (height * 0.46F));
		int room = height - 20 - top;
		int step = Math.clamp(room / Math.max(1, buttons.size()), 12, 18);
		return top + i * step;
	}

	/** Clickable area of button i: {x, y, w, h}. */
	private int[] buttonRect(int i) {
		return new int[] {8, itemY(i) - 3, (int) (sideWidth() * 0.78F), 15};
	}

	private int buttonAt(double mx, double my) {
		for (int i = 0; i < buttons.size(); i++) {
			int[] r = buttonRect(i);
			if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) return i;
		}
		return -1;
	}

	private int boxHeight() {
		// four characters with a gap between each: a character is half as wide as tall, spaced 1.3 widths apart
		return (int) Math.min(height * 0.42F, (width - sideWidth() - 20) / (4 * 1.3F) * 2);
	}

	/** Character i's box {x0, y0, x1, y1} at rest. */
	private int[] characterBox(int i) {
		int boxH = boxHeight();
		int boxW = boxH / 2;
		int side = sideWidth();
		float centre = side + (width - side) / 2F;
		float step = boxW * 1.3F;
		int cx = Math.round(centre + (i - 1.5F) * step);
		int bottom = (int) (height * 0.83F);
		return new int[] {cx - boxW / 2, bottom - boxH, cx + boxW / 2, bottom};
	}

	private int characterAt(double mx, double my) {
		for (int i = figures.length - 1; i >= 0; i--) {
			int[] b = characterBox(i);
			int inset = (b[2] - b[0]) / 5;
			if (mx >= b[0] + inset && mx < b[2] - inset && my >= b[1] && my < b[3]) return i;
		}
		return -1;
	}

	// ---- drawing ----

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		g.fill(0, 0, width, height, 0xFFFFFFFF);
		float t = time();
		float gap = height * 0.17F;
		float r = height * 0.058F;
		float shift = (t * 4) % (gap * 2);
		for (int row = -1; row * gap < height + gap; row++) {
			for (int col = -1; col * gap < width + gap; col++) {
				float x = col * gap + (row % 2 == 0 ? 0 : gap / 2) + shift;
				float y = row * gap + shift / 2;
				Draw.circle(g, x, y, r, 0xFFF6CFE1);
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractRenderState(g, mouseX, mouseY, a);
		float t = time();
		for (int i = 0; i < figures.length; i++) character(g, i, mouseX, mouseY, t);
		playRevealSounds(t);
		caption(g, t);
		sidePanel(g, mouseX, mouseY, t);
		if (nameTag[2] > 0) accounts.render(g, font, nameTag[0] + nameTag[2] / 2, nameTag[1], nameTag[1] + nameTag[3], width, height, mouseX, mouseY);
		String footer = "Copyright Mojang AB. Do not distribute!";
		g.text(font, footer, width - font.width(footer) - 4, height - 11, 0xAAC2457E, false);
	}

	private void sidePanel(GuiGraphicsExtractor g, int mouseX, int mouseY, float t) {
		int side = sideWidth();
		// a big circle whose right edge is the panel's curved border
		float radius = height * 0.75F;
		float cx = side - radius;
		Draw.circle(g, cx, height / 2F, radius + 3, PINK_LINE);
		Draw.circle(g, cx, height / 2F, radius, 0xFFFDEAF3);
		logo(g, side, t);
		int hovered = buttonAt(mouseX, mouseY);
		for (int i = 0; i < buttons.size(); i++) {
			float pop = easeOut((t - 0.2F - 0.05F * i) / 0.3F);
			if (pop <= 0) continue;
			boolean sel = i == hovered || i == focused;
			int y = itemY(i);
			int x = 16 + (sel ? 5 : 0) - (int) ((1 - pop) * 16);
			if (sel) {
				float beat = 1 + 0.25F * (float) Math.abs(Math.sin(t * 6));
				g.pose().pushMatrix();
				g.pose().translate(x - 8, y + 4);
				g.pose().scale(beat, beat);
				g.text(font, "♥", -3, -4, PINK, false);
				g.pose().popMatrix();
			}
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			if (sel) g.pose().rotate((float) Math.sin(t * 9) * 0.035F);
			g.pose().scale(1.2F, 1.2F);
			outlined(g, buttons.get(i).label(), 0, 0, 0xFFFFFFFF, sel ? 0xFF9C2A62 : 0xFFE0609F);
			g.pose().popMatrix();
		}
		g.text(font, "Sky Visuals " + SkyVisualsClient.version(), 6, height - 11, PINK_DARK, false);
	}

	/** Round badge with "Sky Visuals" in bouncing, multicoloured letters. */
	private void logo(GuiGraphicsExtractor g, int side, float t) {
		float r = side * 0.36F;
		float cx = r + 10;
		float cy = r + 8;
		Draw.circle(g, cx, cy, r + 2.5F, PINK_LINE);
		Draw.circle(g, cx, cy, r, 0xFFFFFFFF);
		Draw.circle(g, cx, cy, r - 4, 0xFFFFEAF3);
		float s1 = Math.min(2.6F, r * 1.4F / font.width("Sky"));
		float s2 = Math.min(1.9F, r * 1.6F / font.width("Visuals"));
		bouncyWord(g, "Sky", cx, cy - r * 0.42F, s1, t, 0);
		bouncyWord(g, "Visuals", cx, cy + r * 0.02F, s2, t, 3);
		String sub = "SkyBlock edition";
		float ss = Math.min(1, r * 1.5F / font.width(sub));
		g.pose().pushMatrix();
		g.pose().translate(cx, cy + r * 0.5F);
		g.pose().rotate(-0.06F);
		g.pose().scale(ss, ss);
		g.text(font, sub, -font.width(sub) / 2, 0, PINK_DARK, false);
		g.pose().popMatrix();
		// heart sticker on the badge's rim
		float beat = 1 + 0.18F * (float) Math.max(0, Math.sin(t * 5));
		g.pose().pushMatrix();
		g.pose().translate(cx + r * 0.78F, cy - r * 0.62F);
		g.pose().scale(beat * 1.6F, beat * 1.6F);
		g.text(font, "♥", -3, -4, PINK, false);
		g.pose().popMatrix();
	}

	private PlayerSkin skinOf(int i) {
		if (i == YOU) return Figure.yourSkin();
		String s = OTHER_SKINS[i < YOU ? i : i - 1];
		Identifier tex = Identifier.withDefaultNamespace("textures/entity/player/" + s + ".png");
		return new PlayerSkin(new net.minecraft.core.ClientAsset.ResourceTexture(tex, tex), null, null,
			s.startsWith("slim") ? PlayerModelType.SLIM : PlayerModelType.WIDE, true);
	}

	/**
	 * Character i: a silhouette until its reveal, then its skin with a pop and a white flash. Each has its own idle
	 * pose; you look at the mouse.
	 */
	private void character(GuiGraphicsExtractor g, int i, int mouseX, int mouseY, float t) {
		int[] b = characterBox(i);
		int boxW = b[2] - b[0];
		int boxH = b[3] - b[1];
		int cx = (b[0] + b[2]) / 2;
		float age = revealAge(i, t);
		float sincePoke = t - pokedAt[i];
		float hop = sincePoke < 0.5F ? (float) Math.sin(sincePoke / 0.5F * Math.PI) * boxH * 0.12F : 0;
		float pop = age >= 0 && age < 0.35F ? 1 + 0.14F * (1 - easeOut(age / 0.35F)) : 1;
		float intro = easeBack(t / 0.45F + i * -0.08F);
		int h = Math.round(boxH * pop * intro);
		int w = Math.round(boxW * pop * intro);
		int bottom = Math.round(b[3] - hop + (float) Math.sin(t * 2 + i * 1.7) * 1.2F);
		Draw.roundedRect(g, cx - boxW * 0.32F, b[3] - 3, boxW * 0.64F, 6, 3, 0x30C2457E);
		if (h < 4) return;
		if (age >= 0 && age < 0.4F) Draw.circle(g, cx, b[3] - boxH * 0.5F, boxH * (0.3F + age), Draw.withOpacity(0xFFFFFFFF, 0.85F * (1 - age / 0.4F)));

		float[] yaw = {24, 8, -8, -24};
		float lookX = Math.clamp((mouseX - cx) / (float) (width / 2), -1, 1);
		float lookY = Math.clamp((mouseY - (b[1] + boxH * 0.12F)) / (float) height, -1, 1);
		boolean revealed = age >= 0;
		PlayerSkin skin = revealed ? skinOf(i) : null;
		boolean slim = skin != null && skin.model() == PlayerModelType.SLIM;
		Identifier texture = revealed ? skin.body().texturePath() : silhouette(i);
		figures[i].draw(g, texture, slim, m -> {
			Figure.idle(m, t + i);
			float tilt = (float) Math.sin(t * 0.9 + i * 2.1) * 0.12F;
			switch (i) {
				case 0 -> {
					m.head.zRot = 0.18F + tilt;
					m.rightArm.xRot = -0.5F;
					m.rightArm.zRot = 0.1F;
				}
				case YOU -> {
					m.head.yRot = lookX * 0.8F - 0.15F;
					m.head.xRot = lookY * 0.7F;
					boolean wave = revealed && (age < 2.2F || sincePoke < 2F);
					if (wave) {
						m.leftArm.zRot = -2.55F - (float) Math.sin(t * 9) * 0.35F;
						m.leftArm.xRot = 0;
					}
				}
				case 2 -> {
					m.head.zRot = -0.2F + tilt;
					m.leftArm.zRot = -0.22F;
					m.leftArm.xRot = -0.1F;
				}
				default -> {
					m.head.zRot = tilt;
					m.head.xRot = 0.15F;
					m.rightArm.zRot = 0.2F;
				}
			}
			m.hat.xRot = m.head.xRot;
			m.hat.yRot = m.head.yRot;
			m.hat.zRot = m.head.zRot;
		}, revealed ? armor(i, age) : null, -4, yaw[i], cx - w / 2, bottom - h, cx + w / 2, bottom);

		if (i == YOU) nameTag[2] = 0;
		if (i == YOU && revealed) {
			String name = "♥ " + minecraft.getUser().getName() + " ♥";
			int nw = font.width(name) + 10;
			int ny = b[3] + 4;
			if (ny + 12 < height - 12) {
				float alpha = easeOut(age / 0.4F);
				boolean over = accounts.open || (mouseX >= cx - nw / 2 && mouseX < cx + nw / 2 && mouseY >= ny && mouseY < ny + 12);
				Draw.panel(g, cx - nw / 2F, ny, nw, 12, 6, Draw.withOpacity(over ? 0xFFFDEAF3 : 0xF8FFFFFF, alpha),
					Draw.withOpacity(over ? PINK : PINK_LINE, alpha));
				g.text(font, name, cx - font.width(name) / 2, ny + 2, Draw.withOpacity(PINK_DARK, alpha), false);
				if (over && !accounts.open) {
					String hint = "Switch account";
					g.text(font, hint, cx - font.width(hint) / 2, ny + 15, Draw.withOpacity(0xFFD58AB0, alpha), false);
				}
				nameTag[0] = cx - nw / 2;
				nameTag[1] = ny;
				nameTag[2] = nw;
				nameTag[3] = 12;
			}
		}
	}

	private void playRevealSounds(float t) {
		while (revealedSounds < figures.length && revealAge(revealedSounds, t) >= 0) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHICKEN_EGG, 1.2F + revealedSounds * 0.15F, 0.5F));
			revealedSounds++;
		}
		for (int i = 0; i < figures.length; i++) {
			while (armorSounds[i] < Figure.SLOTS.length && revealAge(i, t) >= armorStart(armorSounds[i])) {
				var sound = SoundEvents.ARMOR_EQUIP_LEATHER;
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 0.9F + armorSounds[i] * 0.1F));
				armorSounds[i]++;
			}
		}
	}

	/**
	 * The caption: the first line word by word in a rising, wavy arc over the heads, then the second line under the
	 * row, then both fade before the next caption.
	 */
	private void caption(GuiGraphicsExtractor g, float t) {
		float start = 0.3F;
		if (t < start) return;
		float local = (t - start) % CAPTION_SECONDS;
		String[] lines = CAPTIONS.get((firstCaption + (int) ((t - start) / CAPTION_SECONDS)) % CAPTIONS.size());
		float fade = local > CAPTION_SECONDS - 0.6F ? (CAPTION_SECONDS - local) / 0.6F : 1;
		float perWord = 0.42F;
		int[] first = characterBox(0);
		int[] last = characterBox(figures.length - 1);
		float left = first[0] + (first[2] - first[0]) * 0.15F;
		float right = last[2] - (last[2] - last[0]) * 0.1F;
		float topY = first[1] - height * 0.02F;

		String[] w1 = lines[0].split(" ");
		float scale = Math.min(2.2F, height / 150F);
		float x = left;
		float span = right - left;
		float step = span / Math.max(1, w1.length);
		for (int i = 0; i < w1.length; i++) {
			float age = local - i * perWord;
			if (age < 0) break;
			float y = topY - i * height * 0.025F + (float) Math.sin(i * 1.9) * height * 0.012F + (float) Math.sin(t * 2.5 + i) * 1.2F;
			word(g, w1[i], x + step * i + step * 0.35F, y, scale, age, fade);
		}
		float second = w1.length * perWord + 0.5F;
		if (local > second) {
			String[] w2 = lines[1].split(" ");
			float lineW = 0;
			for (String w : w2) lineW += (font.width(w) + 6) * scale * 0.85F;
			float x2 = (left + right) / 2 - lineW / 2;
			float y2 = first[3] - (first[3] - first[1]) * 0.3F;
			for (int i = 0; i < w2.length; i++) {
				float age = local - second - i * perWord;
				if (age < 0) break;
				float ww = font.width(w2[i]) * scale * 0.85F;
				word(g, w2[i], x2 + ww / 2, y2, scale * 0.85F, age, fade);
				x2 += ww + 6 * scale * 0.85F;
			}
		}
	}

	private void word(GuiGraphicsExtractor g, String w, float cx, float cy, float scale, float age, float fade) {
		float pop = easeBack(age / 0.3F);
		if (pop <= 0.01F) return;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().rotate(-0.08F);
		g.pose().scale(scale * pop, scale * pop);
		int wd = font.width(w);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				if (dx != 0 || dy != 0) g.text(font, w, -wd / 2 + dx, -4 + dy, Draw.withOpacity(0xFFFFFFFF, fade), false);
			}
		}
		g.text(font, w, -wd / 2, -4, Draw.withOpacity(WORDS, fade), false);
		g.pose().popMatrix();
	}

	private void bouncyWord(GuiGraphicsExtractor g, String word, float centerX, float y, float scale, float t, int colorOffset) {
		float x = centerX - font.width(word) * scale / 2;
		for (int i = 0; i < word.length(); i++) {
			String ch = String.valueOf(word.charAt(i));
			float bob = (float) Math.sin(t * 3 + i * 0.7) * 1.2F;
			float tilt = (float) Math.sin(t * 2.3 + i * 1.3) * 0.08F;
			g.pose().pushMatrix();
			g.pose().translate(x + font.width(ch) * scale / 2, y + bob + 4 * scale);
			g.pose().rotate(tilt);
			g.pose().scale(scale, scale);
			outlined(g, ch, -font.width(ch) / 2, -4, LOGO_COLORS[(i + colorOffset) % LOGO_COLORS.length], 0xFF5A2A4A);
			g.pose().popMatrix();
			x += font.width(ch) * scale;
		}
	}

	/** Text with a one-pixel outline in every direction. */
	private void outlined(GuiGraphicsExtractor g, String text, int x, int y, int color, int outline) {
		g.text(font, text, x - 1, y, outline, false);
		g.text(font, text, x + 1, y, outline, false);
		g.text(font, text, x, y - 1, outline, false);
		g.text(font, text, x, y + 1, outline, false);
		g.text(font, text, x, y, color, false);
	}

	// ---- input ----

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			double mx = event.x();
			double my = event.y();
			if (nameTag[2] > 0 && mx >= nameTag[0] && mx < nameTag[0] + nameTag[2] && my >= nameTag[1] && my < nameTag[1] + nameTag[3]) {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
				accounts.toggle();
				return true;
			}
			if (accounts.click(mx, my)) return true;
			int i = buttonAt(event.x(), event.y());
			if (i >= 0) {
				press(i);
				return true;
			}
			int c = characterAt(event.x(), event.y());
			if (c >= 0) {
				poke(c);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	/** Your name tag {x, y, w, h} as last drawn; w is 0 while it is not shown. */
	public int[] nameTag() {
		return nameTag.clone();
	}

	/** Your character hops and waves. */
	public void poke() {
		poke(YOU);
	}

	private void poke(int i) {
		if (time() - pokedAt[i] < 0.5F) return;
		pokedAt[i] = time();
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHICKEN_EGG, 1.3F + i * 0.1F, 0.6F));
	}

	private void press(int i) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
		buttons.get(i).action().run();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == GLFW.GLFW_KEY_ESCAPE && accounts.open) {
			accounts.close();
			return true;
		}
		if (key == GLFW.GLFW_KEY_TAB || key == GLFW.GLFW_KEY_DOWN) {
			focused = Math.floorMod(focused + (event.hasShiftDown() ? -1 : 1), buttons.size());
			return true;
		}
		if (key == GLFW.GLFW_KEY_UP) {
			focused = Math.floorMod(focused - 1, buttons.size());
			return true;
		}
		if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_KP_ENTER) && focused >= 0) {
			press(focused);
			return true;
		}
		return super.keyPressed(event);
	}
}
