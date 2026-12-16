package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.settings.Category;
import dev.skyvisuals.settings.LiveEffect;
import dev.skyvisuals.settings.Setting;
import dev.skyvisuals.settings.SettingsRegistry;
import dev.skyvisuals.settings.StylePreset;
import dev.skyvisuals.settings.Tab;
import dev.skyvisuals.sky.SkyboxManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings screen: a header (logo, search, save, close), a row of tabs, and the tab's sections one under the
 * other on rounded cards, with a live preview of the section you are looking at on the right. Edits apply at once;
 * Escape or Save writes the file; closing with the X asks about unsaved changes. UI only: option definitions,
 * validation and resets live in {@link SettingsRegistry}.
 */
public class SettingsScreen extends Screen implements Ui {
	private static final int HEADER_H = 36;
	private static final int TABS_H = 22;
	private static final int FOOTER_H = 24;
	private static final int PREVIEW_W = 168;
	private static final int RADIUS = 10;

	private enum Fixed { SEARCH, RESET_TAB, RESET_ALL, SAVE, CLOSE }

	private final @Nullable Screen parent;
	private final SettingsRegistry registry = SkyVisualsClient.settings();
	private final Map<String, Controls.Control> controlCache = new HashMap<>();
	private SkyVisualsConfig snapshot;
	private boolean dirty;
	private Tab tab;
	/** Section to scroll to on the next layout (the one the screen was opened on). */
	private @Nullable Category pendingSection;
	/** The section the screen was opened on: keyboard focus starts at its first row until another tab is picked. */
	private @Nullable Category openedSection;
	private final TextInput search = new TextInput("", 40, c -> c >= 32 && c != 127);
	private double scroll;
	private int contentHeight;
	private Object focus;
	private @Nullable Popup popup;
	private final long openedAt = Util.getMillis();
	private long tabChangedAt = Util.getMillis();
	/** The accent line under the open tab, eased toward it every frame. */
	private float underlineX, underlineW = -1, underlineAlpha = 1;

	// layout, recomputed every frame
	private int px, py, pw, ph;
	private int contentX, contentY, contentW, contentH;
	private boolean showPreview;
	private final List<Controls.Control> visible = new ArrayList<>();
	private final Map<Controls.Control, Category> sectionOf = new IdentityHashMap<>();

	public SettingsScreen(@Nullable Screen parent) {
		this(parent, Category.THEME);
	}

	/** Opens on the tab holding {@code initial}, scrolled to that section. */
	public SettingsScreen(@Nullable Screen parent, Category initial) {
		super(Component.literal("Sky Visuals"));
		this.parent = parent;
		this.tab = initial.tab();
		this.pendingSection = initial == tab.sections.getFirst() ? null : initial;
		this.openedSection = initial;
		this.snapshot = ConfigManager.copy(SkyVisualsClient.cfg());
	}

	// ---- Ui -------------------------------------------------------------------------------------------------

	@Override
	public SkyVisualsConfig cfg() {
		return SkyVisualsClient.cfg();
	}

	@Override
	public Font font() {
		return this.font;
	}

	@Override
	public void changed(Setting<?> setting) {
		if (setting.effect != LiveEffect.FONT_RELOAD) LiveApply.apply(setting.effect);
		recomputeDirty();
	}

	@Override
	public void openPopup(Popup p) {
		closePopup();
		this.popup = p;
	}

	@Override
	public void closePopup() {
		if (popup != null) {
			Popup p = popup;
			popup = null;
			p.onClose();
		}
	}

	@Override
	public float time() {
		return (Util.getMillis() - openedAt) / 1000f;
	}

	private long shareCopiedAt;

	/** Reads a share code from the clipboard and, after asking, puts its settings in place (unsaved until Save). */
	private void importShareCode() {
		SkyVisualsConfig imported;
		try {
			imported = dev.skyvisuals.config.ShareCode.read(this.minecraft.keyboardHandler.getClipboard(), cfg());
		} catch (IllegalArgumentException e) {
			openPopup(new ConfirmDialog(this, "Can't import", e.getMessage() + ". Copy the whole code, then try again.",
				List.of(new ConfirmDialog.Choice("OK", true, () -> { })), null));
			return;
		}
		openPopup(new ConfirmDialog(this, "Import these settings?",
			"Your settings are replaced by the ones in the code. Your personal values stay. Press Save to keep them, or Discard to go back.",
			List.of(new ConfirmDialog.Choice("Import", true, () -> {
				SkyVisualsClient.configManager().set(imported);
				LiveApply.applyAll();
				recomputeDirty();
			}), new ConfirmDialog.Choice("Cancel", false, () -> { })), null));
	}

	private void recomputeDirty() {
		dirty = !ConfigManager.sameContent(snapshot, cfg());
	}

	// ---- lifecycle ------------------------------------------------------------------------------------------

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void save() {
		SkyVisualsClient.configManager().save();
		snapshot = ConfigManager.copy(cfg());
		dirty = false;
	}

	private void discard() {
		SkyVisualsClient.configManager().set(ConfigManager.copy(snapshot));
		registry.setSkyTarget(SettingsRegistry.GLOBAL_SKY);
		LiveApply.applyAll();
		dirty = false;
	}

	private void closeNow() {
		blurFocus();
		this.minecraft.gui.setScreen(parent);
	}

	private void requestClose() {
		blurFocus();
		if (!dirty) {
			closeNow();
			return;
		}
		openPopup(new ConfirmDialog(this, "Unsaved changes", "Save your changes before closing?", List.of(
			new ConfirmDialog.Choice("Save", true, () -> { save(); closeNow(); }),
			new ConfirmDialog.Choice("Discard", false, () -> { discard(); closeNow(); }),
			new ConfirmDialog.Choice("Cancel", false, () -> { })), null));
	}

	/** Escape: save and close. */
	@Override
	public void onClose() {
		blurFocus();
		save();
		closeNow();
	}

	// ---- content model --------------------------------------------------------------------------------------

	private Controls.Control controlFor(Setting<?> s) {
		return controlCache.computeIfAbsent(s.id, id -> switch (s) {
			case Setting.Bool b -> new Controls.Toggle(b);
			case Setting.Num n -> new Controls.Slider(n);
			case Setting.Choice c -> new Controls.Dropdown(c);
			case Setting.Color c -> new Controls.ColorSwatch(c);
			case Setting.Text t -> new Controls.TextField(t);
		});
	}

	/** The rows of the open tab (or the search results), each remembered with its section for the preview. */
	private List<Controls.Control> buildContent() {
		List<Controls.Control> out = new ArrayList<>();
		sectionOf.clear();
		SkyVisualsConfig cfg = cfg();
		if (!search.text().isBlank()) {
			Category last = null;
			for (Setting<?> s : registry.search(search.text())) {
				// Search shows matches even when their row is hidden by another option (sky rows depend on the edited dimension).
				if (!s.isVisible(cfg) && s.category == Category.SKYBOX) continue;
				if (s.category != last) {
					add(out, section(s.category, true), s.category);
					last = s.category;
				}
				add(out, controlFor(s), s.category);
			}
			if (out.isEmpty()) out.add(note("No settings match \"" + search.text() + "\"", Draw.TEXT_DIM));
			return out;
		}
		for (Category c : tab.sections) {
			add(out, section(c, false), c);
			for (Controls.Control row : sectionRows(c, cfg)) add(out, row, c);
		}
		return out;
	}

	private void add(List<Controls.Control> out, Controls.Control c, Category section) {
		out.add(c);
		sectionOf.put(c, section);
	}

	/** One section: notes and buttons that belong to it around its settings. */
	private List<Controls.Control> sectionRows(Category category, SkyVisualsConfig cfg) {
		List<Controls.Control> out = new ArrayList<>();
		if (category == Category.ABOUT) return aboutRows();
		for (Setting<?> s : registry.inCategory(category)) {
			if (s.isVisible(cfg)) out.add(controlFor(s));
		}
		switch (category) {
			case CHAT -> {
				out.add(cached("chat.reloadFonts", () -> new Controls.Action("Custom font file", () -> "Reload fonts", LiveApply::reloadFonts)));
				if (cfg.chat.emotes) {
					out.add(header("Emotes"));
					out.add(cached("chat.emoteList", () -> new Controls.Note(() ->
						String.join("     ", dev.skyvisuals.chat.Emotes.describe(SkyVisualsClient.cfg().chat.customEmotes)), Draw.TEXT_DIM)));
				}
			}
			case SKYBOX -> {
				out.add(cached("sky.reload", () -> new Controls.Action("Sky textures", () -> "Reload", SkyboxManager::invalidate)));
				out.add(cached("sky.note", () -> new Controls.Note(() -> "Images live in " + SkyVisualsClient.configManager().assetDir()
					+ ". Missing images fall back to the vanilla sky."
					+ (SkyboxManager.sequenceStatus().isEmpty() ? "" : " Frame sequence: " + SkyboxManager.sequenceStatus() + "."), Draw.TEXT_DIM)));
			}
			case THEME -> out.add(cached("theme.note", () -> new Controls.Note(() ->
				"A theme sets the colors of the chat, hotbar and this screen, and picks the matching sky preset "
					+ "(the custom sky itself stays on or off). Override single colors afterwards in HUD & Chat; "
					+ "choosing a theme again resets them to the theme.", Draw.TEXT_DIM)));
			case COMMANDS -> {
				out.add(0, cached("commands.note", () -> new Controls.Note(() ->
					"When on, party !commands are answered automatically (!tps, !warp, !f1-!f7, !m1-!m7, !k1-!k5, !stats). !dt only shows a banner.", Draw.TEXT_DIM)));
				if (cfg.commands.enabled) {
					out.add(header("Key bindings"));
					out.add(cached("key.requeue", () -> new Controls.KeyBind(dev.skyvisuals.commands.CommandKeys.requeue, "Requeue")));
					dev.skyvisuals.commands.CommandKeys.INSTANCE.forEach((key, mapping) -> out.add(cached("key." + key,
						() -> new Controls.KeyBind(mapping, "Send " + dev.skyvisuals.commands.PartyCommandParser.displayKey(key)))));
				}
			}
			case HUD -> {
				out.add(0, cached("hud.editor", () -> new Controls.Action("HUD layout", () -> "Edit layout",
					() -> this.minecraft.gui.setScreen(new HudEditorScreen(this)))));
				out.add(header("Your own sprites"));
				out.add(cached("hud.sprites.folder", () -> new Controls.Action("Sprites folder", () -> "Open folder", () -> {
					try {
						java.nio.file.Files.createDirectories(dev.skyvisuals.hud.HudSprites.folder());
					} catch (java.io.IOException ignored) {
						// openPath reports the problem.
					}
					Util.getPlatform().openPath(dev.skyvisuals.hud.HudSprites.folder());
				})));
				out.add(cached("hud.sprites.note", () -> new Controls.Note(() -> {
					StringBuilder sb = new StringBuilder("Put a .gif (or a folder of numbered .png frames) in the sprites folder, pick it in a slot "
						+ "above and move it in Edit layout. Videos: convert them to a GIF first.");
					for (int i = 0; i < dev.skyvisuals.hud.HudSprites.SLOTS; i++) {
						String s = dev.skyvisuals.hud.HudSprites.status(i);
						if (!s.isEmpty()) sb.append("  Sprite ").append(i + 1).append(": ").append(s).append('.');
					}
					return sb.toString();
				}, Draw.TEXT_DIM)));
			}
			case COMBAT -> out.add(cached("combat.note", () -> new Controls.Note(() ->
				"Everything here is drawn on your screen only. Attacks, damage and timing are unchanged.", Draw.TEXT_DIM)));
			case MAIN_MENU -> out.add(cached("menu.note", () -> new Controls.Note(() ->
				"Shown the next time the title screen opens. The Vanilla menu button switches back until the game restarts.", Draw.TEXT_DIM)));
			case SKYBLOCK -> {
				out.add(0, cached("skyblock.note", () -> new Controls.Note(() ->
					"These read what your client already shows (chat, sidebar, blocks near you) and draw on your screen; "
						+ "shortcut keys send one command per press. Check HYPIXEL.md before using them on a server.", Draw.TEXT_DIM)));
				out.add(cached("slayer.reset", () -> new Controls.Action("Slayer tracker", () -> "Reset session",
					dev.skyvisuals.skyblock.SlayerHelper.TRACKER::reset)));
				out.add(header("Shortcut keys"));
				for (int i = 0; i < dev.skyvisuals.commands.CommandKeys.SHORTCUTS.size(); i++) {
					int idx = i;
					out.add(cached("key.shortcut." + i, () -> new Controls.KeyBind(dev.skyvisuals.commands.CommandKeys.SHORTCUTS.get(idx),
						"Shortcut " + (idx + 1))));
				}
			}
			case DUNGEONS -> out.add(cached("dungeons.note", () -> new Controls.Note(() ->
				"Read from the sidebar, tab list, chat and particles your client already gets; drawn on your screen only. Options marked (risky) show things through walls or solve for you: Hypixel may not allow them. None of them click for you.", Draw.TEXT_DIM)));
			case SLOT_LOCKING -> {
				out.add(0, cached("slotLocks.note", () -> new Controls.Note(() ->
					"In any inventory: tap the lock key over a slot to lock or unlock it. Hold the key and drag from an inventory slot "
						+ "to a hotbar slot to bind them; then shift-click either one to swap them. Drag again, or click with the key "
						+ "held, to unbind.", Draw.TEXT_DIM)));
				out.add(cached("key.slotLock", () -> new Controls.KeyBind(dev.skyvisuals.inventory.SlotLocks.key, "Lock / bind key")));
				out.add(cached("slotLocks.clear", () -> new Controls.Action("Locks and bindings", () -> {
					SkyVisualsConfig.SlotLocks s = SkyVisualsClient.cfg().slotLocks;
					return "Clear all (" + s.locked.size() + " locked, " + s.binds.size() + " bound)";
				}, () -> {
					SkyVisualsClient.cfg().slotLocks.locked.clear();
					SkyVisualsClient.cfg().slotLocks.binds.clear();
				})));
			}
			case NOW_PLAYING -> out.add(0, cached("nowPlaying.note", () -> new Controls.Note(() ->
				"Reads the Spotify app on this computer: no login, and nothing about you is sent anywhere. On Linux and macOS "
					+ "the cover picture is fetched from Spotify's image server. Move the card in the HUD editor.", Draw.TEXT_DIM)));
			case DISCORD -> out.add(cached("discord.note", () -> new Controls.Note(() -> {
				SkyVisualsConfig.Discord d = SkyVisualsClient.cfg().discord;
				if (!d.enabled) return "Off.";
				if (d.applicationId.isBlank()) return "Paste the application ID of your Discord app (discord.com/developers, New Application, "
					+ "name it Sky Visuals and upload the logo as an art asset called \"logo\").";
				return "Shown while the Discord app is open on this computer.";
			}, Draw.TEXT_DIM)));
			case CAMERA -> {
				out.add(0, cached("camera.note", () -> new Controls.Note(() ->
					"Hold the zoom key to zoom and the freelook key to look around your character without turning. "
						+ "Freelook is camera only, but some servers treat it as a grey area.", Draw.TEXT_DIM)));
				out.add(header("Key bindings"));
				out.add(cached("key.zoom", () -> new Controls.KeyBind(dev.skyvisuals.view.ViewKeys.zoom(), "Zoom (hold)")));
				out.add(cached("key.freelook", () -> new Controls.KeyBind(dev.skyvisuals.view.ViewKeys.freelook(), "Freelook (hold)")));
				out.add(cached("key.fullbright", () -> new Controls.KeyBind(dev.skyvisuals.view.ViewKeys.fullbright, "Fullbright (toggle)")));
			}
			case COSMETICS -> {
				out.add(0, cached("cosmetics.note", () -> new Controls.Note(() ->
					"Only you see these, on your own player (third person, F5). Nothing is sent to the server or other players.", Draw.TEXT_DIM)));
				out.add(1, cached("cosmetics.wardrobe", () -> new Controls.Action("Wardrobe", () -> "Open wardrobe",
					() -> this.minecraft.gui.setScreen(new WardrobeScreen(this)))));
				out.add(cached("cosmetics.folder", () -> new Controls.Action("Custom cape image", () -> "Open folder", () -> {
					java.nio.file.Path dir = dev.skyvisuals.cosmetics.Cosmetics.customCapeFile().getParent();
					try {
						java.nio.file.Files.createDirectories(dir);
					} catch (java.io.IOException ignored) {
						// openPath reports the problem.
					}
					Util.getPlatform().openPath(dir);
				})));
			}
			case PERFORMANCE -> {
				out.add(0, cached("perf.note", () -> new Controls.Note(() ->
					"These only skip drawing far-away things; nothing in the world changes. They stack with Sodium, Lithium, "
						+ "FerriteCore, ImmediatelyFast and EntityCulling, which give the biggest boost when installed.", Draw.TEXT_DIM)));
				out.add(1, cached("perf.recommended", () -> new Controls.Action("SkyBlock boost", () -> "Apply recommended",
					() -> SettingsRegistry.applyRecommendedPerformance(SkyVisualsClient.cfg()))));
				out.add(cached("perf.status", () -> new Controls.Note(() -> {
					Runtime rt = Runtime.getRuntime();
					long used = (rt.totalMemory() - rt.freeMemory()) >> 20;
					return "Memory " + used + " / " + (rt.maxMemory() >> 20) + " MB  |  " + this.minecraft.getFps() + " fps"
						+ (dev.skyvisuals.perf.Culling.dynamicFpsInstalled() ? "  |  Dynamic FPS handles background FPS" : "");
				}, Draw.TEXT_DIM)));
			}
			case MOTION_BLUR -> out.add(cached("blur.note", () -> new Controls.Note(() ->
				"Blends each frame with an accumulated history. Pauses while a menu is open or the game is paused.", Draw.TEXT_DIM)));
			default -> { }
		}
		return out;
	}

	private Controls.Control cached(String key, java.util.function.Supplier<Controls.Control> make) {
		return controlCache.computeIfAbsent(key, k -> make.get());
	}

	private Controls.Control header(String title) {
		return controlCache.computeIfAbsent("header." + title, k -> new Controls.Header(title));
	}

	private Controls.Control section(Category c, boolean compact) {
		return controlCache.computeIfAbsent("section." + c + compact, k -> new Section(c, compact));
	}

	private Controls.Control note(String text, int color) {
		return new Controls.Note(() -> text, color);
	}

	private List<Controls.Control> aboutRows() {
		List<Controls.Control> rows = new ArrayList<>();
		rows.add(cached("about.title", () -> new Controls.Note(() -> "Sky Visuals " + SkyVisualsClient.version()
			+ " for Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().name() + " (Fabric).", Draw.TEXT)));
		rows.add(cached("about.visual", () -> new Controls.Note(() -> "No change to attack cooldown, reach, damage, mining speed or hit "
			+ "timing. Defaults look like vanilla. Only the opt-in Commands and SkyBlock features send commands or use the Hypixel API (see HYPIXEL.md).", Draw.TEXT_DIM)));
		rows.add(cached("about.keys", () -> new Controls.Note(() -> "Open this screen with Right Shift (rebind in Controls). "
			+ "Tab / Shift+Tab moves focus, Enter or Space activates, arrows adjust sliders, right-click a row to reset it.", Draw.TEXT_DIM)));
		rows.add(cached("about.screenshots", () -> new Controls.Action("Screenshots", () -> "Open gallery",
			() -> this.minecraft.gui.setScreen(new ScreenshotScreen(this)))));
		rows.add(cached("about.style", () -> new Controls.Action("Sky Visuals look", () -> "Apply style", () -> {
			StylePreset.apply(cfg());
			LiveApply.applyAll();
			recomputeDirty();
		})));
		rows.add(cached("about.folder", () -> new Controls.Action("User files folder", () -> "Open folder",
			() -> Util.getPlatform().openPath(SkyVisualsClient.configManager().assetDir()))));
		rows.add(cached("about.reload", () -> new Controls.Action("Config file", () -> "Reload from disk", () -> {
			SkyVisualsClient.configManager().load();
			snapshot = ConfigManager.copy(cfg());
			LiveApply.applyAll();
			recomputeDirty();
		})));
		rows.add(cached("about.shareExport", () -> new Controls.Action("Share code",
			() -> Util.getMillis() - shareCopiedAt < 1500 ? "Copied!" : "Copy my settings", () -> {
				this.minecraft.keyboardHandler.setClipboard(dev.skyvisuals.config.ShareCode.export(cfg()));
				shareCopiedAt = Util.getMillis();
			})));
		rows.add(cached("about.shareImport", () -> new Controls.Action("Import a share code", () -> "Paste from clipboard", this::importShareCode)));
		rows.add(cached("about.shareNote", () -> new Controls.Note(() -> "A share code is all your settings as text. Your API key, "
			+ "whitelist, Discord app, slot locks and item names are never in it and are kept when you import.", Draw.TEXT_DIM)));
		for (Setting<?> s : registry.inCategory(Category.ABOUT)) rows.add(controlFor(s));
		rows.add(cached("about.updateStatus", () -> new Controls.Note(() -> "Updates: " + dev.skyvisuals.update.Updater.status
			+ (dev.skyvisuals.update.Updater.manifestUrl().isEmpty() ? "" : " (" + dev.skyvisuals.update.Updater.manifestUrl() + ")"), Draw.TEXT_DIM)));
		rows.add(cached("about.updateNow", () -> new Controls.Action("Updates", () -> "Check now", () -> dev.skyvisuals.update.Updater.check(true))));
		rows.add(cached("about.path", () -> new Controls.Note(() -> "Config: " + SkyVisualsClient.configManager().file(), Draw.TEXT_DIM)));
		return rows;
	}

	/** A section's title, its colour bar and one line of description; compact in search results. */
	private static final class Section extends Controls.Control {
		final Category category;
		private final boolean compact;

		Section(Category category, boolean compact) {
			super(null);
			this.category = category;
			this.compact = compact;
		}

		@Override
		int height(Ui ui) {
			return compact ? 20 : 36;
		}

		@Override
		boolean focusable() {
			return false;
		}

		@Override
		void render(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
			Font font = ui.font();
			int top = y + (compact ? 6 : 10);
			int end = Controls.spaced(g, font, category.title.toUpperCase(java.util.Locale.ROOT), x + 3, top, Controls.headingColor());
			g.fill(end + 8, top + 4, x + w - 2, top + 5, 0x12FFFFFF);
			if (!compact) g.text(font, font.plainSubstrByWidth(category.description, w - 8), x + 3, top + 13, Draw.TEXT_DIM, false);
		}

		@Override
		void renderControl(Ui ui, GuiGraphicsExtractor g, int mx, int my, boolean focused) {
		}

		@Override
		boolean mouseClicked(Ui ui, double mx, double my, int button) {
			return false;
		}
	}

	// ---- geometry, shared by drawing and clicks ---------------------------------------------------------------

	private int[] saveRect() {
		return new int[] {px + pw - 88, py + 10, 52, 18};
	}

	private int[] closeRect() {
		return new int[] {px + pw - 30, py + 10, 18, 18};
	}

	private int[] searchRect() {
		int w = Math.min(170, Math.max(90, pw / 4));
		return new int[] {saveRect()[0] - 8 - w, py + 10, w, 18};
	}

	/** Tab pills {x, y, w, h}, laid out left to right and narrowed to fit. */
	private int[][] tabRects() {
		Tab[] tabs = Tab.values();
		int[] natural = new int[tabs.length];
		int total = 0;
		for (int i = 0; i < tabs.length; i++) {
			natural[i] = this.font.width(tabs[i].title) + 16;
			total += natural[i];
		}
		float squeeze = Math.min(1, (pw - 24f) / total);
		int[][] out = new int[tabs.length][];
		int x = px + 6;
		for (int i = 0; i < tabs.length; i++) {
			int w = Math.max(28, (int) (natural[i] * squeeze));
			out[i] = new int[] {x, py + HEADER_H, w, TABS_H};
			x += w;
		}
		return out;
	}

	private int[] resetTabRect() {
		return new int[] {contentX - 4, py + ph - FOOTER_H + 3, this.font.width("Reset tab") + 12, 16};
	}

	private int[] resetAllRect() {
		int[] tabReset = resetTabRect();
		return new int[] {tabReset[0] + tabReset[2] + 2, tabReset[1], this.font.width("Reset all") + 12, 16};
	}

	private static boolean in(double mx, double my, int[] r) {
		return Controls.inside(mx, my, r[0], r[1], r[2], r[3]);
	}

	private void layout() {
		pw = Math.min(width - 20, 700);
		ph = Math.min(height - 20, 400);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		showPreview = pw >= 460;
		contentX = px + 12;
		contentY = py + HEADER_H + TABS_H + 8;
		contentW = pw - 24 - 6 - (showPreview ? PREVIEW_W + 10 : 0);
		contentH = ph - HEADER_H - TABS_H - 8 - FOOTER_H - 4;

		visible.clear();
		visible.addAll(buildContent());
		int total = 0;
		for (Controls.Control c : visible) {
			c.x = contentX;
			c.w = contentW;
			total += c.height(this);
		}
		contentHeight = total;
		if (pendingSection != null) {
			int top = 0;
			for (Controls.Control c : visible) {
				if (c instanceof Section s && s.category == pendingSection) break;
				top += c.height(this);
			}
			scroll = top;
			pendingSection = null;
		}
		scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - contentH)));
		int top = contentY - (int) scroll;
		for (Controls.Control c : visible) {
			c.y = top;
			top += c.height(this);
		}
	}

	/** The section the preview shows: the hovered row's, else the one at the top of the list. */
	private Category previewSection(int mx, int my) {
		if (Controls.inside(mx, my, contentX, contentY, contentW, contentH)) {
			for (Controls.Control c : visible) {
				if (my >= c.y && my < c.y + c.height(this) && sectionOf.containsKey(c)) return sectionOf.get(c);
			}
		}
		Category shown = tab.sections.getFirst();
		for (Controls.Control c : visible) {
			if (c.y > contentY + 8) break;
			Category s = sectionOf.get(c);
			if (s != null) shown = s;
		}
		return shown;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (this.minecraft.level == null) this.extractPanorama(g, a);
		this.extractBlurredBackground(g);
		g.fill(0, 0, this.width, this.height, 0x80000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		layout();
		int pmx = popup != null && popup.modal() ? -1 : mx;
		int pmy = popup != null && popup.modal() ? -1 : my;
		Font font = this.font;
		float intro = MainMenuScreen.easeOut((Util.getMillis() - openedAt) / 250f);
		boolean searching = !search.text().isBlank();

		// panel: soft shadow, a faint wash of the theme colour at the top (the "sky"), one hairline under the tabs
		for (int i = 4; i >= 1; i--) Draw.roundedRect(g, px - i, py - i + 3, pw + i * 2, ph + i * 2, RADIUS + i, 0x12000000);
		int main = Draw.lerpColor(Draw.PANEL_SOLID, 0xFF000000, 0.22f);
		Draw.roundedRect(g, px, py, pw, ph, RADIUS, main);
		g.enableScissor(px, py, px + pw, py + HEADER_H + TABS_H);
		Draw.roundedRect(g, px, py, pw, HEADER_H + TABS_H + RADIUS, RADIUS, Draw.lerpColor(main, Draw.ACCENT, 0.08f));
		g.disableScissor();
		g.fillGradient(px + 1, py + HEADER_H + TABS_H - 30, px + pw - 1, py + HEADER_H + TABS_H, 0x00000000, 0x10000000);
		int rule = py + HEADER_H + TABS_H;
		g.fill(px + 1, rule, px + pw - 1, rule + 1, 0x14FFFFFF);
		Draw.roundedOutline(g, px, py, pw, ph, RADIUS, 0x1AFFFFFF);

		// header: logo and name, search, save, close
		logo(g, px + 14, py + 11);
		g.pose().pushMatrix();
		g.pose().translate(px + 38, py + 12 + (1 - intro) * 3);
		g.pose().scale(1.25f, 1.25f);
		g.text(font, "Sky Visuals", 0, 0, 0xFFFFFFFF, true);
		g.pose().popMatrix();
		g.text(font, "v" + SkyVisualsClient.version(), px + 38 + (int) (font.width("Sky Visuals") * 1.25f) + 5, py + 15,
			Draw.withOpacity(Draw.TEXT_DIM, 0.75f), false);

		int[] sr = searchRect();
		boolean searchFocused = focus == Fixed.SEARCH;
		Draw.panel(g, sr[0], sr[1], sr[2], sr[3], 5, 0x40000000, searchFocused ? Draw.ACCENT_BRIGHT : 0x14FFFFFF);
		String st = search.text();
		if (st.isEmpty() && !searchFocused) {
			g.text(font, "Search", sr[0] + 7, sr[1] + 5, Draw.TEXT_DIM, false);
			String keys = "Ctrl F";
			int kw = font.width(keys);
			if (font.width("Search") + kw + 24 < sr[2]) g.text(font, keys, sr[0] + sr[2] - 7 - kw, sr[1] + 5, Draw.withOpacity(Draw.TEXT_DIM, 0.5f), false);
		} else {
			String shown = font.plainSubstrByWidth(st, sr[2] - 14);
			g.text(font, shown, sr[0] + 7, sr[1] + 5, Draw.TEXT, false);
			if (searchFocused && (int) (time() * 2) % 2 == 0) {
				int cx = sr[0] + 7 + font.width(shown.substring(0, Math.min(shown.length(), search.cursor())));
				g.fill(cx, sr[1] + 4, cx + 1, sr[1] + 14, Draw.TEXT);
			}
		}
		if (dirty) {
			String u = "Unsaved changes";
			int ux = sr[0] - 10 - font.width(u);
			if (ux > px + 38 + (int) (font.width("Sky Visuals") * 1.25f) + 50) g.text(font, u, ux, py + 17, 0xFFE8C547, false);
		}
		int[] save = saveRect();
		Controls.button(g, font, save[0], save[1], save[2], save[3], "Save", in(pmx, pmy, save) || focus == Fixed.SAVE, dirty);
		ring(g, focus == Fixed.SAVE, save[0], save[1], save[2], save[3]);
		int[] close = closeRect();
		boolean closeHover = in(pmx, pmy, close) || focus == Fixed.CLOSE;
		if (closeHover) Draw.roundedRect(g, close[0], close[1], close[2], close[3], 5, 0x40E5534B);
		g.text(font, "✕", close[0] + 6, close[1] + 5, closeHover ? 0xFFFFFFFF : Draw.TEXT_DIM, false);
		ring(g, focus == Fixed.CLOSE, close[0], close[1], close[2], close[3]);

		// tabs: plain words; the open one is white and an accent line slides under it, sitting on the hairline
		int[][] tabs = tabRects();
		for (Tab t : Tab.values()) {
			int[] r = tabs[t.ordinal()];
			boolean selected = t == tab && !searching;
			boolean hover = in(pmx, pmy, r);
			ring(g, focus == t, r[0], r[1] + 2, r[2], r[3] - 6);
			String label = font.plainSubstrByWidth(t.title, r[2] - 8);
			g.text(font, label, r[0] + (r[2] - font.width(label)) / 2, r[1] + 5,
				selected ? 0xFFFFFFFF : hover || focus == t ? Draw.TEXT : Draw.lerpColor(Draw.TEXT, Draw.TEXT_DIM, 0.55f), selected);
		}
		int[] sel = tabs[tab.ordinal()];
		if (underlineW < 0) { underlineX = sel[0]; underlineW = sel[2]; }
		underlineX += (sel[0] - underlineX) * 0.3f;
		underlineW += (sel[2] - underlineW) * 0.3f;
		underlineAlpha += ((searching ? 0 : 1) - underlineAlpha) * 0.3f;
		if (underlineAlpha > 0.02f) {
			Draw.roundedRect(g, underlineX + 4, rule - 1, underlineW - 8, 2, 1, Draw.withOpacity(Draw.lerpColor(Draw.ACCENT_BRIGHT, 0xFFFFFFFF, 0.2f), underlineAlpha));
		}

		// content: sections on rounded cards with thin dividers between rows, sliding in when the tab changes
		float slide = MainMenuScreen.easeOut((Util.getMillis() - tabChangedAt) / 200f);
		g.enableScissor(contentX - 2, contentY, contentX + contentW + 2, contentY + contentH);
		g.pose().pushMatrix();
		g.pose().translate(0, (1 - slide) * 8);
		drawCards(g);
		for (Controls.Control c : visible) {
			if (c.y + c.height(this) < contentY || c.y > contentY + contentH) continue;
			c.render(this, g, Controls.inside(pmx, pmy, contentX, contentY, contentW, contentH) ? pmx : -1, pmy, focus == c);
		}
		g.pose().popMatrix();
		if (scroll > 0) g.fillGradient(contentX - 2, contentY, contentX + contentW + 2, contentY + 10, main, main & 0x00FFFFFF);
		if (scroll < contentHeight - contentH) g.fillGradient(contentX - 2, contentY + contentH - 12, contentX + contentW + 2, contentY + contentH, main & 0x00FFFFFF, main);
		g.disableScissor();
		if (contentHeight > contentH) {
			float frac = contentH / (float) contentHeight;
			float barH = Math.max(16, contentH * frac);
			float barY = contentY + (float) (scroll / (contentHeight - contentH)) * (contentH - barH);
			Draw.roundedRect(g, contentX + contentW + 3, barY, 3, barH, 1.5f, 0x40FFFFFF);
		}

		// footer
		if (!searching) {
			int[] r = resetTabRect();
			quietButton(g, r, "Reset tab", in(pmx, pmy, r) || focus == Fixed.RESET_TAB, false);
			ring(g, focus == Fixed.RESET_TAB, r[0], r[1], r[2], r[3]);
		}
		int[] ra = resetAllRect();
		quietButton(g, ra, "Reset all", in(pmx, pmy, ra) || focus == Fixed.RESET_ALL, true);
		ring(g, focus == Fixed.RESET_ALL, ra[0], ra[1], ra[2], ra[3]);
		String hint = "Right-click a setting to reset it";
		int hintX = contentX + contentW - font.width(hint);
		if (hintX > ra[0] + ra[2] + 10) g.text(font, hint, hintX, ra[1] + 4, Draw.withOpacity(Draw.TEXT_DIM, 0.55f), false);

		if (showPreview) {
			int prx = px + pw - PREVIEW_W - 12;
			Previews.render(previewSection(pmx, pmy), g, font, cfg(), prx, contentY, PREVIEW_W, py + ph - 10 - contentY, time());
		}

		if (popup != null) {
			g.nextStratum();
			popup.render(g, mx, my);
		}
	}

	/** A rounded card behind each run of rows between headers and notes, with a thin line between rows. */
	private void drawCards(GuiGraphicsExtractor g) {
		int start = -1;
		for (int i = 0; i <= visible.size(); i++) {
			Controls.Control c = i < visible.size() ? visible.get(i) : null;
			boolean row = c != null && !(c instanceof Controls.Header) && !(c instanceof Controls.Note) && !(c instanceof Section);
			if (row && start < 0) start = i;
			if (!row && start >= 0) {
				Controls.Control first = visible.get(start);
				Controls.Control last = visible.get(i - 1);
				int top = first.y;
				int bottom = last.y + last.height(this);
				Draw.roundedRect(g, contentX, top, contentW, bottom - top, 6, 0x0BFFFFFF);
				Draw.roundedOutline(g, contentX, top, contentW, bottom - top, 6, 0x10FFFFFF);
				for (int k = start + 1; k < i; k++) {
					int ly = visible.get(k).y;
					g.fill(contentX + 10, ly, contentX + contentW - 10, ly + 1, 0x0DFFFFFF);
				}
				start = -1;
			}
		}
	}

	private static void ring(GuiGraphicsExtractor g, boolean on, float x, float y, float w, float h) {
		if (on) Draw.roundedOutline(g, x - 1, y - 1, w + 2, h + 2, Math.min(6, h / 2 + 1), Controls.focusColor());
	}

	/** A footer action without a frame: just its word, with a soft fill on hover. Destructive ones turn red then. */
	private void quietButton(GuiGraphicsExtractor g, int[] r, String text, boolean hover, boolean destructive) {
		if (hover) Draw.roundedRect(g, r[0], r[1], r[2], r[3], 4, destructive ? 0x26E5534B : 0x12FFFFFF);
		int color = hover ? (destructive ? 0xFFFF8A80 : 0xFFFFFFFF) : Draw.TEXT_DIM;
		g.text(this.font, text, r[0] + (r[2] - this.font.width(text)) / 2, r[1] + 4, color, false);
	}

	/** A 16 px pixel-art sky: the theme's colours as a gradient, a sun and a cloud. Corners are cut like a Minecraft icon. */
	private static void logo(GuiGraphicsExtractor g, int x, int y) {
		g.fillGradient(x, y, x + 16, y + 16, Draw.lerpColor(Draw.ACCENT, 0xFF000000, 0.15f), Draw.lerpColor(Draw.ACCENT_BRIGHT, 0xFFFFFFFF, 0.35f));
		g.fill(x + 10, y + 3, x + 13, y + 6, 0xFFFFE08A);
		g.fill(x + 5, y + 8, x + 9, y + 10, 0xFFFFFFFF);
		g.fill(x + 3, y + 10, x + 13, y + 12, 0xFFFFFFFF);
		g.fill(x + 1, y + 12, x + 15, y + 14, 0xFFDCE1EC);
		int cut = 0xFF000000 | Draw.lerpColor(Draw.PANEL_SOLID, 0xFF000000, 0.2f);
		g.fill(x, y, x + 1, y + 1, cut);
		g.fill(x + 15, y, x + 16, y + 1, cut);
		g.fill(x, y + 15, x + 1, y + 16, cut);
		g.fill(x + 15, y + 15, x + 16, y + 16, cut);
		Draw.roundedOutline(g, x - 1, y - 1, 18, 18, 2, 0x26FFFFFF);
	}

	// ---- focus ----------------------------------------------------------------------------------------------

	/** Search, the tabs, then the rows from the top of the visible list down (wrapping), then footer and header buttons. */
	private List<Object> focusOrder() {
		List<Object> order = new ArrayList<>();
		order.add(Fixed.SEARCH);
		order.addAll(List.of(Tab.values()));
		List<Controls.Control> rows = new ArrayList<>();
		for (Controls.Control c : visible) if (c.focusable()) rows.add(c);
		int first = 0;
		if (openedSection != null && search.text().isBlank()) {
			while (first < rows.size() && sectionOf.get(rows.get(first)) != openedSection) first++;
		} else {
			while (first < rows.size() && rows.get(first).y < contentY) first++;
		}
		if (first == rows.size()) first = 0;
		order.addAll(rows.subList(first, rows.size()));
		order.addAll(rows.subList(0, first));
		if (search.text().isBlank()) order.add(Fixed.RESET_TAB);
		order.add(Fixed.RESET_ALL);
		order.add(Fixed.SAVE);
		order.add(Fixed.CLOSE);
		return order;
	}

	private void setFocus(Object next) {
		if (next == focus) return;
		blurFocus();
		focus = next;
		if (next instanceof Controls.Control c) {
			// keep it visible
			if (c.y < contentY) scroll -= contentY - c.y;
			else if (c.y + c.height(this) > contentY + contentH) scroll += c.y + c.height(this) - (contentY + contentH);
		}
	}

	private void blurFocus() {
		if (focus instanceof Controls.Control c) c.blur(this);
	}

	private void moveFocus(boolean forward) {
		List<Object> order = focusOrder();
		int i = order.indexOf(focus);
		int next = i < 0 ? (forward ? 0 : order.size() - 1) : Math.floorMod(i + (forward ? 1 : -1), order.size());
		setFocus(order.get(next));
	}

	private void selectTab(Tab t) {
		blurFocus();
		if (t != tab || !search.text().isBlank()) tabChangedAt = Util.getMillis();
		openedSection = null;
		tab = t;
		search.set("");
		scroll = 0;
		closePopup();
	}

	private void activateFixed(Fixed f) {
		switch (f) {
			case SEARCH -> { }
			case SAVE -> save();
			case CLOSE -> requestClose();
			case RESET_TAB -> {
				Tab target = tab;
				openPopup(new ConfirmDialog(this, "Reset " + target.title + "?",
					"Every setting in " + target.title + " goes back to its default (the vanilla look).",
					List.of(new ConfirmDialog.Choice("Reset", true, () -> {
						for (Category c : target.sections) registry.resetCategory(cfg(), c);
						LiveApply.applyAll();
						recomputeDirty();
					}), new ConfirmDialog.Choice("Cancel", false, () -> { })), null));
			}
			case RESET_ALL -> openPopup(new ConfirmDialog(this, "Reset everything?",
				"Every Sky Visuals setting goes back to its default (the vanilla look).",
				List.of(new ConfirmDialog.Choice("Reset all", true, () -> {
					registry.resetAll(cfg());
					LiveApply.applyAll();
					recomputeDirty();
				}), new ConfirmDialog.Choice("Cancel", false, () -> { })), null));
		}
	}

	// ---- input ----------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		int button = event.button();
		if (popup != null) {
			if (popup.mouseClicked(mx, my, button)) return true;
			if (popup.modal()) return true;
			closePopup();
			return true;
		}
		// header
		if (in(mx, my, saveRect())) { setFocus(Fixed.SAVE); save(); return true; }
		if (in(mx, my, closeRect())) { requestClose(); return true; }
		if (in(mx, my, searchRect())) { setFocus(Fixed.SEARCH); return true; }
		int[][] tabs = tabRects();
		for (Tab t : Tab.values()) {
			if (in(mx, my, tabs[t.ordinal()])) {
				selectTab(t);
				setFocus(t);
				return true;
			}
		}
		// content
		if (Controls.inside(mx, my, contentX, contentY, contentW, contentH)) {
			for (Controls.Control c : visible) {
				if (my >= c.y && my < c.y + c.height(this)) {
					if (c.focusable()) setFocus(c);
					c.mouseClicked(this, mx, my, button);
					return true;
				}
			}
			blurFocus();
			focus = null;
			return true;
		}
		// footer
		if (search.text().isBlank() && in(mx, my, resetTabRect())) {
			setFocus(Fixed.RESET_TAB);
			activateFixed(Fixed.RESET_TAB);
			return true;
		}
		if (in(mx, my, resetAllRect())) {
			setFocus(Fixed.RESET_ALL);
			activateFixed(Fixed.RESET_ALL);
			return true;
		}
		blurFocus();
		focus = null;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (popup != null) return popup.mouseDragged(event.x(), event.y());
		if (focus instanceof Controls.Control c) return c.mouseDragged(this, event.x(), event.y());
		return false;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (popup != null) popup.mouseReleased();
		if (focus instanceof Controls.Control c) c.mouseReleased(this);
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (popup != null) return true;
		if (Controls.inside(mx, my, contentX, contentY, contentW + 8, contentH)) {
			scroll = Math.max(0, Math.min(Math.max(0, contentHeight - contentH), scroll - scrollY * 18));
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (popup != null) {
			if (!popup.keyPressed(e) && e.key() == GLFW.GLFW_KEY_ESCAPE) closePopup();
			return true;
		}
		if (focus instanceof Controls.Control c && c.editing()) {
			if (c.keyPressed(this, e)) return true;
		}
		if (e.key() == GLFW.GLFW_KEY_S && e.hasControlDown()) {
			save();
			return true;
		}
		if (e.key() == GLFW.GLFW_KEY_F && e.hasControlDown()) {
			setFocus(Fixed.SEARCH);
			return true;
		}
		if (e.key() == GLFW.GLFW_KEY_TAB) {
			moveFocus(!e.hasShiftDown());
			return true;
		}
		if (e.isEscape()) {
			onClose();
			return true;
		}
		if (focus == Fixed.SEARCH) {
			if (e.isPaste()) {
				search.insert(this.minecraft.keyboardHandler.getClipboard());
				scroll = 0;
				return true;
			}
			switch (e.key()) {
				case GLFW.GLFW_KEY_BACKSPACE -> { search.backspace(); scroll = 0; }
				case GLFW.GLFW_KEY_DELETE -> { search.delete(); scroll = 0; }
				case GLFW.GLFW_KEY_LEFT -> search.left();
				case GLFW.GLFW_KEY_RIGHT -> search.right();
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_DOWN -> moveFocus(true);
				default -> { return false; }
			}
			return true;
		}
		if (focus instanceof Tab t) {
			int n = Tab.values().length;
			switch (e.key()) {
				case GLFW.GLFW_KEY_LEFT -> { Tab x = Tab.values()[Math.floorMod(t.ordinal() - 1, n)]; selectTab(x); setFocus(x); }
				case GLFW.GLFW_KEY_RIGHT -> { Tab x = Tab.values()[Math.floorMod(t.ordinal() + 1, n)]; selectTab(x); setFocus(x); }
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> selectTab(t);
				default -> { return false; }
			}
			return true;
		}
		if (focus instanceof Fixed f && Controls.isActivate(e)) {
			activateFixed(f);
			return true;
		}
		if (focus instanceof Controls.Control c) {
			if (c.keyPressed(this, e)) return true;
			if (e.key() == GLFW.GLFW_KEY_UP || e.key() == GLFW.GLFW_KEY_DOWN) {
				moveFocus(e.key() == GLFW.GLFW_KEY_DOWN);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (popup != null) return popup.charTyped(e);
		if (focus instanceof Controls.Control c && c.charTyped(this, e)) return true;
		if (focus == Fixed.SEARCH) {
			search.insert(e.codepointAsString());
			scroll = 0;
			return true;
		}
		return false;
	}
}
