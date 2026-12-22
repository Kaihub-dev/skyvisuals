package dev.skyvisuals.settings;

import dev.skyvisuals.config.FontPresets;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.view.Zoom;
import dev.skyvisuals.config.SkyVisualsConfig.HotbarStyle;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxMode;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxSettings;
import dev.skyvisuals.config.SkyVisualsConfig.StatStyle;
import dev.skyvisuals.config.ThemePalette;
import dev.skyvisuals.sky.SkyboxSelector;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;

/**
 * Declares every option shown in the settings screen. Pure Java: holds no Minecraft types, so validation and
 * reset logic are unit-tested. The skybox section edits either the global sky or one dimension override, chosen by
 * {@link #skyTarget()}.
 */
public final class SettingsRegistry {
	public static final String GLOBAL_SKY = "";
	public static final List<String> KNOWN_DIMENSIONS = List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");

	private final Path assetDir;
	private final List<Setting<?>> all = new ArrayList<>();
	private String skyTarget = GLOBAL_SKY;

	public SettingsRegistry(Path assetDir) {
		this.assetDir = assetDir;
		registerTheme();
		registerItemAnimation();
		registerAnimations();
		registerCombat();
		registerChat();
		registerHud();
		registerMainMenu();
		registerWorld();
		registerCamera();
		registerSkybox();
		registerMotionBlur();
		registerSkyBlock();
		registerSlayers();
		registerDungeons();
		registerCommands();
		registerCosmetics();
		registerPerformance();
		registerDiscord();
		registerNowPlaying();
		registerSlotLocking();
		registerUpdates();
	}

	private void registerDiscord() {
		Category c = Category.DISCORD;
		add(bool(c, "discord.enabled", "Discord Rich Presence")
			.desc("Shows on your Discord profile that you are playing with Sky Visuals. Talks only to the Discord app on this computer")
			.bind(cfg -> cfg.discord.enabled, (cfg, v) -> cfg.discord.enabled = v).build());
		java.util.function.Predicate<SkyVisualsConfig> on = cfg -> cfg.discord.enabled;
		add(bool(c, "discord.showLocation", "Show where you are").visibleIf(on)
			.desc("The SkyBlock area or dungeon floor on Hypixel. Other servers are never named")
			.bind(cfg -> cfg.discord.showLocation, (cfg, v) -> cfg.discord.showLocation = v).build());
		add(text(c, "discord.applicationId", "Discord application ID").visibleIf(on)
			.desc("The ID of the Discord application whose name and logo your profile shows")
			.bind(cfg -> cfg.discord.applicationId, (cfg, v) -> cfg.discord.applicationId = v.strip()).build());
	}

	private void registerSlotLocking() {
		Category c = Category.SLOT_LOCKING;
		add(bool(c, "slotLocks.enabled", "Slot locking and binding")
			.desc("Tap the lock key (L) over a slot to lock it. To bind, hold L and click a hotbar slot, then an inventory slot (or drag between them); shift-click either to swap. Hold L and click a bound slot to unbind")
			.bind(cfg -> cfg.slotLocks.enabled, (cfg, v) -> cfg.slotLocks.enabled = v).build());
	}

	private void registerNowPlaying() {
		Category c = Category.NOW_PLAYING;
		add(bool(c, "nowPlaying.enabled", "Show the playing song")
			.desc("A card with the song playing in the Spotify app on this computer. Picks Spotify up again by itself when you open it")
			.bind(cfg -> cfg.nowPlaying.enabled, (cfg, v) -> cfg.nowPlaying.enabled = v).build());
		java.util.function.Predicate<SkyVisualsConfig> on = cfg -> cfg.nowPlaying.enabled;
		add(bool(c, "nowPlaying.showWhenPaused", "Show while paused").visibleIf(on)
			.desc("Keep the card up, dimmed, while the music is paused. Off: hidden until it plays again")
			.bind(cfg -> cfg.nowPlaying.showWhenPaused, (cfg, v) -> cfg.nowPlaying.showWhenPaused = v).build());
		add(bool(c, "nowPlaying.popupOnly", "Only when the song changes").visibleIf(on)
			.desc("Slide the card in for a few seconds when a new song starts instead of showing it all the time")
			.bind(cfg -> cfg.nowPlaying.popupOnly, (cfg, v) -> cfg.nowPlaying.popupOnly = v).build());
		add(bool(c, "nowPlaying.showCover", "Show the song cover").visibleIf(on)
			.desc("The cover of the playing song in place of the green icon. On Linux and macOS it is fetched from Spotify's image server")
			.bind(cfg -> cfg.nowPlaying.showCover, (cfg, v) -> cfg.nowPlaying.showCover = v).build());
		add(bool(c, "nowPlaying.coverTint", "Card colour from the cover").visibleIf(on)
			.desc("Tint the card's border and time bar with the cover's main colour")
			.bind(cfg -> cfg.nowPlaying.coverTint, (cfg, v) -> cfg.nowPlaying.coverTint = v).build());
		add(num(c, "nowPlaying.scale", "Card size", 0.5F, 2, 0.05F).unit("x").visibleIf(on)
			.bind(cfg -> cfg.nowPlaying.scale, (cfg, v) -> cfg.nowPlaying.scale = v).build());
	}

	private void registerUpdates() {
		Category c = Category.ABOUT;
		add(bool(c, "updates.enabled", "Check for updates")
			.desc("At startup, look for a newer Sky Visuals at the update address")
			.bind(cfg -> cfg.updates.enabled, (cfg, v) -> cfg.updates.enabled = v).build());
		add(bool(c, "updates.autoInstall", "Install updates automatically")
			.desc("Downloaded updates are checked and installed when you close the game. Off: only a notice")
			.bind(cfg -> cfg.updates.autoInstall, (cfg, v) -> cfg.updates.autoInstall = v).build());
		add(text(c, "updates.manifestUrl", "Update address")
			.desc("https link to update.json. Empty uses the address built into this jar")
			.validator(v -> v == null || v.isBlank() || v.strip().startsWith("https://") ? null : "Must start with https://")
			.bind(cfg -> cfg.updates.manifestUrl, (cfg, v) -> cfg.updates.manifestUrl = v.strip()).build());
	}

	public List<Setting<?>> all() {
		return Collections.unmodifiableList(all);
	}

	public List<Setting<?>> inCategory(Category c) {
		return all.stream().filter(s -> s.category == c).toList();
	}

	/** Settings whose label, id or description contains the query, across all categories. */
	public List<Setting<?>> search(String query) {
		return all.stream().filter(s -> s.matches(query)).toList();
	}

	public Setting<?> byId(String id) {
		return all.stream().filter(s -> s.id.equals(id)).findFirst().orElse(null);
	}

	public void resetCategory(SkyVisualsConfig cfg, Category c) {
		if (c == Category.THEME) cfg.theme = new SkyVisualsConfig.Theme();
		if (c == Category.DUNGEONS) DungeonPresets.reset(cfg);
		if (c == Category.SKYBOX) {
			SkyVisualsConfig fresh = new SkyVisualsConfig();
			cfg.skybox = fresh.skybox;
			skyTarget = GLOBAL_SKY;
			return;
		}
		for (Setting<?> s : inCategory(c)) s.reset(cfg);
	}

	public void resetAll(SkyVisualsConfig cfg) {
		for (Category c : Category.values()) resetCategory(cfg, c);
	}

	public String skyTarget() {
		return skyTarget;
	}

	public void setSkyTarget(String dimensionId) {
		this.skyTarget = dimensionId == null ? GLOBAL_SKY : dimensionId;
	}

	public List<String> skyTargetOptions(SkyVisualsConfig cfg) {
		List<String> out = new ArrayList<>();
		out.add(GLOBAL_SKY);
		out.addAll(KNOWN_DIMENSIONS);
		for (String k : cfg.skybox.dimensionOverrides.keySet()) if (!out.contains(k)) out.add(k);
		return out;
	}

	/** Settings currently being edited: an existing override, else the global sky (shown as inherited values). */
	public SkyboxSettings skyView(SkyVisualsConfig cfg) {
		if (skyTarget.isEmpty()) return cfg.skybox;
		SkyboxSettings o = cfg.skybox.dimensionOverrides.get(skyTarget);
		return o != null ? o : cfg.skybox;
	}

	/** Settings to write to: creates the override (copied from the global sky) on first edit. */
	public SkyboxSettings skyEdit(SkyVisualsConfig cfg) {
		if (skyTarget.isEmpty()) return cfg.skybox;
		return cfg.skybox.dimensionOverrides.computeIfAbsent(skyTarget, k -> {
			SkyboxSettings s = new SkyboxSettings();
			s.copyFrom(cfg.skybox);
			s.enabled = true;
			return s;
		});
	}

	// ---- validation helpers (public for tests) --------------------------------------------------------------

	public String validateImageFile(String relative) {
		if (relative == null || relative.isBlank()) return "Path is empty";
		Path p = resolve(relative);
		if (p == null || !Files.isRegularFile(p)) return "File not found: " + (p == null ? relative : p);
		if (!relative.toLowerCase(Locale.ROOT).endsWith(".png")) return "Must be a .png file";
		return null;
	}

	public String validateFrameFolder(String relative) {
		if (relative == null || relative.isBlank()) return "Path is empty";
		Path p = resolve(relative);
		if (p == null || !Files.isDirectory(p)) return "Folder not found: " + (p == null ? relative : p);
		try (Stream<Path> files = Files.list(p)) {
			if (files.noneMatch(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))) {
				return "Folder has no .png frames";
			}
		} catch (IOException e) {
			return "Folder could not be read";
		}
		return null;
	}

	public static String validatePattern(String regex) {
		if (regex == null || regex.isEmpty()) return null;
		try {
			Pattern.compile(regex);
			return null;
		} catch (PatternSyntaxException e) {
			return "Invalid pattern: " + e.getDescription();
		}
	}

	private Path resolve(String relative) {
		try {
			return assetDir.resolve(relative.trim()).normalize();
		} catch (RuntimeException e) {
			return null;
		}
	}

	// ---- declarations -----------------------------------------------------------------------------------------

	private static Setting.BoolBuilder bool(Category c, String id, String label) {
		return new Setting.BoolBuilder().category(c).id(id).label(label);
	}

	private static Setting.NumBuilder num(Category c, String id, String label, float min, float max, float step) {
		return new Setting.NumBuilder().category(c).id(id).label(label).range(min, max, step);
	}

	private static Setting.ColorBuilder color(Category c, String id, String label) {
		return new Setting.ColorBuilder().category(c).id(id).label(label);
	}

	private static Setting.TextBuilder text(Category c, String id, String label) {
		return new Setting.TextBuilder().category(c).id(id).label(label);
	}

	private static <E extends Enum<E>> Setting.Choice enumChoice(Category c, String id, String label, Class<E> type,
			Function<SkyVisualsConfig, E> get, BiConsumer<SkyVisualsConfig, E> set, LiveEffect effect) {
		List<String> names = Arrays.stream(type.getEnumConstants()).map(Enum::name).toList();
		return new Setting.ChoiceBuilder().category(c).id(id).label(label).effect(effect)
			.options(() -> names)
			.display(SettingsRegistry::prettyEnum)
			.bind(cfg -> get.apply(cfg).name(), (cfg, v) -> set.accept(cfg, Enum.valueOf(type, v)))
			.build();
	}

	public static String prettyEnum(String name) {
		String[] parts = name.toLowerCase(Locale.ROOT).split("_");
		StringBuilder sb = new StringBuilder();
		for (String p : parts) {
			if (p.isEmpty()) continue;
			if (!sb.isEmpty()) sb.append(' ');
			sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
		}
		return sb.toString();
	}

	private <T extends Setting<?>> T add(T s) {
		all.add(s);
		return s;
	}

	private void registerItemAnimation() {
		Category c = Category.ITEM_ANIMATION;
		add(new Setting.ChoiceBuilder().category(c).id("itemAnimation.preset").label("Animation preset")
			.desc("One-click styles: Vanilla, Smooth, Old 1.7 (blockhit), Low Sword, Clean (minimal swing), Small Items. The values below stay editable")
			.options(SwingPresets::names).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.itemAnimation.preset, (cfg, v) -> SwingPresets.byName(v).applyTo(cfg)).build());
		add(num(c, "itemAnimation.itemScale", "Item scale", 0.2F, 3.0F, 0.05F).unit("x")
			.desc("Size of the held item in first person")
			.bind(cfg -> cfg.itemAnimation.itemScale, (cfg, v) -> cfg.itemAnimation.itemScale = v).build());
		add(num(c, "itemAnimation.itemOffsetX", "Offset X", -2.0F, 2.0F, 0.01F)
			.desc("Moves the held item sideways (mirrored for the left hand)")
			.bind(cfg -> cfg.itemAnimation.itemOffsetX, (cfg, v) -> cfg.itemAnimation.itemOffsetX = v).build());
		add(num(c, "itemAnimation.itemOffsetY", "Offset Y", -2.0F, 2.0F, 0.01F)
			.desc("Moves the held item up or down")
			.bind(cfg -> cfg.itemAnimation.itemOffsetY, (cfg, v) -> cfg.itemAnimation.itemOffsetY = v).build());
		add(num(c, "itemAnimation.itemOffsetZ", "Offset Z", -2.0F, 2.0F, 0.01F)
			.desc("Moves the held item toward or away from the camera")
			.bind(cfg -> cfg.itemAnimation.itemOffsetZ, (cfg, v) -> cfg.itemAnimation.itemOffsetZ = v).build());
		add(num(c, "itemAnimation.swingSpeedMultiplier", "Swing speed", 0.1F, 5.0F, 0.05F).unit("x")
			.desc("Visual speed of the swing animation only; attack speed is unchanged")
			.bind(cfg -> cfg.itemAnimation.swingSpeedMultiplier, (cfg, v) -> cfg.itemAnimation.swingSpeedMultiplier = v).build());
		add(bool(c, "itemAnimation.ignoreHaste", "Ignore haste")
			.desc("The swing animation ignores haste's visual speed-up; real mining speed is unchanged")
			.bind(cfg -> cfg.itemAnimation.ignoreHaste, (cfg, v) -> cfg.itemAnimation.ignoreHaste = v).build());
		add(num(c, "itemAnimation.equipSpeedMultiplier", "Equip speed", 0.1F, 5.0F, 0.05F).unit("x")
			.desc("Speed of the raise/lower animation when switching items")
			.bind(cfg -> cfg.itemAnimation.equipSpeedMultiplier, (cfg, v) -> cfg.itemAnimation.equipSpeedMultiplier = v).build());
		add(bool(c, "itemAnimation.bobbing", "Item bobbing")
			.desc("Hand and item bob while walking (needs the vanilla View Bobbing option on)")
			.bind(cfg -> cfg.itemAnimation.bobbing, (cfg, v) -> cfg.itemAnimation.bobbing = v).build());
		add(bool(c, "itemAnimation.sway", "Item sway")
			.desc("Hand lags behind when turning the camera")
			.bind(cfg -> cfg.itemAnimation.sway, (cfg, v) -> cfg.itemAnimation.sway = v).build());
		add(bool(c, "itemAnimation.minimalSwing", "Minimal swing")
			.desc("Clean swing: the item only tips forward in your hand instead of the whole arm swinging across the screen. Visual only")
			.bind(cfg -> cfg.itemAnimation.minimalSwing, (cfg, v) -> cfg.itemAnimation.minimalSwing = v).build());
		add(bool(c, "itemAnimation.blockhit", "1.7 blockhit look")
			.desc("Holding use with a sword shows the old block pose and swings play inside it. Visual only; nothing is blocked or sent")
			.bind(cfg -> cfg.itemAnimation.blockhit, (cfg, v) -> cfg.itemAnimation.blockhit = v).build());
		add(num(c, "itemAnimation.minimalSwingStrength", "Minimal swing strength", 0.1F, 2.0F, 0.05F).unit("x")
			.desc("How far the item tips with the minimal swing. Lower is flatter and calmer")
			.visibleIf(cfg -> cfg.itemAnimation.minimalSwing)
			.bind(cfg -> cfg.itemAnimation.minimalSwingStrength, (cfg, v) -> cfg.itemAnimation.minimalSwingStrength = v).build());
		add(bool(c, "itemAnimation.hideEmptyHand", "Hide empty hand")
			.desc("No hand is drawn when you hold nothing")
			.bind(cfg -> cfg.itemAnimation.hideEmptyHand, (cfg, v) -> cfg.itemAnimation.hideEmptyHand = v).build());
		add(bool(c, "itemAnimation.hideOffhand", "Hide off-hand item")
			.desc("The item in your left hand (shield, totem, map) is not drawn in first person")
			.bind(cfg -> cfg.itemAnimation.hideOffhand, (cfg, v) -> cfg.itemAnimation.hideOffhand = v).build());
		add(bool(c, "itemAnimation.noCooldownDip", "No attack-cooldown dip")
			.desc("The hand stays up after a hit instead of dipping while the attack cooldown recharges. The real cooldown is unchanged")
			.bind(cfg -> cfg.itemAnimation.noCooldownDip, (cfg, v) -> cfg.itemAnimation.noCooldownDip = v).build());
		add(bool(c, "itemAnimation.perItem", "Per-item animations")
			.desc("Swords, bows and tools get their own size, position and swing speed below; other items use the values above")
			.bind(cfg -> cfg.itemAnimation.perItem, (cfg, v) -> cfg.itemAnimation.perItem = v).build());
		profileSettings(c, "sword", "Sword", a -> a.sword);
		profileSettings(c, "bow", "Bow", a -> a.bow);
		profileSettings(c, "tool", "Tool", a -> a.tool);
	}

	private static SkyVisualsConfig.SpriteSlot spriteSlot(SkyVisualsConfig cfg, int index) {
		while (cfg.hud.sprites.size() <= index) cfg.hud.sprites.add(new SkyVisualsConfig.SpriteSlot());
		return cfg.hud.sprites.get(index);
	}

	private static String spriteFile(SkyVisualsConfig cfg, int index) {
		String f = spriteSlot(cfg, index).file;
		return f == null || f.isEmpty() ? dev.skyvisuals.hud.HudSprites.NONE : f;
	}

	/** Size, position and swing speed rows for one per-item profile, shown while per-item animations are on. */
	private void profileSettings(Category c, String key, String name,
			java.util.function.Function<SkyVisualsConfig.ItemAnimation, SkyVisualsConfig.ItemProfile> get) {
		java.util.function.Predicate<SkyVisualsConfig> on = cfg -> cfg.itemAnimation.perItem;
		String id = "itemAnimation." + key + ".";
		add(num(c, id + "scale", name + " scale", 0.2F, 3.0F, 0.05F).unit("x").desc("Size of the held " + name.toLowerCase() + " in first person")
			.visibleIf(on).bind(cfg -> get.apply(cfg.itemAnimation).scale, (cfg, v) -> get.apply(cfg.itemAnimation).scale = v).build());
		add(num(c, id + "x", name + " offset X", -2.0F, 2.0F, 0.01F).desc("Moves it sideways")
			.visibleIf(on).bind(cfg -> get.apply(cfg.itemAnimation).x, (cfg, v) -> get.apply(cfg.itemAnimation).x = v).build());
		add(num(c, id + "y", name + " offset Y", -2.0F, 2.0F, 0.01F).desc("Moves it up or down")
			.visibleIf(on).bind(cfg -> get.apply(cfg.itemAnimation).y, (cfg, v) -> get.apply(cfg.itemAnimation).y = v).build());
		add(num(c, id + "z", name + " offset Z", -2.0F, 2.0F, 0.01F).desc("Moves it toward or away from the camera")
			.visibleIf(on).bind(cfg -> get.apply(cfg.itemAnimation).z, (cfg, v) -> get.apply(cfg.itemAnimation).z = v).build());
		add(num(c, id + "swingSpeed", name + " swing speed", 0.1F, 5.0F, 0.05F).unit("x").desc("Visual swing speed only; attack speed is unchanged")
			.visibleIf(on).bind(cfg -> get.apply(cfg.itemAnimation).swingSpeed, (cfg, v) -> get.apply(cfg.itemAnimation).swingSpeed = v).build());
	}

	private void registerChat() {
		Category c = Category.CHAT;
		add(bool(c, "chat.backgroundEnabled", "Rounded background").effect(LiveEffect.NONE)
			.desc("Replace the per-line black background with one rounded panel")
			.bind(cfg -> cfg.chat.backgroundEnabled, (cfg, v) -> cfg.chat.backgroundEnabled = v).build());
		add(color(c, "chat.backgroundColor", "Background color")
			.visibleIf(cfg -> cfg.chat.backgroundEnabled)
			.bind(cfg -> cfg.chat.backgroundColor, (cfg, v) -> cfg.chat.backgroundColor = v).build());
		add(num(c, "chat.backgroundOpacity", "Background opacity", 0, 1, 0.01F)
			.visibleIf(cfg -> cfg.chat.backgroundEnabled)
			.bind(cfg -> cfg.chat.backgroundOpacity, (cfg, v) -> cfg.chat.backgroundOpacity = v).build());
		add(color(c, "chat.borderColor", "Border color")
			.visibleIf(cfg -> cfg.chat.backgroundEnabled)
			.bind(cfg -> cfg.chat.borderColor, (cfg, v) -> cfg.chat.borderColor = v).build());
		add(num(c, "chat.cornerRadius", "Corner radius", 0, 20, 1).decimals(0).unit(" px")
			.visibleIf(cfg -> cfg.chat.backgroundEnabled)
			.bind(cfg -> (float) cfg.chat.cornerRadius, (cfg, v) -> cfg.chat.cornerRadius = Math.round(v)).build());
		add(num(c, "chat.messageSpacing", "Message spacing", 0, 10, 1).decimals(0).unit(" px").effect(LiveEffect.CHAT_REFLOW)
			.bind(cfg -> (float) cfg.chat.messageSpacing, (cfg, v) -> cfg.chat.messageSpacing = Math.round(v)).build());
		add(new Setting.ChoiceBuilder().category(c).id("chat.fontFamily").label("Font").effect(LiveEffect.CHAT_REFLOW)
			.options(() -> FontPresets.NAMES).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.chat.fontFamily, (cfg, v) -> cfg.chat.fontFamily = v).build());
		add(text(c, "chat.customFontPath", "Custom font file").path().effect(LiveEffect.FONT_RELOAD)
			.desc("TTF file inside config/skyvisuals/ (used when Font is Custom)")
			.visibleIf(cfg -> FontPresets.CUSTOM.equals(cfg.chat.fontFamily) || FontPresets.CUSTOM.equals(cfg.hud.hudFontFamily))
			.validator(p -> FontPresets.describe(FontPresets.checkCustomFont(assetDir, p), assetDir, p))
			.bind(cfg -> cfg.chat.customFontPath, (cfg, v) -> cfg.chat.customFontPath = v).build());
		add(bool(c, "chat.textShadow", "Text shadow").effect(LiveEffect.CHAT_REFLOW)
			.bind(cfg -> cfg.chat.textShadow, (cfg, v) -> cfg.chat.textShadow = v).build());
		add(num(c, "chat.fadeOutSeconds", "Fade out after", 0.5F, 120, 0.5F).decimals(1).unit(" s")
			.desc("How long messages stay visible when chat is closed")
			.bind(cfg -> cfg.chat.fadeOutSeconds, (cfg, v) -> cfg.chat.fadeOutSeconds = v).build());
		add(num(c, "chat.chatWidth", "Width override", 0, 1000, 1).decimals(0).unit(" px").effect(LiveEffect.CHAT_REFLOW)
			.desc("0 uses the vanilla Chat Width option")
			.bind(cfg -> (float) cfg.chat.chatWidth, (cfg, v) -> cfg.chat.chatWidth = v < 40 ? 0 : Math.round(v)).build());
		add(num(c, "chat.chatHeight", "Height override", 0, 1000, 1).decimals(0).unit(" px").effect(LiveEffect.CHAT_REFLOW)
			.desc("0 uses the vanilla Chat Height options")
			.bind(cfg -> (float) cfg.chat.chatHeight, (cfg, v) -> cfg.chat.chatHeight = v < 20 ? 0 : Math.round(v)).build());
		add(bool(c, "chat.timestamps", "Timestamps").effect(LiveEffect.CHAT_REFLOW)
			.bind(cfg -> cfg.chat.timestamps, (cfg, v) -> cfg.chat.timestamps = v).build());
		add(bool(c, "chat.unlimitedHistory", "Unlimited history")
			.desc("Keep up to 20,000 messages instead of the vanilla 100")
			.bind(cfg -> cfg.chat.unlimitedHistory, (cfg, v) -> cfg.chat.unlimitedHistory = v).build());
		add(bool(c, "chat.roundedInput", "Rounded input field")
			.bind(cfg -> cfg.chat.roundedInput, (cfg, v) -> cfg.chat.roundedInput = v).build());
		add(bool(c, "chat.emotes", "Chat emotes")
			.desc("Shortcuts like o/, :shrug: or <3 in messages you send become the MVP++ emote text. Also in /pc, /gc, /ac and /msg")
			.bind(cfg -> cfg.chat.emotes, (cfg, v) -> cfg.chat.emotes = v).build());
		add(text(c, "chat.customEmotes", "Custom emotes").visibleIf(cfg -> cfg.chat.emotes)
			.desc("Your own, separated by ;  e.g.  :gg:=GG WP!; :fire:=♨")
			.bind(cfg -> cfg.chat.customEmotes, (cfg, v) -> cfg.chat.customEmotes = v).build());
		add(bool(c, "chat.copyOnRightClick", "Right-click to copy")
			.desc("With chat open, right-click a line to copy its text")
			.bind(cfg -> cfg.chat.copyOnRightClick, (cfg, v) -> cfg.chat.copyOnRightClick = v).build());
		add(bool(c, "chat.chatSearch", "Chat search (Ctrl+F)")
			.desc("With chat open, Ctrl+F turns the input into a search: only lines containing what you type are shown. Ctrl+F again or closing chat ends it")
			.bind(cfg -> cfg.chat.chatSearch, (cfg, v) -> cfg.chat.chatSearch = v).build());
		add(bool(c, "chat.nameMenu", "Click a name for a menu")
			.desc("With chat open, click or right-click a player's message: party invite, message, view profile (/sbpv pv with SkyBlock Profile Viewer, else /viewprofile), ignore, copy. Nothing is sent until you pick one")
			.bind(cfg -> cfg.chat.nameMenu, (cfg, v) -> cfg.chat.nameMenu = v).build());
		add(bool(c, "chat.collapseDuplicates", "Collapse duplicates")
			.desc("The same message again replaces the last one with a (x2), (x3) ... counter")
			.bind(cfg -> cfg.chat.collapseDuplicates, (cfg, v) -> cfg.chat.collapseDuplicates = v).build());
		add(bool(c, "chat.highlightKeywords", "Highlight keywords")
			.bind(cfg -> cfg.chat.highlightKeywords, (cfg, v) -> cfg.chat.highlightKeywords = v).build());
		java.util.function.Predicate<SkyVisualsConfig> hl = cfg -> cfg.chat.highlightKeywords;
		add(text(c, "chat.keywords", "Keywords").visibleIf(hl)
			.desc("Comma-separated, not case-sensitive. {name} is your own name")
			.bind(cfg -> cfg.chat.keywords, (cfg, v) -> cfg.chat.keywords = v).build());
		add(color(c, "chat.highlightColor", "Highlight color").visibleIf(hl)
			.bind(cfg -> cfg.chat.highlightColor, (cfg, v) -> cfg.chat.highlightColor = v).build());
		add(bool(c, "chat.highlightSound", "Highlight sound").visibleIf(hl)
			.desc("A short ping when a keyword appears (not for your own messages)")
			.bind(cfg -> cfg.chat.highlightSound, (cfg, v) -> cfg.chat.highlightSound = v).build());
		add(bool(c, "chat.imagePreviews", "Image link previews")
			.desc("Hover an https image link with chat open to see it. Downloads the image from that site (the site sees your IP)")
			.bind(cfg -> cfg.chat.imagePreviews, (cfg, v) -> cfg.chat.imagePreviews = v).build());
		add(bool(c, "chat.filterAfk", "Hide \"You are now AFK\"")
			.bind(cfg -> cfg.chat.filterAfk, (cfg, v) -> cfg.chat.filterAfk = v).build());
		add(bool(c, "chat.filterLobbyJoins", "Hide lobby join messages")
			.desc("\"[MVP+] Name joined the lobby!\" and similar")
			.bind(cfg -> cfg.chat.filterLobbyJoins, (cfg, v) -> cfg.chat.filterLobbyJoins = v).build());
		add(bool(c, "chat.filterAbilityCooldown", "Hide ability cooldown")
			.desc("\"This ability is on cooldown for 1s.\"")
			.bind(cfg -> cfg.chat.filterAbilityCooldown, (cfg, v) -> cfg.chat.filterAbilityCooldown = v).build());
		add(bool(c, "chat.filterAbilityDamage", "Hide ability damage")
			.desc("\"Your Implosion hit 3 enemies for 1,234,567 damage.\" (Hyperion and other abilities)")
			.bind(cfg -> cfg.chat.filterAbilityDamage, (cfg, v) -> cfg.chat.filterAbilityDamage = v).build());
		add(bool(c, "chat.filterBlocksInWay", "Hide \"blocks in the way\"")
			.bind(cfg -> cfg.chat.filterBlocksInWay, (cfg, v) -> cfg.chat.filterBlocksInWay = v).build());
		add(text(c, "chat.customFilter", "Custom filter")
			.desc("Regex; matching lines are hidden. Empty = off")
			.validator(SettingsRegistry::validatePattern)
			.bind(cfg -> cfg.chat.customFilter, (cfg, v) -> cfg.chat.customFilter = v).build());
		add(bool(c, "chat.tabsEnabled", "Chat tabs").effect(LiveEffect.CHAT_REFLOW)
			.desc("All / Messages / Party / Public / Guild tabs while chat is open (client-side filter only)")
			.bind(cfg -> cfg.chat.tabsEnabled, (cfg, v) -> cfg.chat.tabsEnabled = v).build());
		add(bool(c, "chat.tabsSendToChannel", "Write to the tab's chat").visibleIf(cfg -> cfg.chat.tabsEnabled)
			.desc("What you type in the Party tab goes to party chat (/pc), Guild to /gc, Messages to the last private conversation (/msg, else /r). All and Public send normally; commands are never changed")
			.bind(cfg -> cfg.chat.tabsSendToChannel, (cfg, v) -> cfg.chat.tabsSendToChannel = v).build());
		add(color(c, "chat.accentColor", "Accent color")
			.bind(cfg -> cfg.chat.accentColor, (cfg, v) -> cfg.chat.accentColor = v).build());
		add(text(c, "chat.messagesPattern", "Messages tab pattern").effect(LiveEffect.CHAT_REFLOW)
			.desc("Regex matched against the plain message text").visibleIf(cfg -> cfg.chat.tabsEnabled)
			.validator(SettingsRegistry::validatePattern)
			.bind(cfg -> cfg.chat.messagesPattern, (cfg, v) -> cfg.chat.messagesPattern = v).build());
		add(text(c, "chat.partyPattern", "Party tab pattern").effect(LiveEffect.CHAT_REFLOW)
			.visibleIf(cfg -> cfg.chat.tabsEnabled).validator(SettingsRegistry::validatePattern)
			.bind(cfg -> cfg.chat.partyPattern, (cfg, v) -> cfg.chat.partyPattern = v).build());
		add(text(c, "chat.guildPattern", "Guild tab pattern").effect(LiveEffect.CHAT_REFLOW)
			.visibleIf(cfg -> cfg.chat.tabsEnabled).validator(SettingsRegistry::validatePattern)
			.bind(cfg -> cfg.chat.guildPattern, (cfg, v) -> cfg.chat.guildPattern = v).build());
	}

	private void registerHud() {
		Category c = Category.HUD;
		add(enumChoice(c, "hud.hotbarStyle", "Hotbar style", HotbarStyle.class,
			cfg -> cfg.hud.hotbarStyle, (cfg, v) -> cfg.hud.hotbarStyle = v, LiveEffect.NONE));
		java.util.function.Predicate<SkyVisualsConfig> custom = cfg -> cfg.hud.hotbarStyle != HotbarStyle.VANILLA;
		add(num(c, "hud.hotbarScale", "Hotbar scale", 0.5F, 2.0F, 0.05F).unit("x").visibleIf(custom)
			.bind(cfg -> cfg.hud.hotbarScale, (cfg, v) -> cfg.hud.hotbarScale = v).build());
		add(num(c, "hud.hotbarOpacity", "Hotbar opacity", 0, 1, 0.01F).visibleIf(custom)
			.bind(cfg -> cfg.hud.hotbarOpacity, (cfg, v) -> cfg.hud.hotbarOpacity = v).build());
		add(num(c, "hud.hotbarOffsetX", "Hotbar offset X", -500, 500, 1).decimals(0).visibleIf(custom)
			.bind(cfg -> (float) cfg.hud.hotbarOffsetX, (cfg, v) -> cfg.hud.hotbarOffsetX = Math.round(v)).build());
		add(num(c, "hud.hotbarOffsetY", "Hotbar offset Y", -500, 500, 1).decimals(0).visibleIf(custom)
			.bind(cfg -> (float) cfg.hud.hotbarOffsetY, (cfg, v) -> cfg.hud.hotbarOffsetY = Math.round(v)).build());
		add(color(c, "hud.hotbarBackgroundColor", "Hotbar background").visibleIf(custom)
			.bind(cfg -> cfg.hud.hotbarBackgroundColor, (cfg, v) -> cfg.hud.hotbarBackgroundColor = v).build());
		add(color(c, "hud.selectedSlotColor", "Selected slot color").visibleIf(custom)
			.bind(cfg -> cfg.hud.selectedSlotColor, (cfg, v) -> cfg.hud.selectedSlotColor = v).build());
		add(color(c, "hud.borderColor", "Border color").visibleIf(custom)
			.bind(cfg -> cfg.hud.borderColor, (cfg, v) -> cfg.hud.borderColor = v).build());
		add(num(c, "hud.selectedSlotScale", "Selected slot scale", 0.8F, 1.5F, 0.05F).unit("x").visibleIf(custom)
			.bind(cfg -> cfg.hud.selectedSlotScale, (cfg, v) -> cfg.hud.selectedSlotScale = v).build());
		add(num(c, "hud.cornerRadius", "Corner radius", 0, 12, 1).decimals(0).unit(" px")
			.bind(cfg -> (float) cfg.hud.cornerRadius, (cfg, v) -> cfg.hud.cornerRadius = Math.round(v)).build());
		add(bool(c, "hud.showSlotNumbers", "Slot numbers").visibleIf(custom)
			.bind(cfg -> cfg.hud.showSlotNumbers, (cfg, v) -> cfg.hud.showSlotNumbers = v).build());
		add(enumChoice(c, "hud.healthStyle", "Health style", StatStyle.class,
			cfg -> cfg.hud.healthStyle, (cfg, v) -> cfg.hud.healthStyle = v, LiveEffect.NONE));
		add(enumChoice(c, "hud.hungerStyle", "Hunger style", StatStyle.class,
			cfg -> cfg.hud.hungerStyle, (cfg, v) -> cfg.hud.hungerStyle = v, LiveEffect.NONE));
		add(bool(c, "visuals.perfGraph", "FPS and ping graph")
			.desc("A small line graph of the last few seconds of FPS and ping (move it in the HUD editor)")
			.bind(cfg -> cfg.visuals.perfGraph, (cfg, v) -> cfg.visuals.perfGraph = v).build());
		add(bool(c, "hud.notifications", "Notification centre")
			.desc("Toasts for your name in party / guild chat, sold auctions, !dt and dragons; hold the Notifications key (Controls) for the last 20")
			.bind(cfg -> cfg.hud.notifications, (cfg, v) -> cfg.hud.notifications = v).build());
		add(bool(c, "hud.friendToasts", "Friend online toasts").visibleIf(cfg -> cfg.hud.notifications)
			.desc("\"Friend > Name joined.\" and \"left.\" become toasts")
			.bind(cfg -> cfg.hud.friendToasts, (cfg, v) -> cfg.hud.friendToasts = v).build());
		add(bool(c, "hud.compactScoreboard", "Compact scoreboard")
			.desc("The sidebar without blank filler lines, the date / server line and the website line, in a rounded panel")
			.bind(cfg -> cfg.hud.compactScoreboard, (cfg, v) -> cfg.hud.compactScoreboard = v).build());
		add(bool(c, "hud.cleanTabList", "Clean tab list")
			.desc("Rounded panel, tidy columns, ping bars and class badges in dungeons")
			.bind(cfg -> cfg.hud.cleanTabList, (cfg, v) -> cfg.hud.cleanTabList = v).build());
		add(bool(c, "hud.betterNametags", "Better name tags")
			.desc("Player name tags in their tab list (rank) colours with a ping dot")
			.bind(cfg -> cfg.hud.betterNametags, (cfg, v) -> cfg.hud.betterNametags = v).build());
		add(bool(c, "hud.themedTitles", "Themed titles")
			.desc("Titles and subtitles on a rounded panel in the theme colors")
			.bind(cfg -> cfg.hud.themedTitles, (cfg, v) -> cfg.hud.themedTitles = v).build());
		add(bool(c, "hud.themedActionBar", "Themed action bar")
			.desc("The action bar line (SkyBlock health, defense, mana) on a rounded pill")
			.bind(cfg -> cfg.hud.themedActionBar, (cfg, v) -> cfg.hud.themedActionBar = v).build());
		add(num(c, "hud.inventoryScale", "Inventory size", 0, 6, 1).decimals(0)
			.desc("GUI scale for inventories and chests only, like the vanilla GUI Scale option. 0 = same as the game")
			.bind(cfg -> (float) cfg.hud.inventoryScale, (cfg, v) -> cfg.hud.inventoryScale = Math.round(v)).build());
		add(bool(c, "hud.caseoh", "CaseOh")
			.desc("The dancing CaseOh on your HUD. Move him in Edit layout")
			.bind(cfg -> cfg.hud.caseoh, (cfg, v) -> cfg.hud.caseoh = v).build());
		java.util.function.Predicate<SkyVisualsConfig> caseoh = cfg -> cfg.hud.caseoh;
		add(num(c, "hud.caseohScale", "CaseOh size", 0.25F, 4, 0.05F).unit("x").visibleIf(caseoh)
			.bind(cfg -> cfg.hud.caseohScale, (cfg, v) -> cfg.hud.caseohScale = v).build());
		add(num(c, "hud.caseohFps", "CaseOh speed", 1, 60, 1).decimals(0).unit(" fps").visibleIf(caseoh)
			.bind(cfg -> cfg.hud.caseohFps, (cfg, v) -> cfg.hud.caseohFps = v).build());
		for (int i = 0; i < dev.skyvisuals.hud.HudSprites.SLOTS; i++) {
			int slot = i;
			String n = "Sprite " + (i + 1);
			add(new Setting.ChoiceBuilder().category(c).id("hud.sprite" + (i + 1) + ".file").label(n)
				.desc("A .gif or a folder of .png frames from config/skyvisuals/sprites. Move it in Edit layout")
				.options(dev.skyvisuals.hud.HudSprites::choices)
				.bind(cfg -> spriteFile(cfg, slot), (cfg, v) -> spriteSlot(cfg, slot).file = dev.skyvisuals.hud.HudSprites.NONE.equals(v) ? "" : v).build());
			java.util.function.Predicate<SkyVisualsConfig> on = cfg -> !spriteFile(cfg, slot).equals(dev.skyvisuals.hud.HudSprites.NONE);
			add(num(c, "hud.sprite" + (i + 1) + ".scale", n + " size", 0.25F, 4, 0.05F).unit("x").visibleIf(on)
				.bind(cfg -> spriteSlot(cfg, slot).scale, (cfg, v) -> spriteSlot(cfg, slot).scale = v).build());
			add(num(c, "hud.sprite" + (i + 1) + ".speed", n + " speed", 0.1F, 4, 0.05F).unit("x").visibleIf(on)
				.bind(cfg -> spriteSlot(cfg, slot).speed, (cfg, v) -> spriteSlot(cfg, slot).speed = v).build());
		}
		add(bool(c, "hud.rarityBackgrounds", "Rarity backgrounds")
			.desc("Soft glow behind items in inventories, colored by the SkyBlock rarity in their lore")
			.bind(cfg -> cfg.hud.rarityBackgrounds, (cfg, v) -> cfg.hud.rarityBackgrounds = v).build());
		java.util.function.Predicate<SkyVisualsConfig> rar = cfg -> cfg.hud.rarityBackgrounds;
		add(bool(c, "hud.rarityInHotbar", "Rarity in hotbar").visibleIf(rar)
			.bind(cfg -> cfg.hud.rarityInHotbar, (cfg, v) -> cfg.hud.rarityInHotbar = v).build());
		add(bool(c, "hud.rarityIncludeCommon", "Glow for Common items").visibleIf(rar)
			.bind(cfg -> cfg.hud.rarityIncludeCommon, (cfg, v) -> cfg.hud.rarityIncludeCommon = v).build());
		add(num(c, "hud.rarityOpacity", "Glow strength", 0.05F, 1, 0.05F).visibleIf(rar)
			.bind(cfg -> cfg.hud.rarityOpacity, (cfg, v) -> cfg.hud.rarityOpacity = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("hud.hudFontFamily").label("HUD font")
			.options(() -> FontPresets.NAMES).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.hud.hudFontFamily, (cfg, v) -> cfg.hud.hudFontFamily = v).build());
	}

	private void registerSkybox() {
		Category c = Category.SKYBOX;
		add(new Setting.ChoiceBuilder().category(c).id("skybox.target").label("Editing sky for")
			.desc("Global sky, or an override for one dimension")
			.options(() -> {
				List<String> opts = new ArrayList<>(List.of(GLOBAL_SKY));
				opts.addAll(KNOWN_DIMENSIONS);
				return opts;
			})
			.display(v -> v.isEmpty() ? "All dimensions" : v)
			.defaultValue(() -> GLOBAL_SKY)
			.bind(cfg -> skyTarget, (cfg, v) -> skyTarget = v).build());
		add(bool(c, "skybox.enabled", "Enable custom skybox").effect(LiveEffect.SKY_RELOAD)
			.visibleIf(cfg -> skyTarget.isEmpty())
			.bind(cfg -> cfg.skybox.enabled, (cfg, v) -> cfg.skybox.enabled = v).build());
		add(bool(c, "skybox.override", "Override this dimension").effect(LiveEffect.SKY_RELOAD)
			.desc("Off: this dimension uses the global sky settings")
			.visibleIf(cfg -> !skyTarget.isEmpty())
			.defaultValue(() -> false)
			.bind(cfg -> cfg.skybox.dimensionOverrides.containsKey(skyTarget), (cfg, v) -> {
				if (skyTarget.isEmpty()) return;
				if (v) skyEdit(cfg);
				else cfg.skybox.dimensionOverrides.remove(skyTarget);
			}).build());
		java.util.function.Predicate<SkyVisualsConfig> editable = cfg -> skyTarget.isEmpty() || cfg.skybox.dimensionOverrides.containsKey(skyTarget);
		add(bool(c, "skybox.overrideEnabled", "Custom sky in this dimension").effect(LiveEffect.SKY_RELOAD)
			.desc("Off keeps the vanilla sky in this dimension")
			.visibleIf(cfg -> !skyTarget.isEmpty() && cfg.skybox.dimensionOverrides.containsKey(skyTarget))
			.defaultValue(() -> true)
			.bind(cfg -> skyTarget.isEmpty() || skyView(cfg).enabled, (cfg, v) -> {
				if (!skyTarget.isEmpty()) skyEdit(cfg).enabled = v;
			}).build());
		add(new Setting.ChoiceBuilder().category(c).id("skybox.mode").label("Mode").effect(LiveEffect.SKY_RELOAD)
			.options(() -> Arrays.stream(SkyboxMode.values()).map(Enum::name).toList())
			.display(SettingsRegistry::prettyEnum).visibleIf(editable)
			.defaultValue(() -> SkyboxMode.PRESET.name())
			.bind(cfg -> skyView(cfg).mode.name(), (cfg, v) -> skyEdit(cfg).mode = SkyboxMode.valueOf(v)).build());
		SkyboxSettings d = new SkyboxSettings();
		add(new Setting.ChoiceBuilder().category(c).id("skybox.preset").label("Preset").effect(LiveEffect.SKY_RELOAD)
			.desc("Built-in generated skies")
			.options(() -> Arrays.stream(SkyVisualsConfig.SkyPreset.values()).map(Enum::name).toList())
			.display(SettingsRegistry::prettyEnum)
			.visibleIf(cfg -> editable.test(cfg) && skyView(cfg).mode == SkyboxMode.PRESET)
			.defaultValue(() -> SkyVisualsConfig.SkyPreset.SUNSET_CLOUDS.name())
			.bind(cfg -> skyView(cfg).preset.name(), (cfg, v) -> skyEdit(cfg).preset = SkyVisualsConfig.SkyPreset.valueOf(v)).build());
		add(new Setting.ChoiceBuilder().category(c).id("skybox.imageLayout").label("Image layout").effect(LiveEffect.SKY_RELOAD)
			.desc("Auto: a 3:2 image is a resource-pack sky (bottom, top, south / west, north, east), a 2:1 image a 360° panorama")
			.options(() -> Arrays.stream(SkyVisualsConfig.ImageLayout.values()).map(Enum::name).toList())
			.display(v -> switch (v) { case "GRID_3X2" -> "Resource pack 3x2"; case "PANORAMA" -> "Panorama 2:1"; default -> "Auto"; })
			.visibleIf(cfg -> editable.test(cfg) && skyView(cfg).mode != SkyboxMode.PRESET)
			.defaultValue(() -> SkyVisualsConfig.ImageLayout.AUTO.name())
			.bind(cfg -> skyView(cfg).imageLayout.name(), (cfg, v) -> skyEdit(cfg).imageLayout = SkyVisualsConfig.ImageLayout.valueOf(v)).build());
		java.util.function.Predicate<SkyVisualsConfig> presetMode = cfg -> editable.test(cfg) && skyView(cfg).mode == SkyboxMode.PRESET;
		add(bool(c, "skybox.dayNightTransition", "Fade to night sky").visibleIf(presetMode)
			.desc("The preset fades into the night preset at sunset and back at sunrise (Overworld)")
			.defaultValue(() -> d.dayNightTransition)
			.bind(cfg -> skyView(cfg).dayNightTransition, (cfg, v) -> skyEdit(cfg).dayNightTransition = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("skybox.nightPreset").label("Night preset")
			.options(() -> Arrays.stream(SkyVisualsConfig.SkyPreset.values()).map(Enum::name).toList())
			.display(SettingsRegistry::prettyEnum)
			.visibleIf(cfg -> presetMode.test(cfg) && skyView(cfg).dayNightTransition)
			.defaultValue(() -> SkyVisualsConfig.SkyPreset.NIGHT_STARFIELD.name())
			.bind(cfg -> skyView(cfg).nightPreset.name(), (cfg, v) -> skyEdit(cfg).nightPreset = SkyVisualsConfig.SkyPreset.valueOf(v)).build());
		add(text(c, "skybox.staticImagePath", "Panorama image").path().effect(LiveEffect.SKY_RELOAD)
			.desc("PNG inside config/skyvisuals/: a 3:2 resource-pack sky or a 2:1 panorama")
			.visibleIf(cfg -> editable.test(cfg) && SkyboxSelector.needsStatic(skyView(cfg).mode))
			.validator(this::validateImageFile).defaultValue(() -> d.staticImagePath)
			.bind(cfg -> skyView(cfg).staticImagePath, (cfg, v) -> skyEdit(cfg).staticImagePath = v).build());
		add(text(c, "skybox.frameFolderPath", "Frame folder").path().effect(LiveEffect.SKY_RELOAD)
			.desc("Folder of numbered PNG frames inside config/skyvisuals/")
			.visibleIf(cfg -> editable.test(cfg) && skyView(cfg).mode == SkyboxMode.FRAME_SEQUENCE)
			.validator(this::validateFrameFolder).defaultValue(() -> d.frameFolderPath)
			.bind(cfg -> skyView(cfg).frameFolderPath, (cfg, v) -> skyEdit(cfg).frameFolderPath = v).build());
		add(num(c, "skybox.frameRate", "Frame rate", 0.1F, 120, 0.1F).decimals(1).unit(" fps")
			.visibleIf(cfg -> editable.test(cfg) && skyView(cfg).mode == SkyboxMode.FRAME_SEQUENCE)
			.defaultValue(() -> d.frameRate)
			.bind(cfg -> skyView(cfg).frameRate, (cfg, v) -> skyEdit(cfg).frameRate = v).build());
		java.util.function.Predicate<SkyVisualsConfig> moving = cfg -> editable.test(cfg) && skyView(cfg).mode != SkyboxMode.DAY_NIGHT_BLEND;
		add(num(c, "skybox.scrollSpeedX", "Scroll speed X", -2, 2, 0.001F).decimals(3)
			.desc("Texture widths per second").visibleIf(moving).defaultValue(() -> d.scrollSpeedX)
			.bind(cfg -> skyView(cfg).scrollSpeedX, (cfg, v) -> skyEdit(cfg).scrollSpeedX = v).build());
		add(num(c, "skybox.scrollSpeedY", "Scroll speed Y", -2, 2, 0.001F).decimals(3)
			.visibleIf(moving).defaultValue(() -> d.scrollSpeedY)
			.bind(cfg -> skyView(cfg).scrollSpeedY, (cfg, v) -> skyEdit(cfg).scrollSpeedY = v).build());
		add(num(c, "skybox.rotationSpeed", "Rotation speed", -90, 90, 0.1F).decimals(1).unit(" °/s")
			.visibleIf(moving).defaultValue(() -> d.rotationSpeed)
			.bind(cfg -> skyView(cfg).rotationSpeed, (cfg, v) -> skyEdit(cfg).rotationSpeed = v).build());
		add(text(c, "skybox.dayImagePath", "Day image").path().effect(LiveEffect.SKY_RELOAD)
			.visibleIf(cfg -> editable.test(cfg) && skyView(cfg).mode == SkyboxMode.DAY_NIGHT_BLEND)
			.validator(this::validateImageFile).defaultValue(() -> d.dayImagePath)
			.bind(cfg -> skyView(cfg).dayImagePath, (cfg, v) -> skyEdit(cfg).dayImagePath = v).build());
		add(text(c, "skybox.nightImagePath", "Night image").path().effect(LiveEffect.SKY_RELOAD)
			.visibleIf(cfg -> editable.test(cfg) && skyView(cfg).mode == SkyboxMode.DAY_NIGHT_BLEND)
			.validator(this::validateImageFile).defaultValue(() -> d.nightImagePath)
			.bind(cfg -> skyView(cfg).nightImagePath, (cfg, v) -> skyEdit(cfg).nightImagePath = v).build());
		add(num(c, "skybox.brightness", "Brightness", 0, 2, 0.01F).visibleIf(editable).defaultValue(() -> d.brightness)
			.bind(cfg -> skyView(cfg).brightness, (cfg, v) -> skyEdit(cfg).brightness = v).build());
		add(color(c, "skybox.tint", "Tint").visibleIf(editable).defaultValue(() -> d.tint)
			.bind(cfg -> skyView(cfg).tint, (cfg, v) -> skyEdit(cfg).tint = v).build());
		add(bool(c, "skybox.drawSunMoonStars", "Draw sun, moon and stars").visibleIf(editable)
			.defaultValue(() -> d.drawSunMoonStars)
			.bind(cfg -> skyView(cfg).drawSunMoonStars, (cfg, v) -> skyEdit(cfg).drawSunMoonStars = v).build());
		add(num(c, "skybox.maxFrameMemoryMb", "Frame memory cap", 16, 2048, 16).decimals(0).unit(" MiB")
			.effect(LiveEffect.SKY_RELOAD).visibleIf(cfg -> skyTarget.isEmpty())
			.bind(cfg -> (float) cfg.skybox.maxFrameMemoryMb, (cfg, v) -> cfg.skybox.maxFrameMemoryMb = Math.round(v)).build());
	}

	private void registerMotionBlur() {
		Category c = Category.MOTION_BLUR;
		add(bool(c, "motionBlur.enabled", "Enable motion blur")
			.bind(cfg -> cfg.motionBlur.enabled, (cfg, v) -> cfg.motionBlur.enabled = v).build());
		add(num(c, "motionBlur.strength", "Strength", 0, 1, 0.01F)
			.bind(cfg -> cfg.motionBlur.strength, (cfg, v) -> cfg.motionBlur.strength = v).build());
		add(num(c, "motionBlur.samples", "Samples", 2, 16, 1).decimals(0)
			.desc("Length of the trail: how many past frames effectively contribute")
			.bind(cfg -> (float) cfg.motionBlur.samples, (cfg, v) -> cfg.motionBlur.samples = Math.round(v)).build());
	}

	private void registerCombat() {
		Category c = Category.COMBAT;
		add(new Setting.ChoiceBuilder().category(c).id("combat.hitSound").label("Hit sound")
			.desc("Extra sound when you hit something, only you hear it").options(dev.skyvisuals.combat.CustomSounds::names)
			.display(SettingsRegistry::prettyEnum).bind(cfg -> cfg.combat.hitSound, (cfg, v) -> {
				cfg.combat.hitSound = v;
				dev.skyvisuals.combat.CustomSounds.play(v);
			}).build());
		add(bool(c, "combat.replaceHitSound", "Replace vanilla hit sounds")
			.desc("Mutes the normal attack sounds while a hit sound is chosen").visibleIf(cfg -> !"NONE".equals(cfg.combat.hitSound))
			.bind(cfg -> cfg.combat.replaceHitSound, (cfg, v) -> cfg.combat.replaceHitSound = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("combat.killSound").label("Kill sound")
			.desc("Sound when a mob you hit dies. Rune styles are modelled on the SkyBlock kill runes (Blood, Snow, Lightning, Music ...)")
			.options(dev.skyvisuals.combat.CustomSounds::killNames).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.combat.killSound, (cfg, v) -> {
				cfg.combat.killSound = v;
				dev.skyvisuals.combat.CustomSounds.playKill(v);
			}).build());
		add(bool(c, "combat.replaceKillSound", "Replace death sounds")
			.desc("Mutes the death sound of mobs you kill while a kill sound is chosen").visibleIf(cfg -> !"NONE".equals(cfg.combat.killSound))
			.bind(cfg -> cfg.combat.replaceKillSound, (cfg, v) -> cfg.combat.replaceKillSound = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("combat.breakSound").label("Block break sound")
			.desc("Extra sound when you break a block").options(dev.skyvisuals.combat.CustomSounds::names)
			.display(SettingsRegistry::prettyEnum).bind(cfg -> cfg.combat.breakSound, (cfg, v) -> {
				cfg.combat.breakSound = v;
				dev.skyvisuals.combat.CustomSounds.play(v);
			}).build());
		java.util.function.Predicate<SkyVisualsConfig> anySound = cfg -> !"NONE".equals(cfg.combat.hitSound) || !"NONE".equals(cfg.combat.breakSound) || !"NONE".equals(cfg.combat.killSound);
		add(num(c, "combat.soundVolume", "Sound volume", 0.0F, 2.0F, 0.05F).visibleIf(anySound)
			.bind(cfg -> cfg.combat.soundVolume, (cfg, v) -> cfg.combat.soundVolume = v).build());
		add(num(c, "combat.soundPitch", "Sound pitch", 0.5F, 2.0F, 0.05F).visibleIf(anySound)
			.bind(cfg -> cfg.combat.soundPitch, (cfg, v) -> cfg.combat.soundPitch = v).build());
		add(bool(c, "combat.hitColorEnabled", "Custom hit color")
			.desc("Recolors the flash a mob shows while it is hurt")
			.bind(cfg -> cfg.combat.hitColorEnabled, (cfg, v) -> cfg.combat.hitColorEnabled = v).build());
		add(color(c, "combat.hitColor", "Hit color").visibleIf(cfg -> cfg.combat.hitColorEnabled)
			.desc("Alpha sets how strong the flash is")
			.bind(cfg -> cfg.combat.hitColor, (cfg, v) -> cfg.combat.hitColor = v).build());
		add(bool(c, "combat.hitParticles", "Hit particles")
			.desc("Extra particles on the mob you hit (only on your screen)")
			.bind(cfg -> cfg.combat.hitParticles, (cfg, v) -> cfg.combat.hitParticles = v).build());
		java.util.function.Predicate<SkyVisualsConfig> parts = cfg -> cfg.combat.hitParticles;
		add(new Setting.ChoiceBuilder().category(c).id("combat.hitParticleType").label("Particle").visibleIf(parts)
			.options(() -> Arrays.stream(SkyVisualsConfig.HitParticle.values()).map(Enum::name).toList())
			.display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.combat.hitParticleType.name(), (cfg, v) -> cfg.combat.hitParticleType = SkyVisualsConfig.HitParticle.valueOf(v)).build());
		add(num(c, "combat.hitParticleCount", "Particle count", 1, 40, 1).decimals(0).visibleIf(parts)
			.bind(cfg -> (float) cfg.combat.hitParticleCount, (cfg, v) -> cfg.combat.hitParticleCount = Math.round(v)).build());
		add(bool(c, "combat.damageNumbers", "Damage numbers")
			.desc("Floating numbers from the health drop of mobs you hit (health your client already knows)")
			.bind(cfg -> cfg.combat.damageNumbers, (cfg, v) -> cfg.combat.damageNumbers = v).build());
		java.util.function.Predicate<SkyVisualsConfig> nums = cfg -> cfg.combat.damageNumbers;
		add(color(c, "combat.damageNumberColor", "Number color").visibleIf(nums)
			.bind(cfg -> cfg.combat.damageNumberColor, (cfg, v) -> cfg.combat.damageNumberColor = v).build());
		add(num(c, "combat.damageNumberScale", "Number size", 0.3F, 4, 0.05F).unit("x").visibleIf(nums)
			.bind(cfg -> cfg.combat.damageNumberScale, (cfg, v) -> cfg.combat.damageNumberScale = v).build());
		add(num(c, "combat.damageNumberSeconds", "Number duration", 0.2F, 5, 0.1F).decimals(1).unit(" s").visibleIf(nums)
			.bind(cfg -> cfg.combat.damageNumberSeconds, (cfg, v) -> cfg.combat.damageNumberSeconds = v).build());
		add(enumChoice(c, "combat.damageStyle", "Damage number style", SkyVisualsConfig.DamageStyle.class,
			cfg -> cfg.combat.damageStyle, (cfg, v) -> cfg.combat.damageStyle = v, LiveEffect.NONE));
		add(bool(c, "combat.restyleSkyBlockDamage", "Restyle SkyBlock damage")
			.desc("SkyBlock's own floating damage numbers use the style above (short numbers like 1.2M, crits with gold stars)")
			.bind(cfg -> cfg.combat.restyleSkyBlockDamage, (cfg, v) -> cfg.combat.restyleSkyBlockDamage = v).build());
		add(bool(c, "combat.killMessages", "Kill messages")
			.desc("A chat line only you see when a mob you hit dies")
			.bind(cfg -> cfg.combat.killMessages, (cfg, v) -> cfg.combat.killMessages = v).build());
		add(text(c, "combat.killMessageList", "Kill message list").visibleIf(cfg -> cfg.combat.killMessages)
			.desc("Messages separated by ; and one is picked at random. {mob} is the mob's name")
			.defaultValue(() -> SkyVisualsConfig.Combat.KILL_MESSAGES)
			.bind(cfg -> cfg.combat.killMessageList, (cfg, v) -> cfg.combat.killMessageList = v).build());
		add(num(c, "combat.hurtTilt", "Damage tilt", 0, 1, 0.05F).unit("x")
			.desc("Camera tilt when you take damage, times the vanilla amount. 0 turns it off")
			.bind(cfg -> cfg.combat.hurtTilt, (cfg, v) -> cfg.combat.hurtTilt = v).build());
		add(bool(c, "combat.smoothHurtTilt", "Smooth damage tilt")
			.desc("Eases in and out instead of snapping")
			.bind(cfg -> cfg.combat.smoothHurtTilt, (cfg, v) -> cfg.combat.smoothHurtTilt = v).build());
		add(bool(c, "combat.particleLimiter", "Particle limiter")
			.desc("Hide chosen particles and cap how many new ones start per tick (also helps FPS)")
			.bind(cfg -> cfg.combat.particleLimiter, (cfg, v) -> cfg.combat.particleLimiter = v).build());
		java.util.function.Predicate<SkyVisualsConfig> pl = cfg -> cfg.combat.particleLimiter;
		add(num(c, "combat.maxNewParticlesPerTick", "Max new particles per tick", 0, 2000, 10).decimals(0).visibleIf(pl)
			.bind(cfg -> (float) cfg.combat.maxNewParticlesPerTick, (cfg, v) -> cfg.combat.maxNewParticlesPerTick = Math.round(v)).build());
		add(bool(c, "combat.hideExplosions", "Hide explosions").visibleIf(pl)
			.bind(cfg -> cfg.combat.hideExplosions, (cfg, v) -> cfg.combat.hideExplosions = v).build());
		add(text(c, "combat.hiddenParticles", "Hidden particles").visibleIf(pl)
			.desc("Comma-separated particle ids, e.g. witch, crit, minecraft:end_rod")
			.bind(cfg -> cfg.combat.hiddenParticles, (cfg, v) -> cfg.combat.hiddenParticles = v).build());
	}

	private void registerMainMenu() {
		Category c = Category.MAIN_MENU;
		add(bool(c, "mainMenu.enabled", "Custom main menu")
			.desc("Replaces the title screen with the Sky Visuals one: pastel polka dots, your own skin and the same buttons (plus Sky Visuals)")
			.bind(cfg -> cfg.mainMenu.enabled, (cfg, v) -> cfg.mainMenu.enabled = v).build());
		java.util.function.Predicate<SkyVisualsConfig> on = cfg -> cfg.mainMenu.enabled;
		add(new Setting.ChoiceBuilder().category(c).id("mainMenu.quickJoinServer").label("Join button server").visibleIf(on)
			.desc("A server from your multiplayer list; the Join button uses that entry with its saved settings. Default: the mc.hypixel.net entry")
			.options(dev.skyvisuals.ui.QuickJoin::choices).display(dev.skyvisuals.ui.QuickJoin::display)
			.bind(cfg -> cfg.mainMenu.quickJoinServer, (cfg, v) -> cfg.mainMenu.quickJoinServer = v.strip()).build());
		add(text(c, "mainMenu.quickJoinName", "Join button label").visibleIf(on)
			.desc("Shown after \"Join\". Empty uses the name from your server list")
			.bind(cfg -> cfg.mainMenu.quickJoinName, (cfg, v) -> cfg.mainMenu.quickJoinName = v).build());
		add(bool(c, "mainMenu.showVanillaButton", "Vanilla menu button").visibleIf(on)
			.desc("A button that shows the original title screen until restart")
			.bind(cfg -> cfg.mainMenu.showVanillaButton, (cfg, v) -> cfg.mainMenu.showVanillaButton = v).build());
	}

	private void registerWorld() {
		Category c = Category.WORLD;
		add(num(c, "world.selfScale", "Your player size", .25F, 1, .05F).unit("x")
			.desc("Small players in third person. Camera, reach and hitboxes stay the same.")
			.bind(cfg -> cfg.world.selfScale, (cfg, v) -> cfg.world.selfScale = v).build());
		add(num(c, "world.playerScale", "Other player size", .25F, 1, .05F).unit("x")
			.desc("Shrink other players independently of your own character.")
			.bind(cfg -> cfg.world.playerScale, (cfg, v) -> cfg.world.playerScale = v).build());
		add(enumChoice(c, "visuals.colorGrade", "Colour filter", SkyVisualsConfig.ColorGrade.class,
			cfg -> cfg.visuals.colorGrade, (cfg, v) -> cfg.visuals.colorGrade = v, LiveEffect.NONE));
		add(num(c, "visuals.colorGradeStrength", "Filter strength", 0, 1, 0.05F)
			.visibleIf(cfg -> cfg.visuals.colorGrade != SkyVisualsConfig.ColorGrade.NONE)
			.bind(cfg -> cfg.visuals.colorGradeStrength, (cfg, v) -> cfg.visuals.colorGradeStrength = v).build());
		add(bool(c, "world.customOutline", "Custom block outline")
			.bind(cfg -> cfg.world.customOutline, (cfg, v) -> cfg.world.customOutline = v).build());
		java.util.function.Predicate<SkyVisualsConfig> ol = cfg -> cfg.world.customOutline;
		add(color(c, "world.outlineColor", "Outline color").visibleIf(ol)
			.bind(cfg -> cfg.world.outlineColor, (cfg, v) -> cfg.world.outlineColor = v).build());
		add(num(c, "world.outlineWidth", "Outline thickness", 0.5F, 10, 0.5F).decimals(1).visibleIf(ol)
			.bind(cfg -> cfg.world.outlineWidth, (cfg, v) -> cfg.world.outlineWidth = v).build());
		add(bool(c, "world.outlineFill", "Fill the block").visibleIf(ol)
			.bind(cfg -> cfg.world.outlineFill, (cfg, v) -> cfg.world.outlineFill = v).build());
		add(color(c, "world.outlineFillColor", "Fill color").visibleIf(cfg -> cfg.world.customOutline && cfg.world.outlineFill)
			.bind(cfg -> cfg.world.outlineFillColor, (cfg, v) -> cfg.world.outlineFillColor = v).build());
		add(bool(c, "world.customFog", "Custom fog")
			.desc("Fog distance and color in air (water and lava fog stay vanilla)")
			.bind(cfg -> cfg.world.customFog, (cfg, v) -> cfg.world.customFog = v).build());
		java.util.function.Predicate<SkyVisualsConfig> fog = cfg -> cfg.world.customFog;
		add(num(c, "world.fogDistance", "Fog distance", 0.25F, 8, 0.05F).unit("x").visibleIf(fog)
			.desc("Higher pushes the fog further away")
			.bind(cfg -> cfg.world.fogDistance, (cfg, v) -> cfg.world.fogDistance = v).build());
		add(bool(c, "world.customFogColor", "Custom fog color").visibleIf(fog)
			.bind(cfg -> cfg.world.customFogColor, (cfg, v) -> cfg.world.customFogColor = v).build());
		java.util.function.Predicate<SkyVisualsConfig> fogColor = cfg -> cfg.world.customFog && cfg.world.customFogColor;
		add(color(c, "world.fogColor", "Fog color").visibleIf(fogColor)
			.bind(cfg -> cfg.world.fogColor, (cfg, v) -> cfg.world.fogColor = v).build());
		add(num(c, "world.fogColorStrength", "Fog color strength", 0, 1, 0.01F).visibleIf(fogColor)
			.bind(cfg -> cfg.world.fogColorStrength, (cfg, v) -> cfg.world.fogColorStrength = v).build());
		add(bool(c, "world.fogMatchesSky", "Fog matches sky preset")
			.desc("With a custom sky preset, the fog takes the horizon color of that sky")
			.bind(cfg -> cfg.world.fogMatchesSky, (cfg, v) -> cfg.world.fogMatchesSky = v).build());
		add(bool(c, "world.showRain", "Show rain and snow")
			.desc("Off hides rain, snow and splashes (the weather itself is unchanged)")
			.bind(cfg -> cfg.world.showRain, (cfg, v) -> cfg.world.showRain = v).build());
		add(bool(c, "world.rainSound", "Rain sound")
			.bind(cfg -> cfg.world.rainSound, (cfg, v) -> cfg.world.rainSound = v).build());
		add(bool(c, "world.itemDropGlow", "Dropped item glow")
			.desc("Dropped items get a soft box in their rarity colour (not through walls)")
			.bind(cfg -> cfg.world.itemDropGlow, (cfg, v) -> cfg.world.itemDropGlow = v).build());
	}

	private void registerCamera() {
		Category c = Category.CAMERA;
		add(num(c, "camera.zoomFactor", "Zoom strength", Zoom.MIN, 20.0F, 0.5F).unit("x").decimals(1)
			.desc("How much closer the zoom key (C by default, change it in Controls) brings you")
			.bind(cfg -> cfg.camera.zoomFactor, (cfg, v) -> cfg.camera.zoomFactor = v).build());
		add(bool(c, "camera.zoomScroll", "Scroll to zoom").desc("While zooming, the mouse wheel zooms further in or out instead of changing the hotbar slot")
			.bind(cfg -> cfg.camera.zoomScroll, (cfg, v) -> cfg.camera.zoomScroll = v).build());
		add(bool(c, "camera.smoothZoom", "Smooth zoom").desc("Zooms in and out with a short ease instead of jumping")
			.bind(cfg -> cfg.camera.smoothZoom, (cfg, v) -> cfg.camera.smoothZoom = v).build());
		add(bool(c, "camera.zoomSensitivity", "Steady aim while zoomed").desc("Lowers mouse sensitivity while zoomed so the view doesn't jump")
			.bind(cfg -> cfg.camera.zoomSensitivity, (cfg, v) -> cfg.camera.zoomSensitivity = v).build());
		add(bool(c, "camera.fullbright", "Fullbright").desc("Everything is lit as if in full daylight, like night vision. Also on a key in Controls")
			.bind(cfg -> cfg.camera.fullbright, (cfg, v) -> cfg.camera.fullbright = v).build());
		add(num(c, "camera.fireHeight", "Fire overlay height", 0.0F, 1.0F, 0.05F).decimals(2)
			.desc("How high the flames reach on your screen while burning. 1 = vanilla, 0 = hidden")
			.bind(cfg -> cfg.camera.fireHeight, (cfg, v) -> cfg.camera.fireHeight = v).build());
		add(bool(c, "camera.hideNausea", "Hide nausea warp").desc("No wobble or green overlay from nausea")
			.bind(cfg -> cfg.camera.hideNausea, (cfg, v) -> cfg.camera.hideNausea = v).build());
		add(bool(c, "camera.hidePortalSwirl", "Hide portal swirl").desc("No purple overlay or warp while standing in a nether portal")
			.bind(cfg -> cfg.camera.hidePortalSwirl, (cfg, v) -> cfg.camera.hidePortalSwirl = v).build());
		add(bool(c, "camera.hidePumpkin", "Hide pumpkin overlay").desc("No blur when wearing a carved pumpkin")
			.bind(cfg -> cfg.camera.hidePumpkin, (cfg, v) -> cfg.camera.hidePumpkin = v).build());
		add(bool(c, "camera.hideBlindness", "Hide blindness").desc("No black fog from the blindness effect")
			.bind(cfg -> cfg.camera.hideBlindness, (cfg, v) -> cfg.camera.hideBlindness = v).build());
		add(bool(c, "camera.hideDarkness", "Hide darkness").desc("No dark pulsing fog from the darkness effect")
			.bind(cfg -> cfg.camera.hideDarkness, (cfg, v) -> cfg.camera.hideDarkness = v).build());
		add(bool(c, "camera.lowHealthWarning", "Low health warning").desc("The screen edges pulse red while your health is low")
			.bind(cfg -> cfg.camera.lowHealthWarning, (cfg, v) -> cfg.camera.lowHealthWarning = v).build());
		add(num(c, "camera.lowHealthThreshold", "Warn below", 0.05F, 0.9F, 0.05F).decimals(2)
			.desc("Health fraction that starts the warning (0.30 = 30% of your max health)").visibleIf(cfg -> cfg.camera.lowHealthWarning)
			.bind(cfg -> cfg.camera.lowHealthThreshold, (cfg, v) -> cfg.camera.lowHealthThreshold = v).build());
	}

	private void registerCosmetics() {
		Category c = Category.COSMETICS;
		add(new Setting.ChoiceBuilder().category(c).id("cosmetics.cape").label("Cape")
			.desc("A cape on your player, only you see it. Custom: your own image as config/skyvisuals/cosmetics/cape.png")
			.options(() -> dev.skyvisuals.cosmetics.Cosmetics.CAPES).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.cosmetics.cape, (cfg, v) -> cfg.cosmetics.cape = v).build());
		java.util.function.Predicate<SkyVisualsConfig> cape = cfg -> !"NONE".equals(cfg.cosmetics.cape);
		add(bool(c, "cosmetics.clothPhysics", "Cloth physics").visibleIf(cape)
			.desc("The cape flows like cloth: it trails behind when you walk, lifts when you jump or fall and swings when you turn")
			.bind(cfg -> cfg.cosmetics.clothPhysics, (cfg, v) -> cfg.cosmetics.clothPhysics = v).build());
		add(num(c, "cosmetics.capeStiffness", "Cape stiffness", 0.0F, 1.0F, 0.05F).visibleIf(cfg -> cape.test(cfg) && cfg.cosmetics.clothPhysics)
			.desc("Low: soft silk that folds easily. High: heavy cloth that stays flatter")
			.bind(cfg -> cfg.cosmetics.capeStiffness, (cfg, v) -> cfg.cosmetics.capeStiffness = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("cosmetics.wings").label("Wings")
			.desc("Wings on your back that flap gently, only you see them")
			.options(() -> dev.skyvisuals.cosmetics.Cosmetics.WINGS).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.cosmetics.wings, (cfg, v) -> cfg.cosmetics.wings = v).build());
		java.util.function.Predicate<SkyVisualsConfig> wings = cfg -> !"NONE".equals(cfg.cosmetics.wings);
		add(num(c, "cosmetics.wingSize", "Wing size", 0.4F, 2.0F, 0.05F).unit("x").visibleIf(wings)
			.bind(cfg -> cfg.cosmetics.wingSize, (cfg, v) -> cfg.cosmetics.wingSize = v).build());
		add(num(c, "cosmetics.wingSpeed", "Flap speed", 0.0F, 3.0F, 0.05F).unit("x").visibleIf(wings)
			.bind(cfg -> cfg.cosmetics.wingSpeed, (cfg, v) -> cfg.cosmetics.wingSpeed = v).build());
		add(bool(c, "cosmetics.wingsGlow", "Glowing wings").desc("Wings stay bright in the dark").visibleIf(wings)
			.bind(cfg -> cfg.cosmetics.wingsGlow, (cfg, v) -> cfg.cosmetics.wingsGlow = v).build());
		add(bool(c, "cosmetics.halo", "Halo").desc("A glowing golden ring floating above your head")
			.bind(cfg -> cfg.cosmetics.halo, (cfg, v) -> cfg.cosmetics.halo = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("cosmetics.hat").label("Hat")
			.options(() -> dev.skyvisuals.cosmetics.Accessories.ids(dev.skyvisuals.cosmetics.Accessories.Slot.HEAD)).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.cosmetics.hat, (cfg, v) -> cfg.cosmetics.hat = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("cosmetics.back").label("Back item")
			.options(() -> dev.skyvisuals.cosmetics.Accessories.ids(dev.skyvisuals.cosmetics.Accessories.Slot.BACK)).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.cosmetics.back, (cfg, v) -> cfg.cosmetics.back = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("cosmetics.shoulder").label("Shoulder buddy")
			.options(() -> dev.skyvisuals.cosmetics.Accessories.ids(dev.skyvisuals.cosmetics.Accessories.Slot.SHOULDER)).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.cosmetics.shoulder, (cfg, v) -> cfg.cosmetics.shoulder = v).build());
		add(text(c, "cosmetics.lore", "Lore").desc("A second name line above your head in third person, e.g. your title")
			.bind(cfg -> cfg.cosmetics.lore, (cfg, v) -> cfg.cosmetics.lore = v.length() > 48 ? v.substring(0, 48) : v).build());
		add(color(c, "cosmetics.loreColor", "Lore color").visibleIf(cfg -> !cfg.cosmetics.lore.isBlank())
			.bind(cfg -> cfg.cosmetics.loreColor, (cfg, v) -> cfg.cosmetics.loreColor = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("cosmetics.pet").label("Follow pet")
			.desc("A small pet that floats beside you, only on your screen (nothing is sent to the server)")
			.options(dev.skyvisuals.cosmetics.Companions::petNames).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.cosmetics.pet, (cfg, v) -> cfg.cosmetics.pet = v).build());
		add(new Setting.ChoiceBuilder().category(c).id("cosmetics.trail").label("Particle trail")
			.desc("Particles behind you while you move, only on your screen")
			.options(dev.skyvisuals.cosmetics.Companions::trailNames).display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.cosmetics.trail, (cfg, v) -> cfg.cosmetics.trail = v).build());
	}

	private void registerPerformance() {
		Category c = Category.PERFORMANCE;
		add(num(c, "performance.armorStandDistance", "Armor stand distance", 0, 128, 4).decimals(0).unit(" blocks")
			.desc("Armor stands (SkyBlock holograms, heads, decorations) farther than this are not drawn. 0 = no limit")
			.bind(cfg -> (float) cfg.performance.armorStandDistance, (cfg, v) -> cfg.performance.armorStandDistance = Math.round(v)).build());
		add(bool(c, "performance.skipEmptyArmorStands", "Skip empty armor stands")
			.desc("Invisible armor stands that hold nothing and show no name are skipped (there is nothing to see)")
			.bind(cfg -> cfg.performance.skipEmptyArmorStands, (cfg, v) -> cfg.performance.skipEmptyArmorStands = v).build());
		add(num(c, "performance.entityDistance", "Entity distance", 0, 128, 4).decimals(0).unit(" blocks")
			.desc("Mobs, dropped items and item frames farther than this are not drawn. Players are always drawn. 0 = no limit")
			.bind(cfg -> (float) cfg.performance.entityDistance, (cfg, v) -> cfg.performance.entityDistance = Math.round(v)).build());
		add(num(c, "performance.nameTagDistance", "Name tag distance", 0, 64, 2).decimals(0).unit(" blocks")
			.desc("Name tags farther than this are not drawn (vanilla 64). 0 = vanilla")
			.bind(cfg -> (float) cfg.performance.nameTagDistance, (cfg, v) -> cfg.performance.nameTagDistance = Math.round(v)).build());
		add(num(c, "performance.blockEntityDistance", "Block entity distance", 0, 128, 4).decimals(0).unit(" blocks")
			.desc("Player heads, signs, chests and banners farther than this are not drawn. 0 = vanilla")
			.bind(cfg -> (float) cfg.performance.blockEntityDistance, (cfg, v) -> cfg.performance.blockEntityDistance = Math.round(v)).build());
		add(num(c, "performance.backgroundFps", "Background FPS", 0, 60, 5).decimals(0).unit(" fps")
			.desc("FPS cap while the game window is in the background (alt-tab). 0 = off. Dynamic FPS takes over when installed")
			.bind(cfg -> (float) cfg.performance.backgroundFps, (cfg, v) -> cfg.performance.backgroundFps = Math.round(v)).build());
		add(num(c, "performance.maxArmorStands", "Armor stand limit", 0, 300, 10).decimals(0)
			.desc("Only the nearest this many armor stands are drawn. 0 = all")
			.bind(cfg -> (float) cfg.performance.maxArmorStands, (cfg, v) -> cfg.performance.maxArmorStands = Math.round(v)).build());
		add(bool(c, "performance.areaTweaks", "Per-area settings")
			.desc("Different render distance, fog and particle budget in the Hub and in dungeons; your own render distance comes back when you leave")
			.bind(cfg -> cfg.performance.areaTweaks, (cfg, v) -> cfg.performance.areaTweaks = v).build());
		java.util.function.Predicate<SkyVisualsConfig> area = cfg -> cfg.performance.areaTweaks;
		add(num(c, "performance.hubRenderDistance", "Hub render distance", 0, 32, 1).decimals(0).unit(" chunks").visibleIf(area)
			.desc("0 = leave yours")
			.bind(cfg -> (float) cfg.performance.hubRenderDistance, (cfg, v) -> cfg.performance.hubRenderDistance = Math.round(v)).build());
		add(num(c, "performance.dungeonRenderDistance", "Dungeon render distance", 0, 32, 1).decimals(0).unit(" chunks").visibleIf(area)
			.desc("0 = leave yours")
			.bind(cfg -> (float) cfg.performance.dungeonRenderDistance, (cfg, v) -> cfg.performance.dungeonRenderDistance = Math.round(v)).build());
		add(num(c, "performance.hubFog", "Hub fog distance", 0.25F, 4, 0.05F).unit("x").visibleIf(area)
			.bind(cfg -> cfg.performance.hubFog, (cfg, v) -> cfg.performance.hubFog = v).build());
		add(num(c, "performance.dungeonFog", "Dungeon fog distance", 0.25F, 4, 0.05F).unit("x").visibleIf(area)
			.bind(cfg -> cfg.performance.dungeonFog, (cfg, v) -> cfg.performance.dungeonFog = v).build());
		add(num(c, "performance.hubParticles", "Hub particle budget", 0, 300, 10).decimals(0).unit(" / tick").visibleIf(area)
			.desc("New particles per tick in the Hub. 0 = no extra limit")
			.bind(cfg -> (float) cfg.performance.hubParticles, (cfg, v) -> cfg.performance.hubParticles = Math.round(v)).build());
		add(num(c, "performance.dungeonParticles", "Dungeon particle budget", 0, 300, 10).decimals(0).unit(" / tick").visibleIf(area)
			.desc("New particles per tick in dungeons. 0 = no extra limit")
			.bind(cfg -> (float) cfg.performance.dungeonParticles, (cfg, v) -> cfg.performance.dungeonParticles = Math.round(v)).build());
	}

	/** One click: sensible culling for SkyBlock hubs and dungeons, plus the particle limiter. */
	public static void applyRecommendedPerformance(SkyVisualsConfig cfg) {
		cfg.performance.armorStandDistance = 48;
		cfg.performance.skipEmptyArmorStands = true;
		cfg.performance.entityDistance = 64;
		cfg.performance.nameTagDistance = 32;
		cfg.performance.blockEntityDistance = 48;
		cfg.performance.backgroundFps = 30;
		cfg.combat.particleLimiter = true;
	}

	private void registerSkyBlock() {
		Category c = Category.SKYBLOCK;
		add(bool(c, "skyblock.sessionTracker", "Session stats and profit")
			.desc("Track purse changes, elapsed time, dungeon runs and Slayer kills during this connection.")
			.bind(cfg -> cfg.skyblock.sessionTracker, (cfg, v) -> cfg.skyblock.sessionTracker = v).build());
		add(bool(c, "skyblock.etherWarp", "Ether warp outline")
			.desc("While sneaking with an ether-merged item: outlines the target block, green if you can land there")
			.bind(cfg -> cfg.skyblock.etherWarp, (cfg, v) -> cfg.skyblock.etherWarp = v).build());
		java.util.function.Predicate<SkyVisualsConfig> ew = cfg -> cfg.skyblock.etherWarp;
		add(color(c, "skyblock.etherWarpColor", "Valid color").visibleIf(ew)
			.bind(cfg -> cfg.skyblock.etherWarpColor, (cfg, v) -> cfg.skyblock.etherWarpColor = v).build());
		add(color(c, "skyblock.etherWarpInvalidColor", "Blocked color").visibleIf(ew)
			.bind(cfg -> cfg.skyblock.etherWarpInvalidColor, (cfg, v) -> cfg.skyblock.etherWarpInvalidColor = v).build());
		add(bool(c, "skyblock.etherWarpFill", "Fill").visibleIf(ew)
			.bind(cfg -> cfg.skyblock.etherWarpFill, (cfg, v) -> cfg.skyblock.etherWarpFill = v).build());
		add(bool(c, "skyblock.abilityCooldowns", "Ability cooldowns")
			.desc("A cooldown sweep over hotbar items with an ability (Gyro, Spirit Sceptre ...), read from the item and the action bar")
			.bind(cfg -> cfg.skyblock.abilityCooldowns, (cfg, v) -> cfg.skyblock.abilityCooldowns = v).build());
		add(bool(c, "skyblock.abilityCooldownText", "Show seconds left").visibleIf(cfg -> cfg.skyblock.abilityCooldowns)
			.bind(cfg -> cfg.skyblock.abilityCooldownText, (cfg, v) -> cfg.skyblock.abilityCooldownText = v).build());
		add(bool(c, "skyblock.partyFinderStats", "Party finder stats")
			.desc("When someone joins your Party Finder group, their Catacombs level, skill average and armor are shown in chat, only to you (uses the API key from Commands)")
			.bind(cfg -> cfg.skyblock.partyFinderStats, (cfg, v) -> cfg.skyblock.partyFinderStats = v).build());
		add(bool(c, "skyblock.itemRenames", "Local item names")
			.desc("Hover an item in a menu and press N (rebind in Controls) to give it your own name. Only you see it; & colour codes work")
			.bind(cfg -> cfg.skyblock.itemRenames, (cfg, v) -> cfg.skyblock.itemRenames = v).build());
		add(bool(c, "skyblock.tooltipCopy", "Copy tooltip as picture")
			.desc("Hover an item in a menu and press K (rebind in Controls): its tooltip goes to the clipboard as a picture, ready to paste in Discord")
			.bind(cfg -> cfg.skyblock.tooltipCopy, (cfg, v) -> cfg.skyblock.tooltipCopy = v).build());
		add(bool(c, "skyblock.dianaHelper", "Diana burrow guess (risky)")
			.desc("Mythological Ritual: each Ancestral Spade use draws a guess line through walls; where two lines cross is marked as the burrow guess")
			.bind(cfg -> cfg.skyblock.dianaHelper, (cfg, v) -> cfg.skyblock.dianaHelper = v).build());
		registerSkyBlockShortcuts();
	}

	private void registerSlayers() {
		Category c = Category.SLAYERS;
		add(num(c, "world.slayerBossScale", "Slayer boss size", .25F, 2, .05F).unit("x")
			.desc("Scales identified Slayer bosses, including Enderman, Spider, Wolf, Zombie, Blaze and Vampire. Hitboxes stay unchanged.")
			.bind(cfg -> cfg.world.slayerBossScale, (cfg, v) -> cfg.world.slayerBossScale = v).build());
		add(bool(c, "skyblock.slayerHealth", "Slayer health HUD")
			.desc("Show boss HP, percentage and phase beside your crosshair. Move it with Edit layout.")
			.bind(cfg -> cfg.skyblock.slayerHealth, (cfg, v) -> cfg.skyblock.slayerHealth = v).build());
		java.util.function.Predicate<SkyVisualsConfig> health = cfg -> cfg.skyblock.slayerHealth;
		add(num(c, "skyblock.slayerScale", "HUD scale", .6F, 1.5F, .05F).unit("x").visibleIf(health)
			.bind(cfg -> cfg.skyblock.slayerScale, (cfg, v) -> cfg.skyblock.slayerScale = v).build());
		add(num(c, "skyblock.slayerOpacity", "Background opacity", .2F, 1, .05F).visibleIf(health)
			.bind(cfg -> cfg.skyblock.slayerOpacity, (cfg, v) -> cfg.skyblock.slayerOpacity = v).build());
		add(bool(c, "skyblock.slayerCompact", "Compact mode").visibleIf(health)
			.desc("Keep health, phase and timer in a smaller panel.")
			.bind(cfg -> cfg.skyblock.slayerCompact, (cfg, v) -> cfg.skyblock.slayerCompact = v).build());
		add(bool(c, "skyblock.slayerQuestOnly", "Only during my quest").visibleIf(health)
			.desc("Hide the panel unless your sidebar says Slay the boss! and lists the matching Slayer.")
			.bind(cfg -> cfg.skyblock.slayerQuestOnly, (cfg, v) -> cfg.skyblock.slayerQuestOnly = v).build());
		add(bool(c, "skyblock.slayerHints", "Mechanic hints").visibleIf(health)
			.desc("Upcoming HP thresholds and tips when no active phase is shown.")
			.bind(cfg -> cfg.skyblock.slayerHints, (cfg, v) -> cfg.skyblock.slayerHints = v).build());
		add(bool(c, "skyblock.slayerTimer", "Fight timer").visibleIf(health)
			.desc("Server countdown when visible. A plus sign means elapsed time since detection.")
			.bind(cfg -> cfg.skyblock.slayerTimer, (cfg, v) -> cfg.skyblock.slayerTimer = v).build());
		add(bool(c, "skyblock.slayerDistance", "Boss distance").visibleIf(cfg -> health.test(cfg) && !cfg.skyblock.slayerCompact)
			.bind(cfg -> cfg.skyblock.slayerDistance, (cfg, v) -> cfg.skyblock.slayerDistance = v).build());
		add(bool(c, "skyblock.slayerDps", "Boss HP lost per second").visibleIf(cfg -> health.test(cfg) && !cfg.skyblock.slayerCompact)
			.desc("Average HP lost over the last five seconds, including damage from other players.")
			.bind(cfg -> cfg.skyblock.slayerDps, (cfg, v) -> cfg.skyblock.slayerDps = v).build());
		add(bool(c, "skyblock.slayerPing", "Phase sound").visibleIf(health)
			.desc("Ping once when a new mechanic or shield is detected.")
			.bind(cfg -> cfg.skyblock.slayerPing, (cfg, v) -> cfg.skyblock.slayerPing = v).build());
		add(bool(c, "skyblock.beaconHelper", "Voidgloom beacon helper")
			.desc("Near a Voidgloom Seraph: boxes thrown beacons and shows how far the nearest is")
			.bind(cfg -> cfg.skyblock.beaconHelper, (cfg, v) -> cfg.skyblock.beaconHelper = v).build());
		add(color(c, "skyblock.beaconColor", "Beacon color").visibleIf(cfg -> cfg.skyblock.beaconHelper)
			.bind(cfg -> cfg.skyblock.beaconColor, (cfg, v) -> cfg.skyblock.beaconColor = v).build());
		add(bool(c, "skyblock.beaconAlert", "Beacon alert").visibleIf(cfg -> cfg.skyblock.beaconHelper)
			.desc("On-screen warning with distance, and a ping when a new beacon lands")
			.bind(cfg -> cfg.skyblock.beaconAlert, (cfg, v) -> cfg.skyblock.beaconAlert = v).build());
		add(bool(c, "skyblock.slayerTracker", "Slayer tracker")
			.desc("Panel with quest and boss times, kills per hour, RNG meter XP and rare drops, from chat and the sidebar")
			.bind(cfg -> cfg.skyblock.slayerTracker, (cfg, v) -> cfg.skyblock.slayerTracker = v).build());
	}

	private void registerDungeons() {
		Category c = Category.DUNGEONS;
		add(bool(c, "dungeons.partyDashboard", "Party dashboard")
			.desc("Class, level and readiness from the dungeon tab list and ready messages. ? means unknown.")
			.bind(cfg -> cfg.dungeons.partyDashboard, (cfg, v) -> cfg.dungeons.partyDashboard = v).build());
		add(enumChoice(c, "dungeons.preset", "Dungeon HUD preset", SkyVisualsConfig.DungeonPreset.class,
			cfg -> cfg.dungeons.preset, (cfg, v) -> cfg.dungeons.preset = v, LiveEffect.NONE));
		add(num(c, "dungeons.hudScale", "Dungeon HUD scale", .6F, 1.5F, .05F).unit("x")
			.bind(cfg -> cfg.dungeons.hudScale, (cfg, v) -> cfg.dungeons.hudScale = v).build());
		add(num(c, "dungeons.hudOpacity", "Panel opacity", .2F, 1, .05F)
			.bind(cfg -> cfg.dungeons.hudOpacity, (cfg, v) -> cfg.dungeons.hudOpacity = v).build());
		add(bool(c, "skyblock.relicJobSign", "Job application at the relic altar")
			.desc("In the F7 / M7 Wither King room: a giant Job Application over the relic cauldrons, with your party written in")
			.bind(cfg -> cfg.skyblock.relicJobSign, (cfg, v) -> cfg.skyblock.relicJobSign = v).build());
		add(bool(c, "skyblock.necronNotice", "Necron's two weeks' notice")
			.desc("F7 / M7: when Necron says his last words, a resignation letter floats above him")
			.bind(cfg -> cfg.skyblock.necronNotice, (cfg, v) -> cfg.skyblock.necronNotice = v).build());
		add(bool(c, "skyblock.dragonTimers", "Dragon spawn boxes and timers")
			.desc("Wither King room: outlines each dragon's statue area in its colour, with a countdown while it spawns")
			.bind(cfg -> cfg.skyblock.dragonTimers, (cfg, v) -> cfg.skyblock.dragonTimers = v).build());
		add(bool(c, "skyblock.terracottaTimers", "Terracotta respawn timers")
			.desc("F6 / M6: a countdown over each dead terracotta until it comes back (15 s, 12 s in Master Mode)")
			.bind(cfg -> cfg.skyblock.terracottaTimers, (cfg, v) -> cfg.skyblock.terracottaTimers = v).build());
		add(bool(c, "dungeons.dragonHud", "Dragon list and spawn titles")
			.desc("Wither King room: a HUD list of the dragons with their spawn countdowns, and a big title when one starts to spawn")
			.bind(cfg -> cfg.dungeons.dragonHud, (cfg, v) -> cfg.dungeons.dragonHud = v).build());
		add(bool(c, "dungeons.scoreTracker", "Score estimate")
			.desc("Live score (skill, exploration, speed, bonus) and grade from the tab list and sidebar, plus the room's secrets")
			.bind(cfg -> cfg.dungeons.scoreTracker, (cfg, v) -> cfg.dungeons.scoreTracker = v).build());
		add(bool(c, "dungeons.scoreCallouts", "Call 270 / 300 in party chat")
			.desc("Sends one party chat message when the estimate reaches 270 (S) and 300 (S+)")
			.visibleIf(cfg -> cfg.dungeons.scoreTracker)
			.bind(cfg -> cfg.dungeons.scoreCallouts, (cfg, v) -> cfg.dungeons.scoreCallouts = v).build());
		add(bool(c, "dungeons.terminalTracker", "F7 terminal tracker")
			.desc("Goldor phase: terminals, levers and devices done per section and by whom, from chat")
			.bind(cfg -> cfg.dungeons.terminalTracker, (cfg, v) -> cfg.dungeons.terminalTracker = v).build());
		add(bool(c, "dungeons.leapMenu", "Custom leap menu")
			.desc("Spirit Leap / Infinileap: big cards in class colours, last leap first, keys 1-5 to pick")
			.bind(cfg -> cfg.dungeons.leapMenu, (cfg, v) -> cfg.dungeons.leapMenu = v).build());
		add(bool(c, "dungeons.terminalHelper", "Terminal helper (risky)")
			.desc("F7 terminal menus: lights up what to click, numbers where order matters, dims the rest. You still click")
			.bind(cfg -> cfg.dungeons.terminalHelper, (cfg, v) -> cfg.dungeons.terminalHelper = v).build());
		add(bool(c, "dungeons.blockWrongClicks", "Ignore wrong terminal clicks (risky)")
			.desc("With the terminal helper: clicks on slots that are not the answer are not sent")
			.visibleIf(cfg -> cfg.dungeons.terminalHelper)
			.bind(cfg -> cfg.dungeons.blockWrongClicks, (cfg, v) -> cfg.dungeons.blockWrongClicks = v).build());
		add(bool(c, "dungeons.highlightMobs", "Key mobs through walls (risky)")
			.desc("Starred mobs glow orange, Shadow Assassins red, bats purple; Wither and Blood keys get a box. Seen through walls")
			.bind(cfg -> cfg.dungeons.highlightMobs, (cfg, v) -> cfg.dungeons.highlightMobs = v).build());
		add(bool(c, "dungeons.secretHelper", "Secret helper (risky)")
			.desc("Boxes chests, levers, skulls and dropped items near you, through walls, until you use them")
			.bind(cfg -> cfg.dungeons.secretHelper, (cfg, v) -> cfg.dungeons.secretHelper = v).build());
		add(bool(c, "dungeons.puzzleSolvers", "Puzzle solvers (risky)")
			.desc("Three Weirdos, Higher or Lower blazes, Creeper Beams, Tic Tac Toe and Ice Fill: shows the answer, through walls")
			.bind(cfg -> cfg.dungeons.puzzleSolvers, (cfg, v) -> cfg.dungeons.puzzleSolvers = v).build());
		add(bool(c, "dungeons.lividFinder", "Livid finder (risky)")
			.desc("F5 / M5: the real Livid glows green, from the colour of the arena's wool block")
			.bind(cfg -> cfg.dungeons.lividFinder, (cfg, v) -> cfg.dungeons.lividFinder = v).build());
		add(bool(c, "dungeons.deviceHelper", "F7 device helper (risky)")
			.desc("Simon Says: buttons numbered in the order they flashed. Arrow alignment: clicks needed on each frame of the path")
			.bind(cfg -> cfg.dungeons.deviceHelper, (cfg, v) -> cfg.dungeons.deviceHelper = v).build());
		add(bool(c, "dungeons.autoCloseChests", "Auto-close secret chests")
			.desc("In dungeons, a plain chest that opens with an item in it closes again by itself a moment later")
			.bind(cfg -> cfg.dungeons.autoCloseChests, (cfg, v) -> cfg.dungeons.autoCloseChests = v).build());
	}

	private void registerSkyBlockShortcuts() {
		Category c = Category.SKYBLOCK;
		List<String> shortcutDefaults = new SkyVisualsConfig.SkyBlock().shortcuts;
		for (int i = 0; i < SkyVisualsConfig.SHORTCUT_COUNT; i++) {
			int idx = i;
			add(text(c, "skyblock.shortcut." + (i + 1), "Shortcut " + (i + 1) + " command")
				.desc("Sent when you press the Shortcut " + (i + 1) + " key (bind it below or in Controls)")
				.defaultValue(() -> shortcutDefaults.get(idx))
				.bind(cfg -> cfg.skyblock.shortcuts.get(idx), (cfg, v) -> cfg.skyblock.shortcuts.set(idx, v)).build());
		}
	}

	private void registerTheme() {
		Category c = Category.THEME;
		add(new Setting.ChoiceBuilder().category(c).id("theme.name").label("Theme").effect(LiveEffect.THEME)
			.desc("Sets the colors of chat, hotbar, this screen and the matching sky preset. Colors can still be changed one by one afterwards.")
			.options(() -> Arrays.stream(ThemePalette.values()).map(Enum::name).toList())
			.display(SettingsRegistry::prettyEnum)
			.bind(cfg -> cfg.theme.name, (cfg, v) -> ThemePalette.byName(v).applyTo(cfg)).build());
		add(bool(c, "theme.custom", "Custom theme").effect(LiveEffect.THEME)
			.bind(cfg -> cfg.theme.custom, (cfg, v) -> cfg.theme.custom = v).build());
		java.util.function.Predicate<SkyVisualsConfig> custom = cfg -> cfg.theme.custom;
		add(new Setting.ChoiceBuilder().category(c).id("theme.slot").label("Custom palette").visibleIf(custom)
			.options(() -> Arrays.stream(SkyVisualsConfig.PaletteSlot.values()).map(Enum::name).toList())
			.display(SettingsRegistry::prettyEnum).effect(LiveEffect.THEME)
			.bind(cfg -> cfg.theme.slot.name(), (cfg, v) -> cfg.theme.slot = SkyVisualsConfig.PaletteSlot.valueOf(v)).build());
		var defaults = new SkyVisualsConfig.Theme();
		add(color(c, "theme.accent", "Accent").visibleIf(custom).effect(LiveEffect.THEME)
			.contextualDefault(cfg -> defaults.palette(cfg.theme.slot).accent)
			.bind(cfg -> cfg.theme.palette().accent, (cfg, v) -> cfg.theme.palette().accent = v | 0xFF000000).build());
		add(color(c, "theme.top", "Gradient top").visibleIf(custom).effect(LiveEffect.THEME)
			.contextualDefault(cfg -> defaults.palette(cfg.theme.slot).top)
			.bind(cfg -> cfg.theme.palette().top, (cfg, v) -> cfg.theme.palette().top = v | 0xFF000000).build());
		add(color(c, "theme.bottom", "Gradient bottom").visibleIf(custom).effect(LiveEffect.THEME)
			.contextualDefault(cfg -> defaults.palette(cfg.theme.slot).bottom)
			.bind(cfg -> cfg.theme.palette().bottom, (cfg, v) -> cfg.theme.palette().bottom = v | 0xFF000000).build());
		add(num(c, "theme.opacity", "Menu opacity", .5F, 1F, .05F).visibleIf(custom).effect(LiveEffect.THEME)
			.bind(cfg -> cfg.theme.palette().opacity, (cfg, v) -> cfg.theme.palette().opacity = v).build());
		add(enumChoice(c, "visuals.clickSound", "Button click sound", SkyVisualsConfig.ClickSound.class,
			cfg -> cfg.visuals.clickSound, (cfg, v) -> cfg.visuals.clickSound = v, LiveEffect.NONE));
		add(num(c, "visuals.clickVolume", "Click volume", 0, 1, 0.05F)
			.visibleIf(cfg -> cfg.visuals.clickSound != SkyVisualsConfig.ClickSound.OFF)
			.desc("How loud menu buttons click")
			.bind(cfg -> cfg.visuals.clickVolume, (cfg, v) -> cfg.visuals.clickVolume = v).build());
	}

	private void registerAnimations() {
		Category c = Category.ANIMATIONS;
		add(num(c, "animations.menuSeconds", "Category transition", 0, .6F, .01F).unit(" s")
			.desc("Set to zero to switch tabs and sections instantly.")
			.bind(cfg -> cfg.animations.menuSeconds, (cfg, v) -> cfg.animations.menuSeconds = v).build());
		add(bool(c, "animations.smoothSwing", "Smooth swing")
			.desc("Clicking again in the second half of a swing starts it over; earlier clicks are ignored, so no extra swing plays after you stop. Visual only, attack timing is unchanged")
			.bind(cfg -> cfg.animations.smoothSwing, (cfg, v) -> cfg.animations.smoothSwing = v).build());
		add(bool(c, "animations.namePopup", "Item name popup")
			.desc("Custom hotbar styles: the selected item name fades and slides in above the bar")
			.bind(cfg -> cfg.animations.namePopup, (cfg, v) -> cfg.animations.namePopup = v).build());
		java.util.function.Predicate<SkyVisualsConfig> popup = cfg -> cfg.animations.namePopup;
		add(num(c, "animations.namePopupFadeIn", "Popup fade in", 0, 2, 0.05F).unit(" s").visibleIf(popup)
			.bind(cfg -> cfg.animations.namePopupFadeIn, (cfg, v) -> cfg.animations.namePopupFadeIn = v).build());
		add(num(c, "animations.namePopupHold", "Popup hold", 0, 10, 0.1F).decimals(1).unit(" s").visibleIf(popup)
			.bind(cfg -> cfg.animations.namePopupHold, (cfg, v) -> cfg.animations.namePopupHold = v).build());
		add(num(c, "animations.namePopupFadeOut", "Popup fade out", 0, 2, 0.05F).unit(" s").visibleIf(popup)
			.bind(cfg -> cfg.animations.namePopupFadeOut, (cfg, v) -> cfg.animations.namePopupFadeOut = v).build());
		add(bool(c, "animations.hotbarScroll", "Hotbar scroll slide")
			.desc("Custom hotbar styles: the selection highlight slides to the new slot")
			.bind(cfg -> cfg.animations.hotbarScroll, (cfg, v) -> cfg.animations.hotbarScroll = v).build());
		add(num(c, "animations.hotbarScrollSeconds", "Slide duration", 0.01F, 1, 0.01F).unit(" s")
			.visibleIf(cfg -> cfg.animations.hotbarScroll)
			.bind(cfg -> cfg.animations.hotbarScrollSeconds, (cfg, v) -> cfg.animations.hotbarScrollSeconds = v).build());
		add(bool(c, "animations.inventoryOpen", "Inventory & chest motion")
			.desc("Inventories and chests fade in and slide up when opened")
			.bind(cfg -> cfg.animations.inventoryOpen, (cfg, v) -> cfg.animations.inventoryOpen = v).build());
		add(enumChoice(c, "animations.inventoryMotion", "Inventory style", SkyVisualsConfig.OpenMotion.class,
			cfg -> cfg.animations.inventoryMotion, (cfg, v) -> cfg.animations.inventoryMotion = v, LiveEffect.NONE));
		add(bool(c, "animations.animateChests", "Animate chests").visibleIf(cfg -> cfg.animations.inventoryOpen)
			.bind(cfg -> cfg.animations.animateChests, (cfg, v) -> cfg.animations.animateChests = v).build());
		add(enumChoice(c, "animations.chestMotion", "Chest style", SkyVisualsConfig.OpenMotion.class,
			cfg -> cfg.animations.chestMotion, (cfg, v) -> cfg.animations.chestMotion = v, LiveEffect.NONE));
		add(num(c, "animations.inventoryOpenSeconds", "Open duration", 0.05F, 1, 0.01F).unit(" s")
			.visibleIf(cfg -> cfg.animations.inventoryOpen)
			.bind(cfg -> cfg.animations.inventoryOpenSeconds, (cfg, v) -> cfg.animations.inventoryOpenSeconds = v).build());
		add(bool(c, "animations.themedSlotHighlight", "Themed slot highlight")
			.desc("The hovered inventory slot gets a rounded highlight in the theme accent")
			.bind(cfg -> cfg.animations.themedSlotHighlight, (cfg, v) -> cfg.animations.themedSlotHighlight = v).build());
	}

	private void registerCommands() {
		Category c = Category.COMMANDS;
		add(bool(c, "commands.enabled", "Auto-answer party commands")
			.desc("Answer party !commands automatically. Off by default; automated replies may be against a server's rules")
			.bind(cfg -> cfg.commands.enabled, (cfg, v) -> cfg.commands.enabled = v).build());
		java.util.function.Predicate<SkyVisualsConfig> on = cfg -> cfg.commands.enabled;
		add(bool(c, "commands.autoRequeue", "Auto requeue")
			.desc("When a dungeon or Kuudra run ends, send the requeue command by itself (only when you are party leader)")
			.bind(cfg -> cfg.commands.autoRequeue, (cfg, v) -> cfg.commands.autoRequeue = v).build());
		add(num(c, "commands.autoRequeueDelaySeconds", "Auto requeue delay", 0, 30, 0.5F).decimals(1).unit(" s")
			.visibleIf(cfg -> cfg.commands.autoRequeue)
			.desc("Time after the run ends before requeueing")
			.bind(cfg -> cfg.commands.autoRequeueDelaySeconds, (cfg, v) -> cfg.commands.autoRequeueDelaySeconds = v).build());
		add(bool(c, "commands.cardTps", "Answer !tps").visibleIf(on)
			.bind(cfg -> cfg.commands.cardTps, (cfg, v) -> cfg.commands.cardTps = v).build());
		add(bool(c, "commands.cardWarp", "Answer !warp / !w").visibleIf(on).desc("Only when you are party leader; other members' clients ignore it")
			.bind(cfg -> cfg.commands.cardWarp, (cfg, v) -> cfg.commands.cardWarp = v).build());
		add(bool(c, "commands.cardDowntime", "Handle !dt").visibleIf(on)
			.bind(cfg -> cfg.commands.cardDowntime, (cfg, v) -> cfg.commands.cardDowntime = v).build());
		add(bool(c, "commands.downtimeBanner", "!dt title and banner").visibleIf(on)
			.desc("Shows \"Down time needed!!!\" with who and why on your screen; nothing is sent right away")
			.bind(cfg -> cfg.commands.downtimeBanner, (cfg, v) -> cfg.commands.downtimeBanner = v).build());
		add(bool(c, "commands.downtimeAnnounce", "Post !dt requests when the run ends").visibleIf(on)
			.desc("When the run ends: \"Down time needed by name : reason\" in party chat. Auto requeue is always skipped after a !dt")
			.bind(cfg -> cfg.commands.downtimeAnnounce, (cfg, v) -> cfg.commands.downtimeAnnounce = v).build());
		add(bool(c, "commands.cardFloors", "Answer !f1-!f7").visibleIf(on).desc("Only when you are party leader; other members' clients ignore it")
			.bind(cfg -> cfg.commands.cardFloors, (cfg, v) -> cfg.commands.cardFloors = v).build());
		add(bool(c, "commands.cardMasterFloors", "Answer !m1-!m7").visibleIf(on).desc("Only when you are party leader; other members' clients ignore it")
			.bind(cfg -> cfg.commands.cardMasterFloors, (cfg, v) -> cfg.commands.cardMasterFloors = v).build());
		add(bool(c, "commands.cardKuudra", "Answer !k1-!k5").visibleIf(on).desc("Only when you are party leader; other members' clients ignore it")
			.bind(cfg -> cfg.commands.cardKuudra, (cfg, v) -> cfg.commands.cardKuudra = v).build());
		add(bool(c, "commands.cardStats", "Answer !stats").visibleIf(on)
			.bind(cfg -> cfg.commands.cardStats, (cfg, v) -> cfg.commands.cardStats = v).build());
		add(text(c, "commands.hypixelApiKey", "Hypixel API key").masked()
			.desc("Your own key from developer.hypixel.net, used for /calccata, !stats and party finder stats. Stored in config/skyvisuals.json")
			.bind(cfg -> cfg.commands.hypixelApiKey, (cfg, v) -> cfg.commands.hypixelApiKey = v.strip()).build());
		add(bool(c, "commands.whitelistEnabled", "Whitelist only").visibleIf(on)
			.desc("Off: any party member can trigger commands. On: only the names below")
			.bind(cfg -> cfg.commands.whitelistEnabled, (cfg, v) -> cfg.commands.whitelistEnabled = v).build());
		add(text(c, "commands.whitelist", "Whitelisted names").visibleIf(cfg -> cfg.commands.enabled && cfg.commands.whitelistEnabled)
			.desc("Comma-separated player names")
			.bind(cfg -> cfg.commands.whitelist, (cfg, v) -> cfg.commands.whitelist = v).build());
		add(num(c, "commands.globalCooldownSeconds", "Cooldown between requests", 0, 60, 0.5F).decimals(1).unit(" s").visibleIf(on)
			.bind(cfg -> cfg.commands.globalCooldownSeconds, (cfg, v) -> cfg.commands.globalCooldownSeconds = v).build());
		add(num(c, "commands.perPlayerCooldownSeconds", "Per-player cooldown", 0, 300, 0.5F).decimals(1).unit(" s").visibleIf(on)
			.desc("A player can trigger at most one command per this many seconds")
			.bind(cfg -> cfg.commands.perPlayerCooldownSeconds, (cfg, v) -> cfg.commands.perPlayerCooldownSeconds = v).build());
		add(num(c, "commands.minSendIntervalSeconds", "Min. time between sends", 0.2F, 5, 0.1F).decimals(1).unit(" s").visibleIf(on)
			.desc("Replies are queued and sent at least this far apart, so the server is not flooded")
			.bind(cfg -> cfg.commands.minSendIntervalSeconds, (cfg, v) -> cfg.commands.minSendIntervalSeconds = v).build());
		add(text(c, "commands.warpCommand", "Warp command").visibleIf(on)
			.bind(cfg -> cfg.commands.warpCommand, (cfg, v) -> cfg.commands.warpCommand = v).build());
		add(text(c, "commands.tpsMessage", "TPS reply ({tps})").visibleIf(on)
			.bind(cfg -> cfg.commands.tpsMessage, (cfg, v) -> cfg.commands.tpsMessage = v).build());
		add(text(c, "commands.statsMessage", "Stats reply").visibleIf(on)
			.desc("Placeholders: {name} {cata} {skillAvg} {profile}")
			.bind(cfg -> cfg.commands.statsMessage, (cfg, v) -> cfg.commands.statsMessage = v).build());
		add(text(c, "commands.requeueCommand", "Requeue command")
			.bind(cfg -> cfg.commands.requeueCommand, (cfg, v) -> cfg.commands.requeueCommand = v).build());
		add(text(c, "commands.partyMessagePattern", "Party line pattern").visibleIf(on)
			.desc("Regex with (?<name>...) and (?<msg>...) groups").validator(SettingsRegistry::validatePartyPattern)
			.bind(cfg -> cfg.commands.partyMessagePattern, (cfg, v) -> cfg.commands.partyMessagePattern = v).build());
		Map<String, String> defaults = SkyVisualsConfig.Commands.defaultInstanceCommands();
		for (String key : defaults.keySet()) {
			add(text(c, "commands.instance." + key, "!" + key + " command").visibleIf(on)
				.defaultValue(() -> defaults.get(key))
				.bind(cfg -> cfg.commands.instanceCommands.getOrDefault(key, ""), (cfg, v) -> cfg.commands.instanceCommands.put(key, v)).build());
		}
	}

	public static String validatePartyPattern(String regex) {
		String err = validatePattern(regex);
		if (err != null) return err;
		if (regex == null || !regex.contains("(?<name>") || !regex.contains("(?<msg>")) return "Needs (?<name>...) and (?<msg>...) groups";
		return null;
	}
}
