package dev.skyvisuals.ui;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.render.Draw;
import dev.skyvisuals.settings.Category;
import dev.skyvisuals.settings.DungeonPresets;
import dev.skyvisuals.skyblock.SkySession;
import dev.skyvisuals.skyblock.SessionStats;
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
 * A category rail, section selector and matching live preview. Edits apply at once;
 * Escape or Save writes the file; closing with the X asks about unsaved changes. UI only: option definitions,
 * validation and resets live in {@link SettingsRegistry}.
 */
public class SettingsScreen extends Screen implements Ui {
	private static final int HEADER_H = 38;
	private static final int TABS_H = 23;
	private static final int FOOTER_H = 28;
	private static final int RADIUS = 9;

	private enum Fixed { SEARCH, RESET_TAB, RESET_ALL, SAVE, CLOSE, PREVIEW }

	private final @Nullable Screen parent;
	private final SettingsRegistry registry = SkyVisualsClient.settings();
	private final Map<String, Controls.Control> controlCache = new HashMap<>();
	private SkyVisualsConfig snapshot;
	private boolean dirty;
	private Tab tab;
	private Category section;
	private boolean expanded;
	private Category expandedSection;
	private Category searchPreview;
	private boolean draggingScroll;
	private double gripOffset;
	private long savedAt = -2000;
	private Controls.@Nullable Control hovered;
	private long hoverStart;
	private final TextInput search = new TextInput("", 40, c -> c >= 32 && c != 127);
	private double scroll;
	private int contentHeight;
	private Object focus;
	private @Nullable Popup popup;
	private final long openedAt = Util.getMillis();
	private long tabChangedAt = Util.getMillis();
	private int transitionDirection = 1;
	private Tab previousTab;
	// layout, recomputed every frame
	private int px, py, pw, ph;
	private int contentX, contentY, contentW, contentH;
	private int rail, previewW;
	private boolean compact, showPreview;
	private final List<Controls.Control> visible = new ArrayList<>();
	private final Map<Controls.Control, Category> sectionOf = new IdentityHashMap<>();

	public SettingsScreen(@Nullable Screen parent) {
		this(parent, Category.THEME);
	}

	/** Opens on the tab holding {@code initial}, showing that section. */
	public SettingsScreen(@Nullable Screen parent, Category initial) {
		super(Component.literal("Sky Visuals"));
		this.parent = parent;
		this.tab = initial.tab();
		this.previousTab = tab;
		this.section = initial;
		this.searchPreview = initial;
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

	private long shareCopiedAt, presetStoredAt = -2000;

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

	@Override
	protected void init() {
		recomputeDirty();
		draggingScroll = false;
		layout();
	}

	private void save() {
		blurFocus();
		savedAt = Util.getMillis();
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
			case Setting.Choice c -> c.id.equals("theme.name") ? new Controls.Themes(c) : new Controls.Dropdown(c);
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
					add(out, section(s.category), s.category);
					last = s.category;
				}
				add(out, controlFor(s), s.category);
			}
			if (out.isEmpty()) out.add(note("No settings match \"" + search.text() + "\"", Draw.TEXT_DIM));
			return out;
		}
		for (Controls.Control row : sectionRows(section, cfg)) add(out, row, section);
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
			case THEME -> {
				out.add(1, cached("theme.note", () -> new Controls.Note(() ->
					"Applies to menus, chat and the hotbar. Also picks a sky preset without turning custom skies on. Selecting a theme again resets custom colors.", Draw.TEXT_DIM)));
				int sound = out.indexOf(controlFor(registry.byId("visuals.clickSound")));
				if (cfg.theme.custom) {
					out.add(sound++, cached("theme.copy", () -> new Controls.Action("Chat and hotbar", () -> "Apply colors", () -> {
						cfg().chat.accentColor = cfg().hud.selectedSlotColor = Draw.ACCENT;
						cfg().chat.backgroundColor = cfg().hud.hotbarBackgroundColor = Draw.PANEL_SOLID;
						cfg().chat.borderColor = cfg().hud.borderColor = Draw.BORDER;
						recomputeDirty();
					})));
				}
				out.add(sound, header("Menu sounds"));
			}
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
				if (cfg.skyblock.sessionTracker) {
					out.add(1, cached("session.exclude", () -> new Controls.Action("Last purse change",
						() -> "Exclude " + SessionStats.coins(SkySession.stats().lastChange()), () -> SkySession.stats().excludeLast())));
					out.add(2, cached("session.correct", () -> new Controls.Action("Corrections",
						() -> "Adjust " + SessionStats.coins(SkySession.stats().corrections()), () -> openPopup(new TransferDialog(this)))));
					out.add(3, cached("session.reset", () -> new Controls.Action("Session stats", () -> "Reset session",
						() -> openPopup(new ConfirmDialog(this, "Reset session?", "Clear this session's coin totals, runs and Slayer kills?",
							List.of(new ConfirmDialog.Choice("Reset", true, SkySession::reset),
								new ConfirmDialog.Choice("Cancel", false, () -> {})), null)))));
					out.add(4, note("Exclude the latest purse change or adjust net profit for an earlier transfer. Use only one per transfer. Unsold loot is excluded.", Draw.TEXT_DIM));
				}
				out.add(0, cached("skyblock.note", () -> new Controls.Note(() ->
					"These read what your client already shows (chat, sidebar, blocks near you) and draw on your screen; "
						+ "shortcut keys send one command per press. Check HYPIXEL.md before using them on a server.", Draw.TEXT_DIM)));
				out.add(header("Shortcut keys"));
				for (int i = 0; i < dev.skyvisuals.commands.CommandKeys.SHORTCUTS.size(); i++) {
					int idx = i;
					out.add(cached("key.shortcut." + i, () -> new Controls.KeyBind(dev.skyvisuals.commands.CommandKeys.SHORTCUTS.get(idx),
						"Shortcut " + (idx + 1))));
				}
			}
			case SLAYERS -> {
				if (cfg.skyblock.slayerHealth) {
					out.add(2, cached("slayer.edit", () -> new Controls.Action("Health panel", () -> "Edit layout",
						() -> minecraft.gui.setScreen(new HudEditorScreen(this)))));
				}
				if (cfg.skyblock.slayerTracker) out.add(cached("slayer.reset", () -> new Controls.Action("Slayer tracker",
					() -> "Reset session", dev.skyvisuals.skyblock.SlayerHelper.TRACKER::reset)));
				out.add(note("Reads boss bars and nearby labels. A + timer counts from first sight. The HP loss rate includes other players.", Draw.TEXT_DIM));
			}
			case DUNGEONS -> {
				out.add(2, cached("preset.apply", () -> new Controls.Action("Switch layout", () -> "Load preset", () -> {
					DungeonPresets.load(cfg());
					recomputeDirty();
				})));
				out.add(3, cached("preset.save", () -> new Controls.Action("Current layout", () -> Util.getMillis() - presetStoredAt < 1400 ? "Stored!" : "Store in preset", () -> {
					DungeonPresets.store(cfg());
					recomputeDirty();
					presetStoredAt = Util.getMillis();
				})));
				out.add(4, cached("preset.edit", () -> new Controls.Action("Panel positions", () -> "Edit layout",
					() -> minecraft.gui.setScreen(new HudEditorScreen(this)))));
				out.add(cached("dungeons.note", () -> new Controls.Note(() ->
				"Read from the sidebar, tab list, chat and particles your client already gets; drawn on your screen only. Options marked (risky) show things through walls or solve for you: Hypixel may not allow them. None of them click for you.", Draw.TEXT_DIM)));
			}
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
					"Press F5 to see your outfit in third person.", Draw.TEXT_DIM)));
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

	private Controls.Control section(Category c) {
		return controlCache.computeIfAbsent("section." + c, k -> new Section(c));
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

	/** Group global search matches by their full path. */
	private static final class Section extends Controls.Header {
		Section(Category category) {
			super(category.tab().title + " / " + category.title);
		}
	}

	// ---- geometry, shared by drawing and clicks ---------------------------------------------------------------

	private int[] saveRect() {
		return new int[] {px + pw - 85, py + 9, 48, 20};
	}

	private int[] closeRect() {
		return new int[] {px + pw - 31, py + 9, 20, 20};
	}

	private int[] searchRect() {
		int w = Math.min(164, Math.max(72, pw - rail - 216));
		return new int[] {saveRect()[0] - 8 - w, py + 9, w, 20};
	}

	private int[] tabRect(Tab t) {
		int step = Math.min(28, (ph - 48) / Tab.values().length);
		return new int[] {px + 6, py + 41 + t.ordinal() * step, rail - 12, step - 2};
	}

	private int[] sectionRect(Category c) {
		int x = contentX;
		int available = pw - rail - 24;
		int total = 0;
		for (Category cat : tab.sections) total += font.width(cat.title) + 18;
		float scale = Math.min(1, (float) available / total);
		for (Category cat : tab.sections) {
			int w = (int) ((font.width(cat.title) + 18) * scale);
			if (cat == c) return new int[] {x, py + HEADER_H, w, TABS_H};
			x += w;
		}
		throw new IllegalArgumentException("Section outside selected tab");
	}

	private int[] resetTabRect() {
		return new int[] {contentX - 3, py + ph - FOOTER_H + 4, font.width("Reset tab") + 12, 18};
	}

	private int[] resetAllRect() {
		int[] r = resetTabRect();
		return new int[] {r[0] + r[2] + 3, r[1], font.width("Reset all") + 12, 18};
	}

	private int[] previewRect() {
		if (expanded) {
			int w = Math.min(pw - 20, 400);
			return new int[] {px + (pw - w) / 2, py + 8, w, ph - 16};
		}
		if (!showPreview) return new int[] {px + pw - 70, py + ph - FOOTER_H + 4, 58, 18};
		return new int[] {px + pw - previewW - 12, contentY, previewW, contentH};
	}

	private static boolean in(double mx, double my, int[] r) {
		return Controls.inside(mx, my, r[0], r[1], r[2], r[3]);
	}

	private void layout() {
		pw = Math.min(width - 20, 744);
		ph = Math.min(height - 20, 430);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		compact = pw < 564;
		rail = compact ? 38 : 108;
		showPreview = pw - rail >= 452 && ph >= 286;
		previewW = showPreview ? Math.clamp((pw - rail) / 3 + 9, 154, 216) : 0;
		contentX = px + rail + 12;
		contentY = py + HEADER_H + TABS_H + 10;
		contentW = pw - rail - 30 - (showPreview ? previewW + 10 : 0);
		contentH = ph - HEADER_H - TABS_H - 10 - FOOTER_H - 4;

		visible.clear();
		visible.addAll(buildContent());
		contentHeight = 0;
		for (Controls.Control c : visible) {
			c.x = contentX;
			c.w = contentW;
			contentHeight += c.height(this);
		}
		scroll = Math.clamp(scroll, 0, Math.max(0, contentHeight - contentH));
		int top = contentY - (int) scroll;
		for (Controls.Control c : visible) {
			c.y = top;
			top += c.height(this);
		}
	}

	private int thumbHeight() {
		return Math.max(16, contentH * contentH / Math.max(1, contentHeight));
	}

	private int thumbY() {
		return contentY + (int) (scroll * (contentH - thumbHeight()) / Math.max(1, contentHeight - contentH));
	}

	private void dragScroll(double y) {
		double fraction = (y - contentY - gripOffset) / Math.max(1, contentH - thumbHeight());
		scroll = Math.clamp(fraction, 0, 1) * Math.max(0, contentHeight - contentH);
	}

	private Category previewSection(int mx, int my) {
		if (search.text().isBlank()) return section;
		if (Controls.inside(mx, my, contentX, contentY, contentW, contentH)) {
			for (Controls.Control c : visible) {
				if (my >= c.y && my < c.y + c.height(this) && sectionOf.containsKey(c)) {
					searchPreview = sectionOf.get(c);
					return searchPreview;
				}
			}
		}
		Category first = null;
		for (Controls.Control c : visible) {
			if (c.y >= contentY + contentH) break;
			if (c.y + c.height(this) <= contentY) continue;
			Category candidate = sectionOf.get(c);
			if (candidate == searchPreview) return searchPreview;
			if (first == null) first = candidate;
		}
		searchPreview = first == null ? section : first;
		return searchPreview;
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
		int pmx = expanded || popup != null ? -1 : mx;
		int pmy = expanded || popup != null ? -1 : my;
		boolean searching = !search.text().isBlank();
		int main = Draw.lerpColor(Draw.PANEL_SOLID, 0xFF090B17, .50f);
		int side = Draw.lerpColor(main, 0xFF060813, .48f);
		for (int i = 3; i >= 1; i--) Draw.roundedRect(g, px - i, py - i + 2, pw + 2 * i, ph + 2 * i, RADIUS + i, 0x20000000);
		if (cfg().theme.custom) {
			var p = cfg().theme.palette();
			int top = Draw.withOpacity(Draw.lerpColor(p.top | 0xFF000000, 0xFF080A14, .43f), p.opacity);
			main = Draw.withOpacity(Draw.PANEL_SOLID, p.opacity);
			g.enableScissor(px, py, px + pw, py + RADIUS);
			Draw.roundedRect(g, px, py, pw, ph, RADIUS, top);
			g.disableScissor();
			g.fillGradient(px, py + RADIUS, px + pw, py + ph - RADIUS, top, main);
			g.enableScissor(px, py + ph - RADIUS, px + pw, py + ph);
			Draw.roundedRect(g, px, py, pw, ph, RADIUS, main);
			g.disableScissor();
		} else Draw.roundedRect(g, px, py, pw, ph, RADIUS, main);
		g.enableScissor(px, py, px + rail, py + ph);
		Draw.roundedRect(g, px, py, pw, ph, RADIUS, side);
		g.disableScissor();
		g.fill(px + rail, py + 1, px + rail + 1, py + ph - 1, 0x16FFFFFF);
		drawRail(g, pmx, pmy, searching, side);
		drawHeader(g, pmx, pmy, searching);
		Draw.roundedOutline(g, px, py, pw, ph, RADIUS, 0x30FFFFFF);

		// content: sections on rounded cards with thin dividers between rows, sliding in when the tab changes
		float slide = transition();
		g.enableScissor(contentX - 2, contentY, contentX + contentW + 2, contentY + contentH);
		g.pose().pushMatrix();
		g.pose().translate(transitionDirection * (1 - slide) * 16, 0);
		drawCards(g);
		Controls.Control pointed = null;
		for (Controls.Control c : visible) {
			if (c.y + c.height(this) < contentY || c.y > contentY + contentH) continue;
			boolean inside = Controls.inside(pmx, pmy, contentX, contentY, contentW, contentH);
			if (inside && c.focusable() && pmx < c.controlX() && pmy >= c.y && pmy < c.y + c.height(this)) pointed = c;
			c.render(this, g, inside ? pmx : -1, pmy, focus == c);
		}
		g.pose().popMatrix();
		if (slide < 1) g.fill(contentX - 2, contentY, contentX + contentW + 2, contentY + contentH, Draw.withOpacity(main, 1 - slide));
		if (scroll > 0) g.fillGradient(contentX - 2, contentY, contentX + contentW + 2, contentY + 10, main, main & 0x00FFFFFF);
		if (scroll < contentHeight - contentH) g.fillGradient(contentX - 2, contentY + contentH - 12, contentX + contentW + 2, contentY + contentH, main & 0x00FFFFFF, main);
		g.disableScissor();
		if (contentHeight > contentH) {
			boolean hover = draggingScroll || Controls.inside(pmx, pmy, contentX + contentW, contentY, 9, contentH);
			Draw.roundedRect(g, contentX + contentW + 4, thumbY(), 3, thumbHeight(), 1.5f,
				hover ? Controls.headingColor() : 0x55FFFFFF);
		}
		g.fill(px + rail + 1, py + ph - FOOTER_H, px + pw - 1, py + ph - FOOTER_H + 1, 0x14FFFFFF);
		if (!searching) {
			int[] r = resetTabRect();
			quietButton(g, r, "Reset tab", in(pmx, pmy, r) || focus == Fixed.RESET_TAB, false);
			ring(g, focus == Fixed.RESET_TAB, r[0], r[1], r[2], r[3]);
		}
		int[] ra = resetAllRect();
		quietButton(g, ra, "Reset all", in(pmx, pmy, ra) || focus == Fixed.RESET_ALL, true);
		ring(g, focus == Fixed.RESET_ALL, ra[0], ra[1], ra[2], ra[3]);
		int[] pr = previewRect();
		boolean over = in(pmx, pmy, pr) || focus == Fixed.PREVIEW;
		if (showPreview) {
			String hint = dirty ? "Unsaved changes" : "Right-click to reset a setting";
			g.text(font, hint, px + pw - font.width(hint) - 13, ra[1] + 5, dirty ? 0xFFFFCD86 : Draw.TEXT_DIM, false);
		}
		if (expanded) {
			g.nextStratum();
			g.fill(0, 0, width, height, 0xBB050711);
		}
		if (expanded || showPreview) {
			Previews.render(expanded ? expandedSection : previewSection(pmx, pmy), g, font, cfg(),
				pr[0], pr[1], pr[2], pr[3], time(), expanded, over);
		} else {
			Controls.button(g, font, pr[0], pr[1], pr[2], pr[3], "Preview", over, true);
		}
		ring(g, focus == Fixed.PREVIEW && !expanded, pr[0], pr[1], pr[2], pr[3]);

		if (pointed != hovered) {
			hovered = pointed;
			hoverStart = Util.getMillis();
		}
		if (hovered != null && Util.getMillis() - hoverStart > 450) drawHelp(g, hovered);
		if (popup != null) {
			g.nextStratum();
			popup.render(g, mx, my);
		}
	}

	private void drawHelp(GuiGraphicsExtractor g, Controls.Control row) {
		String help = row.help(font);
		if (help.isBlank()) return;
		int w = Math.min(214, Math.min(contentW, font.width(help) + 16));
		Component text = Component.literal(help);
		int h = font.split(text, w - 16).size() * font.lineHeight + 13;
		int y = row.y + row.height(this) + 2;
		if (y + h > height - 4) y = Math.max(4, row.y - h - 2);
		g.nextStratum();
		Draw.panel(g, contentX + 2, y, w, h, 5, 0xFF10111C, Controls.focusColor());
		g.textWithWordWrap(font, text, contentX + 10, y + 7, w - 16, Draw.TEXT, false);
	}

	private void drawRail(GuiGraphicsExtractor g, int mx, int my, boolean searching, int side) {
		logo(g, px + 11, py + 11);
		if (!compact) {
			g.text(font, "Sky Visuals", px + 34, py + 11, 0xFFFFFFFF, true);
			g.text(font, "v" + SkyVisualsClient.version(), px + 34, py + 22, Draw.TEXT_DIM, false);
		}
		int[] last = tabRect(Tab.SYSTEM);
		int artH = Math.min(87, py + ph - last[1] - last[3] - 6);
		if (!compact && artH >= 36) {
			int top = py + ph - artH - 1;
			ThemeLandscape.draw(g, ThemePalette.byName(cfg().theme.name), px + 1, top, rail - 1, artH);
			g.fillGradient(px + 1, top, px + rail, top + artH / 2, side, side & 0xFFFFFF);
			g.fillGradient(px + 1, top + artH / 2, px + rail, py + ph, 0, side);
		}
		for (Tab t : Tab.values()) {
			int[] r = tabRect(t);
			boolean selected = t == tab && !searching;
			boolean hover = in(mx, my, r);
			int cy = r[1] + r[3] / 2;
			if (selected || hover) Draw.roundedRect(g, r[0], r[1], r[2], r[3], 5,
				selected ? Draw.withOpacity(Draw.ACCENT_BRIGHT, .26f) : 0x10FFFFFF);
			if (selected) {
				int[] old = tabRect(previousTab);
				float marker = cy + (old[1] - r[1]) * (1 - transition());
				Draw.roundedRect(g, r[0], marker - 6, 2, 12, 1, Controls.headingColor());
			}
			String item = switch (t) {
				case INTERFACE -> "amethyst_shard";
				case HUD_CHAT -> "name_tag";
				case COMBAT -> "diamond_sword";
				case WORLD -> "ender_pearl";
				case SKYBLOCK -> "emerald";
				case COSMETICS -> "golden_helmet";
				case SYSTEM -> "redstone";
			};
			Previews.icon(g, item, r[0] + 6, cy - 7, 14, 0xFFFFFFFF);
			if (!compact) g.text(font, t.title, r[0] + 25, cy - 4, selected || hover ? 0xFFFFFFFF : 0xFFBCC0D2, false);
			else if (hover) g.setTooltipForNextFrame(font, Component.literal(t.title), mx, my);
			ring(g, focus == t, r[0], r[1], r[2], r[3]);
		}
	}

	private void drawHeader(GuiGraphicsExtractor g, int mx, int my, boolean searching) {
		int[] sr = searchRect();
		String title = searching ? "Search" : tab.title;
		int titleRoom = sr[0] - contentX - 6;
		float scale = Math.min(1.5f, (float) titleRoom / font.width(title));
		g.pose().pushMatrix();
		g.pose().translate(contentX, py + 19 - scale * 4);
		g.pose().scale(scale, scale);
		g.text(font, title, 0, 0, 0xFFFFFFFF, false);
		g.pose().popMatrix();

		boolean active = focus == Fixed.SEARCH;
		Draw.panel(g, sr[0], sr[1], sr[2], sr[3], 5, 0x52000000, active ? Controls.headingColor() : 0x26FFFFFF);
		int sx = sr[0] + 9, sy = sr[1] + 9;
		Draw.roundedOutline(g, sx - 3, sy - 3, 7, 7, 3.5f, Draw.TEXT_DIM);
		g.fill(sx + 3, sy + 3, sx + 5, sy + 5, Draw.TEXT_DIM);
		g.fill(sx + 5, sy + 5, sx + 6, sy + 6, Draw.TEXT_DIM);
		String query = search.text();
		if (query.isEmpty() && !active) {
			g.text(font, sr[2] >= 136 ? "Search settings" : "Search", sx + 10, sy - 3, Draw.TEXT_DIM, false);
			if (sr[2] >= 136) {
				Draw.roundedRect(g, sr[0] + sr[2] - 40, sy - 5, 35, 12, 3, 0x16FFFFFF);
				g.text(font, "Ctrl F", sr[0] + sr[2] - 36, sy - 3, Draw.TEXT_DIM, false);
			}
		} else {
			int room = sr[2] - 39;
			int start = 0;
			while (start < search.cursor() && font.width(query.substring(start, search.cursor())) > room) start++;
			String shown = font.plainSubstrByWidth(query.substring(start), room);
			g.text(font, shown, sx + 10, sy - 3, Draw.TEXT, false);
			if (active && (int) (time() * 2) % 2 == 0) {
				int cx = sx + 10 + font.width(query.substring(start, search.cursor()));
				g.fill(cx, sy - 4, cx + 1, sy + 6, Draw.TEXT);
			}
			if (!query.isEmpty()) g.text(font, "✕", sr[0] + sr[2] - 13, sy - 3, Draw.TEXT_DIM, false);
		}
		int[] save = saveRect();
		boolean saved = !dirty && Util.getMillis() - savedAt < 1400;
		Draw.panel(g, save[0], save[1], save[2], save[3], 5,
			in(mx, my, save) ? 0xFFFFFFFF : Controls.headingColor(), 0x33FFFFFF);
		String action = saved ? "Saved" : "Save";
		int tx = save[0] + (save[2] - font.width(action)) / 2;
		g.text(font, action, tx, py + 15, 0xFF171422, false);
		if (dirty) Draw.circle(g, tx - 5, py + 19, 2, 0xFF49264C);
		ring(g, focus == Fixed.SAVE, save[0], save[1], save[2], save[3]);
		int[] close = closeRect();
		boolean hover = in(mx, my, close);
		if (hover) Draw.roundedRect(g, close[0], close[1], 20, 20, 5, 0x40E5534B);
		g.text(font, "✕", close[0] + 7, py + 15, hover ? 0xFFFFFFFF : Draw.TEXT_DIM, false);
		ring(g, focus == Fixed.CLOSE, close[0], close[1], 20, 20);

		int rule = py + HEADER_H + TABS_H;
		g.fill(px + rail + 1, rule, px + pw - 1, rule + 1, 0x18FFFFFF);
		if (!searching && tab.sections.size() == 1) {
			g.text(font, font.plainSubstrByWidth(section.description, pw - rail - 24), contentX, rule - 15, Draw.TEXT_DIM, false);
		} else if (searching) {
			long count = visible.stream().filter(c -> c.setting != null).count();
			g.text(font, count + (count == 1 ? " match" : " matches") + " across all tabs", contentX, rule - 15, Draw.TEXT_DIM, false);
		} else {
			for (Category c : tab.sections) {
				int[] r = sectionRect(c);
				boolean selected = c == section;
				String name = font.plainSubstrByWidth(c.title, r[2] - 4);
				g.text(font, name, r[0] + (r[2] - font.width(name)) / 2, r[1] + 6,
					selected ? Controls.headingColor() : in(mx, my, r) ? Draw.TEXT : Draw.TEXT_DIM, false);
				if (selected) Draw.roundedRect(g, r[0] + 3, rule - 1, r[2] - 6, 2, 1, Controls.headingColor());
			}
		}
	}

	/** A rounded card behind each run of rows between headers and notes, with a thin line between rows. */
	private void drawCards(GuiGraphicsExtractor g) {
		int start = -1;
		for (int i = 0; i <= visible.size(); i++) {
			Controls.Control c = i < visible.size() ? visible.get(i) : null;
			boolean row = c != null && !(c instanceof Controls.Header) && !(c instanceof Controls.Note) && !(c instanceof Controls.Themes);
			if (row && start < 0) start = i;
			if (!row && start >= 0) {
				Controls.Control first = visible.get(start);
				Controls.Control last = visible.get(i - 1);
				int top = first.y;
				int bottom = last.y + last.height(this);
				Draw.roundedRect(g, contentX, top, contentW, bottom - top, 6, 0x0EFFFFFF);
				Draw.roundedOutline(g, contentX, top, contentW, bottom - top, 6, 0x1CFFFFFF);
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
		g.text(this.font, text, r[0] + (r[2] - this.font.width(text)) / 2, r[1] + 5, color, false);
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

	/** Search, the tabs, then the section rows and preview, then footer and header buttons. */
	private List<Object> focusOrder() {
		List<Object> order = new ArrayList<>();
		order.add(Fixed.SEARCH);
		order.addAll(List.of(Tab.values()));
		for (Controls.Control c : visible) if (c.focusable()) order.add(c);
		order.add(Fixed.PREVIEW);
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
			if (sectionOf.containsKey(c)) searchPreview = sectionOf.get(c);
			// keep it visible
			if (c.y < contentY + 8) scroll -= contentY + 8 - c.y;
			else if (c.y + c.height(this) > contentY + contentH - 8) scroll += c.y + c.height(this) - (contentY + contentH - 8);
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
		selectSection(t.sections.getFirst());
	}

	private float transition() {
		float duration = cfg().animations.menuSeconds;
		return duration <= 0 ? 1 : dev.skyvisuals.anim.Easing.outCubic((Util.getMillis() - tabChangedAt) / (duration * 1000));
	}

	private void selectSection(Category next) {
		previousTab = tab;
		transitionDirection = next.ordinal() < section.ordinal() ? -1 : 1;
		setFocus(next.tab());
		tabChangedAt = Util.getMillis();
		section = next;
		tab = next.tab();
		search.set("");
		scroll = 0;
		closePopup();
		layout();
	}

	private void expandPreview() {
		expandedSection = previewSection(-1, -1);
		setFocus(Fixed.PREVIEW);
		expanded = true;
	}

	private void activateFixed(Fixed f) {
		switch (f) {
			case SEARCH -> { }
			case PREVIEW -> expandPreview();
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
		if (expanded) { expanded = false; return true; }
		if (popup != null) {
			if (popup.mouseClicked(mx, my, button)) return true;
			if (popup.modal()) return true;
			closePopup();
			return true;
		}
		// header
		if (in(mx, my, saveRect())) { setFocus(Fixed.SAVE); save(); return true; }
		if (in(mx, my, closeRect())) { requestClose(); return true; }
		int[] sr = searchRect();
		if (in(mx, my, sr)) {
			setFocus(Fixed.SEARCH);
			if (mx >= sr[0] + sr[2] - 17 && !search.text().isEmpty()) { search.set(""); scroll = 0; }
			return true;
		}
		for (Tab t : Tab.values()) {
			if (in(mx, my, tabRect(t))) { selectTab(t); return true; }
		}
		if (search.text().isBlank() && tab.sections.size() > 1) {
			for (Category c : tab.sections) {
				if (in(mx, my, sectionRect(c))) { selectSection(c); return true; }
			}
		}
		if (in(mx, my, previewRect())) { expandPreview(); return true; }
		if (contentHeight > contentH && Controls.inside(mx, my, contentX + contentW, contentY, 9, contentH)) {
			draggingScroll = true;
			gripOffset = my >= thumbY() && my < thumbY() + thumbHeight() ? my - thumbY() : thumbHeight() / 2.0;
			dragScroll(my);
			return true;
		}
		// content
		if (Controls.inside(mx, my, contentX, contentY, contentW, contentH)) {
			for (Controls.Control c : visible) {
				if (my >= c.y && my < c.y + c.height(this)) {
					if (c.focusable() && focus != c) { blurFocus(); focus = c; }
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
		if (draggingScroll) { dragScroll(event.y()); return true; }
		if (popup != null) return popup.mouseDragged(event.x(), event.y());
		if (focus instanceof Controls.Control c) return c.mouseDragged(this, event.x(), event.y());
		return false;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		draggingScroll = false;
		if (popup != null) popup.mouseReleased();
		if (focus instanceof Controls.Control c) c.mouseReleased(this);
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (expanded) return true;
		if (popup != null) { popup.scroll(scrollY); return true; }
		if (Controls.inside(mx, my, contentX, contentY, contentW + 8, contentH)) {
			scroll = Math.max(0, Math.min(Math.max(0, contentHeight - contentH), scroll - scrollY * Controls.ROW));
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (expanded) {
			if (e.isEscape() || Controls.isActivate(e)) expanded = false;
			return true;
		}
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
		if (e.hasControlDown() && e.key() == GLFW.GLFW_KEY_TAB) {
			int i = tab.sections.indexOf(section);
			selectSection(tab.sections.get(Math.floorMod(i + (e.hasShiftDown() ? -1 : 1), tab.sections.size())));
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
				case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_DOWN -> {
					layout();
					for (Controls.Control row : visible) if (row.focusable()) { setFocus(row); break; }
				}
				default -> { return false; }
			}
			return true;
		}
		if (focus instanceof Tab t) {
			int n = Tab.values().length;
			switch (e.key()) {
				case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_UP -> { Tab x = Tab.values()[Math.floorMod(t.ordinal() - 1, n)]; selectTab(x); setFocus(x); }
				case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN -> { Tab x = Tab.values()[Math.floorMod(t.ordinal() + 1, n)]; selectTab(x); setFocus(x); }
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
		if (expanded) return true;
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
