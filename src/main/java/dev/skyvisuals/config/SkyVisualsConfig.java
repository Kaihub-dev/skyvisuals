package dev.skyvisuals.config;

import com.google.gson.annotations.JsonAdapter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Root config object, serialized to {@code config/skyvisuals.json}.
 * <p>
 * Every default reproduces the vanilla look. Pure data: no Minecraft classes here, so it can be unit-tested.
 * Call {@link #sanitize()} after loading or editing to clamp values into their documented ranges.
 */
public final class SkyVisualsConfig {
	public static final int CURRENT_VERSION = 2;

	public int version = CURRENT_VERSION;
	public Theme theme = new Theme();
	public ItemAnimation itemAnimation = new ItemAnimation();
	public Animations animations = new Animations();
	public Chat chat = new Chat();
	public Hud hud = new Hud();
	public Skybox skybox = new Skybox();
	public MotionBlur motionBlur = new MotionBlur();
	public Commands commands = new Commands();
	public Combat combat = new Combat();
	public World world = new World();
	public Camera camera = new Camera();
	public Performance performance = new Performance();
	public Cosmetics cosmetics = new Cosmetics();
	public SkyBlock skyblock = new SkyBlock();
	public MainMenu mainMenu = new MainMenu();
	public Updates updates = new Updates();
	public Discord discord = new Discord();
	public NowPlaying nowPlaying = new NowPlaying();
	public SlotLocks slotLocks = new SlotLocks();
	public Dungeons dungeons = new Dungeons();
	public Visuals visuals = new Visuals();

	/** Dungeon helpers added in 1.0.38 (the older ones live in {@link SkyBlock}). All off by default. */
	public enum DungeonPreset { PARTY, FLOOR_7, MINIMAL }

	public static final class DungeonLayout {
		public boolean party, score, terminals, dragons;
		public float scale = 1, opacity = .8f;
		public Map<String, Offset> offsets = new LinkedHashMap<>();

		void sanitize() {
			scale = clamp(scale, .6F, 1.5F);
			opacity = clamp(opacity, .2F, 1F);
			if (offsets == null) offsets = new LinkedHashMap<>();
			offsets.values().removeIf(java.util.Objects::isNull);
		}
	}

	public static final class Dungeons {
		public boolean partyDashboard;
		public float hudScale = 1, hudOpacity = .8F;
		public DungeonPreset preset = DungeonPreset.PARTY;
		public Map<String, DungeonLayout> layouts = new LinkedHashMap<>();
		/** Live score estimate (S / S+) from the tab list and sidebar. */
		public boolean scoreTracker = false;
		/** Say in party chat when the run reaches 270 (S) and 300 (S+). */
		public boolean scoreCallouts = false;
		/** Floor 7 / Master 7 terminals, levers and devices done per section. */
		public boolean terminalTracker = false;
		/** A HUD list of the Wither King dragons and a title when one starts spawning. */
		public boolean dragonHud = false;
		/** A cleaner Spirit Leap menu: class colours, last leap first, number keys. */
		public boolean leapMenu = false;
		/** Risky: outline starred mobs, keys and bats through walls. */
		public boolean highlightMobs = false;
		/** Risky: mark secret chests, levers, essence and items nearby, through walls. */
		public boolean secretHelper = false;
		/** Risky: highlight what to click in Floor 7 terminal menus. */
		public boolean terminalHelper = false;
		/** With the terminal helper: ignore clicks on wrong slots. */
		public boolean blockWrongClicks = false;
		/** Risky: answers for Three Weirdos, Higher or Lower (blaze), Creeper Beams and Tic Tac Toe. */
		public boolean puzzleSolvers = false;
		/** Risky: F5 Livid finder (the real Livid glows). */
		public boolean lividFinder = false;
		/** Risky: F7 devices: Simon Says order and arrow alignment clicks. */
		public boolean deviceHelper = false;
		/** Close a dungeon chest by itself right after it opens with something in it. */
		public boolean autoCloseChests = false;
	}

	/** Screen-wide looks. */
	public static final class Visuals {
		public ColorGrade colorGrade = ColorGrade.NONE;
		/** How much of the colour grade is mixed in, 0..1. */
		public float colorGradeStrength = 1.0F;
		/** A small FPS and ping graph on the HUD. */
		public boolean perfGraph = false;
		/** The sound menu buttons make. */
		public ClickSound clickSound = ClickSound.VANILLA;
		public float clickVolume = 1.0F;
	}

	/** Colour grading presets: tint, saturation, contrast, brightness and vignette. */
	public enum ColorGrade {
		NONE("None"), WARM("Warm"), COLD("Cold"), VIBRANT("Vibrant"), CINEMATIC("Cinematic"), NOIR("Noir"), SEPIA("Sepia"), DREAMY("Dreamy");

		public final String label;

		ColorGrade(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	/** Menu button sounds. VANILLA keeps Minecraft's click. */
	public enum ClickSound {
		VANILLA("Vanilla"), OFF("Off"), SOFT("Soft click"), WOOD("Wooden button"), TICK("Tick"), PLING("Pling"), BELL("Bell"), CHIME("Chime");

		public final String label;

		ClickSound(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	/** Discord Rich Presence (talks only to the Discord app on this computer). */
	public static final class Discord {
		public boolean enabled = true;
		/** The Discord application whose name and logo the profile shows; empty = presence off. */
		public String applicationId = "";
		/** Show the SkyBlock area or dungeon floor, not just "Hypixel". */
		public boolean showLocation = true;
	}

	/** Locked and bound slots of the player inventory (see dev.skyvisuals.inventory.SlotLocks). */
	public static final class SlotLocks {
		public boolean enabled = false;
		/** Locked slots: 0-8 hotbar, 9-35 the rest of the inventory. */
		public java.util.TreeSet<Integer> locked = new java.util.TreeSet<>();
		/** Bound pairs, inventory slot (9-35) to hotbar slot (0-8). */
		public java.util.TreeMap<Integer, Integer> binds = new java.util.TreeMap<>();
	}

	/** The song playing in the Spotify app on this computer, shown on the HUD. */
	public static final class NowPlaying {
		public boolean enabled = false;
		/** Keep the card up while paused (dimmed); off hides it until the music plays again. */
		public boolean showWhenPaused = true;
		/** Only pop up for a few seconds when the song changes. */
		public boolean popupOnly = false;
		/** The song's cover in place of the green tile (Linux and macOS fetch it from Spotify's image server). */
		public boolean showCover = true;
		/** Tint the card's border with the cover's main colour. */
		public boolean coverTint = true;
		public float scale = 1.0F;
	}

	/** Auto update from a published update.json (see README, "Auto update"). */
	public static final class Updates {
		public boolean enabled = true;
		/** Install downloaded updates when the game closes; off = only notify. */
		public boolean autoInstall = true;
		/** Empty = the address built into the jar. */
		public String manifestUrl = "";
	}

	/** Hit feedback. Visual only: particles and numbers are client-side effects, nothing is sent. */
	public static final class Combat {
		/** Recolor the red flash a mob shows while hurt. */
		public boolean hitColorEnabled = false;
		@JsonAdapter(HexColorAdapter.class)
		public int hitColor = 0xB2FF0000;
		/** Extra client-side particles on the mob you hit. */
		public boolean hitParticles = false;
		public HitParticle hitParticleType = HitParticle.CRIT;
		public int hitParticleCount = 8;
		/** Floating numbers from the health drop of mobs you hit (health the client already knows). */
		public boolean damageNumbers = false;
		@JsonAdapter(HexColorAdapter.class)
		public int damageNumberColor = 0xFFFF5555;
		public float damageNumberScale = 1.0F;
		public float damageNumberSeconds = 1.0F;
		/** Camera tilt when you take damage, times vanilla (0 = none). */
		public float hurtTilt = 1.0F;
		/** A softer tilt curve (eases in and out instead of snapping). */
		public boolean smoothHurtTilt = false;
		/** Particle limiter: hide some particle types and cap how many new particles start per tick. */
		public boolean particleLimiter = false;
		public int maxNewParticlesPerTick = 150;
		/** Extra sound when you hit something (a name from CustomSounds.SOUNDS). */
		public String hitSound = "NONE";
		/** Mute vanilla's player attack sounds while a hit sound is chosen. */
		public boolean replaceHitSound = false;
		/** Extra sound when you break a block. */
		/** Sound when a mob you hit dies (rune styles or simple sounds, see CustomSounds.KILL_SOUNDS). */
		public String killSound = "NONE";
		/** Mute the mob's own death sound while a kill sound is chosen. */
		public boolean replaceKillSound = true;
		public String breakSound = "NONE";
		public float soundVolume = 1.0F;
		public float soundPitch = 1.0F;
		public boolean hideExplosions = false;
		/** Comma-separated particle ids to hide, e.g. "minecraft:witch, minecraft:crit". */
		public String hiddenParticles = "";
		/** Look of the floating damage numbers (yours and, with restyleSkyBlockDamage, SkyBlock's). */
		public DamageStyle damageStyle = DamageStyle.CLASSIC;
		/** Restyle SkyBlock's own damage numbers (the floating armor stand names). */
		public boolean restyleSkyBlockDamage = false;
		/** A chat line only you see when a mob you hit dies. */
		public boolean killMessages = false;
		/** Messages separated by ";", one picked at random; {mob} is the mob's name. */
		public String killMessageList = KILL_MESSAGES;

		public static final String KILL_MESSAGES = "{mob} has been sent to the shadow realm; {mob} forgot to block; {mob} was not built for this; Another {mob} bites the dust; {mob} should have stayed in bed";
	}

	public enum DamageStyle {
		CLASSIC("Classic"), CRIT_STARS("Crit stars"), SIZE_COLORS("Colour by size");

		public final String label;

		DamageStyle(String label) {
			this.label = label;
		}
	}

	public enum HitParticle { CRIT, ENCHANTED_HIT, HEART, FLAME, SOUL_FIRE, END_ROD }

	/** Block outline, fog, weather. */
	public static final class World {
		public float selfScale = 1, playerScale = 1;
		@com.google.gson.annotations.SerializedName(value = "slayerBossScale", alternate = {"endermanBossScale"})
		public float slayerBossScale = 1;
		public boolean customOutline = false;
		@JsonAdapter(HexColorAdapter.class)
		public int outlineColor = 0xFF8E84B0;
		public float outlineWidth = 2.5F;
		public boolean outlineFill = false;
		@JsonAdapter(HexColorAdapter.class)
		public int outlineFillColor = 0x338E84B0;
		public boolean customFog = false;
		/** Multiplies the distance where fog starts and ends (above water and lava only). */
		public float fogDistance = 1.0F;
		/** With a sky preset: tint the fog toward the sky's horizon color. */
		public boolean fogMatchesSky = true;
		public boolean customFogColor = false;
		@JsonAdapter(HexColorAdapter.class)
		public int fogColor = 0xFFB0A8C8;
		public float fogColorStrength = 0.6F;
		public boolean showRain = true;
		public boolean rainSound = true;
		/** Dropped items get a soft glow box in their SkyBlock rarity colour. */
		public boolean itemDropGlow = false;
	}

	/** Zoom, freelook, fullbright and screen effect switches. Render only. */
	public static final class Camera {
		/** How many times closer the zoom key brings you (scroll while zooming changes it). */
		public float zoomFactor = 4.0F;
		public boolean zoomScroll = true;
		public boolean smoothZoom = true;
		/** Lower mouse sensitivity while zoomed so aiming stays steady. */
		public boolean zoomSensitivity = true;
		public boolean fullbright = false;
		public boolean hideNausea = false;
		public boolean hidePortalSwirl = false;
		public boolean hidePumpkin = false;
		public boolean hideBlindness = false;
		public boolean hideDarkness = false;
		/** Height of the burning overlay; 1 = vanilla, 0 = hidden. */
		public float fireHeight = 1.0F;
		public boolean lowHealthWarning = false;
		/** Health fraction at or below which the warning shows. */
		public float lowHealthThreshold = 0.3F;
	}

	/**
	 * Render culling on top of vanilla (each one only ever skips drawing something; nothing is replaced). 0 = off for
	 * every distance. Players are never hidden.
	 */
	public static final class Performance {
		public int armorStandDistance = 0;
		public int entityDistance = 0;
		public int nameTagDistance = 0;
		public int blockEntityDistance = 0;
		/** Skip invisible armor stands that hold nothing and show no name (nothing visible to draw). */
		public boolean skipEmptyArmorStands = false;
		/** FPS cap while the game window is in the background; 0 = off. Not used when Dynamic FPS is installed. */
		public int backgroundFps = 0;
		/** Only the nearest N armor stands are drawn; 0 = all. */
		public int maxArmorStands = 0;
		/** Per-area render distance, fog and particle budget (Hub and dungeons). */
		public boolean areaTweaks = false;
		/** Render distance in chunks there; 0 = leave yours. */
		public int hubRenderDistance = 0;
		public int dungeonRenderDistance = 0;
		/** Fog distance multiplier there. */
		public float hubFog = 1.0F;
		public float dungeonFog = 1.0F;
		/** New particles per tick there; 0 = no extra limit. */
		public int hubParticles = 0;
		public int dungeonParticles = 0;
	}

	/** SkyBlock helpers. They read what the client already shows; see HYPIXEL.md before using them. */
	public static final class SkyBlock {
		public boolean sessionTracker;
		public boolean etherWarp = false;
		@JsonAdapter(HexColorAdapter.class)
		public int etherWarpColor = 0xFF55FFAA;
		@JsonAdapter(HexColorAdapter.class)
		public int etherWarpInvalidColor = 0xFFFF5555;
		public boolean etherWarpFill = true;
		/** Command per shortcut key (one press = one command). */
		public java.util.List<String> shortcuts = new java.util.ArrayList<>(java.util.List.of(
			"/wardrobe", "/pets", "/storage", "/equipment", "/craft", "/enderchest", "/sbmenu", "/warp hub"));
		/** Cooldown sweep over hotbar items with a SkyBlock ability (read from lore, action bar and chat). */
		public boolean abilityCooldowns = false;
		public boolean abilityCooldownText = true;
		public boolean beaconHelper = false;
		@JsonAdapter(HexColorAdapter.class)
		public int beaconColor = 0xFFFF55FF;
		public boolean beaconAlert = true;
		public boolean slayerTracker = false;
		public boolean slayerHealth, slayerCompact, slayerPing, slayerQuestOnly;
		public boolean slayerTimer = true, slayerDistance = true, slayerHints = true, slayerDps = true;
		public float slayerScale = 1, slayerOpacity = .85F;
		/** Look up players who join your Party Finder group and show their stats in chat, only to you. */
		public boolean partyFinderStats = false;
		/** A giant "Job Application" picture over the relic altar in the Floor 7 / Master Mode 7 Wither King room. */
		public boolean relicJobSign = true;
		/** Necron's resignation letter floating above him while he dies (Floor 7 / Master Mode 7). */
		public boolean necronNotice = true;
		/** Wither King room: dragon statue outlines and spawn countdowns. */
		public boolean dragonTimers = true;
		/** Floor 6 / Master Mode 6: respawn countdown over each dead terracotta. */
		public boolean terracottaTimers = true;
		/** Your own names for items, shown only on your screen. Key: the SkyBlock item uuid, else item id and name. */
		public boolean itemRenames = false;
		public Map<String, String> itemNames = new LinkedHashMap<>();
		/** A key that copies the hovered item's tooltip to the clipboard as a picture. */
		public boolean tooltipCopy = false;
		/** Risky: Mythological Ritual: a guess line from each Ancestral Spade use, and where two lines cross. */
		public boolean dianaHelper = false;
	}

	public static final int SHORTCUT_COUNT = 8;

	/** Custom title screen. */
	public static final class MainMenu {
		public boolean enabled = true;
		/**
		 * The Join button joins the multiplayer list entry with this address (its saved settings included), or the
		 * address itself when the list has no such entry. Empty hides the button.
		 */
		public String quickJoinServer = dev.skyvisuals.ui.QuickJoin.DEFAULT_SERVER;
		/** Button text after "Join"; empty uses the server list name. */
		public String quickJoinName = "Hypixel";
		public boolean showVanillaButton = true;
	}

	/** Offset of a HUD element from its normal place, in GUI pixels. */
	public static final class Offset {
		public int x;
		public int y;

		public Offset() {}

		public Offset(int x, int y) {
			this.x = x;
			this.y = y;
		}
	}

	public enum PaletteSlot { LAGOON, ORCHID, EMBER }

	public static final class Palette {
		@JsonAdapter(HexColorAdapter.class) public int accent = 0xFF52E5CA;
		@JsonAdapter(HexColorAdapter.class) public int top = 0xFF12313D;
		@JsonAdapter(HexColorAdapter.class) public int bottom = 0xFF111328;
		public float opacity = .95F;

		public Palette() {}
		Palette(int accent, int top, int bottom) {
			this.accent = accent;
			this.top = top;
			this.bottom = bottom;
		}
	}

	public static final class Theme {
		public boolean custom;
		public PaletteSlot slot = PaletteSlot.LAGOON;
		public Palette lagoon = new Palette();
		public Palette orchid = new Palette(0xFFE9A4FF, 0xFF352047, 0xFF16132A);
		public Palette ember = new Palette(0xFFFFAF70, 0xFF41202A, 0xFF191526);

		public Palette palette() { return palette(slot); }

		public Palette palette(PaletteSlot slot) {
			return switch (slot) {
				case LAGOON -> lagoon;
				case ORCHID -> orchid;
				case EMBER -> ember;
			};
		}

		/** One of {@code ThemePalette} names. Choosing a theme copies its colors into the color options below. */
		public String name = "SUNSET";
	}

	public enum OpenMotion {
		SLIDE, POP, FADE;

		public float scale(float progress) {
			return switch (this) {
				case SLIDE -> .96F + .04F * progress;
				case POP -> .78F + .22F * progress + .1F * (float) Math.sin(progress * Math.PI);
				case FADE -> 1;
			};
		}

		public float offset(float progress) { return this == SLIDE ? 18 * (1 - progress) : 0; }
		public int shade(float progress) { return (int) ((1 - progress) * (this == FADE ? 210 : 100)) << 24; }
	}

	public static final class Animations {
		public float menuSeconds = .22F;
		public OpenMotion inventoryMotion = OpenMotion.SLIDE;
		public OpenMotion chestMotion = OpenMotion.POP;
		public boolean animateChests = true;
		/** A new swing never restarts the one that is playing; a request in its second half queues at most one more. Visual only. */
		public boolean smoothSwing = true;
		/** Item name popup above custom hotbars (fade + slide up). */
		public boolean namePopup = true;
		public float namePopupFadeIn = 0.3F;
		public float namePopupHold = 0.5F;
		public float namePopupFadeOut = 0.3F;
		/** Selection highlight slides between slots on custom hotbars. */
		public boolean hotbarScroll = true;
		public float hotbarScrollSeconds = 0.15F;
		/** Inventories fade in and slide open. */
		public boolean inventoryOpen = false;
		public float inventoryOpenSeconds = 0.18F;
		/** Hovered inventory slot drawn as a rounded highlight in the theme accent. */
		public boolean themedSlotHighlight = false;
	}

	/**
	 * Party !commands, answered automatically when enabled (off by default). Replies are rate-limited and spaced out.
	 */
	public static final class Commands {
		public boolean enabled = false;
		/** Regex with named groups {@code name} and {@code msg}, matched against party chat lines. */
		public String partyMessagePattern = "^Party > (?:\\[[^\\]]+\\] ?)?(?<name>[A-Za-z0-9_]{1,16}): (?<msg>.*)$";
		public boolean cardTps = true;
		public boolean cardWarp = true;
		public boolean cardDowntime = true;
		public boolean downtimeBanner = true;
		/** At the end of a run with !dt requests: post "Down time needed by name : reason" in party chat. Auto requeue is skipped either way. */
		public boolean downtimeAnnounce = true;
		public boolean cardFloors = true;
		public boolean cardMasterFloors = true;
		public boolean cardKuudra = true;
		public boolean cardStats = true;
		public String warpCommand = "/p warp";
		public String tpsMessage = "/pc TPS: {tps}";
		public String requeueCommand = "/instancerequeue";
		/** Sends {@link #requeueCommand} by itself when a dungeon or Kuudra run ends. */
		public boolean autoRequeue = true;
		public float autoRequeueDelaySeconds = 3.0F;
		public String statsMessage = STATS_MESSAGE;
		/** Instance commands, keyed f1..f7, m1..m7, k1..k5. Editable; verified against the SkyBlock wiki 2026-11. */
		public Map<String, String> instanceCommands = defaultInstanceCommands();
		public boolean whitelistEnabled = false;
		/** Comma-separated player names allowed to create cards when the whitelist is on. */
		public String whitelist = "";
		/** Minimum time between any two handled requests. */
		public float globalCooldownSeconds = 1.0F;
		/** Minimum time between two requests from the same player. */
		public float perPlayerCooldownSeconds = 3.0F;
		/** Minimum time between two messages/commands the mod sends. */
		public float minSendIntervalSeconds = 0.6F;
		/** The user's own Hypixel API key, used for !stats lookups. */
		public String hypixelApiKey = "";

		public static final String STATS_MESSAGE = "/pc [Stats] {name} > Cata {cata} | Skill Avg {skillAvg} | {profile}";
		/** The reply before 1.0.33; still-default configs are moved to {@link #STATS_MESSAGE}. */
		static final String OLD_STATS_MESSAGE = "/pc {name}: Catacombs {cata} | Skill avg {skillAvg}";

		public static final String[] NUMBERS = {"ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN"};
		public static final String[] KUUDRA_TIERS = {"NORMAL", "HOT", "BURNING", "FIERY", "INFERNAL"};

		public static Map<String, String> defaultInstanceCommands() {
			Map<String, String> m = new LinkedHashMap<>();
			for (int i = 0; i < 7; i++) m.put("f" + (i + 1), "/joininstance CATACOMBS_FLOOR_" + NUMBERS[i]);
			for (int i = 0; i < 7; i++) m.put("m" + (i + 1), "/joininstance MASTER_CATACOMBS_FLOOR_" + NUMBERS[i]);
			for (int i = 0; i < 5; i++) m.put("k" + (i + 1), "/joininstance KUUDRA_" + KUUDRA_TIERS[i]);
			return m;
		}
	}

	/** Cosmetics on your own player, visible only to you. */
	public static final class Cosmetics {
		public String cape = "NONE";
		/** Cloth physics for the cape (it flows and swings) instead of the stiff vanilla cape. */
		public boolean clothPhysics = true;
		/** 0..1, how much the cloth resists folding. */
		public float capeStiffness = 0.5F;
		public String wings = "NONE";
		public float wingSize = 1.0F;
		public float wingSpeed = 1.0F;
		public boolean wingsGlow = false;
		public boolean halo = false;
		/** Accessory ids (see dev.skyvisuals.cosmetics.Accessories), "NONE" for none. */
		public String hat = "NONE";
		public String back = "NONE";
		public String shoulder = "NONE";
		/** A second name line above your head (third person); empty for none. */
		public String lore = "";
		/** A small pet that follows you, only on your screen (an entity type id path, or NONE). */
		public String pet = "NONE";
		/** Particles behind you while you move, only on your screen. */
		public String trail = "NONE";
		public int loreColor = 0xFFFFC94D;
	}

	/** One HUD sprite slot. */
	public static final class SpriteSlot {
		public String file = "";
		public float scale = 1.0F;
		public float speed = 1.0F;
	}

	/** Item groups that can have their own animation profile. */
	public enum ItemKind { SWORD, BOW, TOOL, OTHER }

	/** Held item size, position and visual swing speed. */
	public static final class ItemProfile {
		public float scale = 1.0F;
		public float x = 0.0F;
		public float y = 0.0F;
		public float z = 0.0F;
		public float swingSpeed = 1.0F;

		public ItemProfile() {}

		public ItemProfile(float scale, float x, float y, float z, float swingSpeed) {
			this.scale = scale;
			this.x = x;
			this.y = y;
			this.z = z;
			this.swingSpeed = swingSpeed;
		}
	}

	public static final class ItemAnimation {
		public float itemScale = 1.0F;
		public float itemOffsetX = 0.0F;
		public float itemOffsetY = 0.0F;
		public float itemOffsetZ = 0.0F;
		/** Visual swing speed only. Never touches the real attack speed or cooldown. */
		public float swingSpeedMultiplier = 1.0F;
		/** When true the first-person swing animation ignores haste's visual speed-up. Visual only. */
		public boolean ignoreHaste = false;
		public float equipSpeedMultiplier = 1.0F;
		public boolean bobbing = true;
		public boolean sway = true;
		/** 1.7-style blockhit look: holding use with a sword shows the old block pose, and swings play inside it. */
		public boolean blockhit = false;
		/** Minimal swing: the item only tips forward around the hand; the arm does not move across the screen. Visual only. */
		public boolean minimalSwing = false;
		/** How far the minimal swing tips the item (1 = the vanilla swing angle). */
		public float minimalSwingStrength = 1.0F;
		/** Don't draw the hand when nothing is held. */
		public boolean hideEmptyHand = false;
		/** Don't draw the off-hand item (totems, shields, maps in the left hand). */
		public boolean hideOffhand = false;
		/** Keep the hand up after a hit instead of dipping while the attack cooldown recharges. Visual only. */
		public boolean noCooldownDip = false;
		/** Use the sword / bow / tool profiles below instead of the global size, position and swing speed for those items. */
		public boolean perItem = false;
		public ItemProfile sword = new ItemProfile();
		public ItemProfile bow = new ItemProfile();
		public ItemProfile tool = new ItemProfile();
		/** Last preset applied (see {@code SwingPresets}); values stay editable afterwards. */
		public String preset = "VANILLA";

		public boolean isVanilla() {
			return itemScale == 1.0F && itemOffsetX == 0.0F && itemOffsetY == 0.0F && itemOffsetZ == 0.0F
				&& swingSpeedMultiplier == 1.0F && !ignoreHaste && equipSpeedMultiplier == 1.0F && bobbing && sway && !blockhit && !minimalSwing && !hideEmptyHand && !hideOffhand && !perItem && !noCooldownDip;
		}

		/** Size, position and swing speed for one kind of item: its own profile when per-item is on, else the global values. */
		public ItemProfile profile(ItemKind kind) {
			if (perItem) {
				switch (kind) {
					case SWORD: return sword;
					case BOW: return bow;
					case TOOL: return tool;
					default: break;
				}
			}
			return new ItemProfile(itemScale, itemOffsetX, itemOffsetY, itemOffsetZ, swingSpeedMultiplier);
		}
	}

	public static final class Chat {
		public boolean backgroundEnabled = false;
		@JsonAdapter(HexColorAdapter.class)
		public int backgroundColor = 0xFF1E1F24;
		public float backgroundOpacity = 0.85F;
		@JsonAdapter(HexColorAdapter.class)
		public int borderColor = 0x33FFFFFF;
		@JsonAdapter(HexColorAdapter.class)
		public int accentColor = 0xFF5B5470;
		public int cornerRadius = 10;
		public int messageSpacing = 0;
		/** One of {@link FontPresets#NAMES}. */
		public String fontFamily = FontPresets.DEFAULT;
		/** Path relative to {@code config/skyvisuals/}; used when fontFamily is "custom". */
		public String customFontPath = "fonts/custom.ttf";
		public boolean textShadow = true;
		/** Vanilla keeps unfocused messages for 10 seconds. */
		public float fadeOutSeconds = 10.0F;
		/** 0 = use the vanilla chat width/height options. */
		public int chatWidth = 0;
		public int chatHeight = 0;
		public boolean timestamps = false;
		/** Keep up to 20,000 messages instead of vanilla's 100, so old lines are not dropped. */
		public boolean unlimitedHistory = true;
		public boolean roundedInput = false;
		public boolean tabsEnabled = false;
		/** Typing in the Party / Guild / Messages tab sends to that chat (/pc, /gc, /msg). */
		public boolean tabsSendToChannel = true;
		/** Right-click a chat line (chat open) to copy it. */
		public boolean copyOnRightClick = true;
		/** Ctrl+F with chat open: type to show only matching lines. */
		public boolean chatSearch = false;
		/** Click a player name in chat (chat open) for a small menu: party invite, message, profile, ignore. */
		public boolean nameMenu = false;
		/** Replace emote shortcuts (o/, :shrug:, &lt;3 ...) in messages you send with the MVP++ emote text. */
		public boolean emotes = false;
		/** Your own emotes: {@code shortcut=text; shortcut=text}. */
		public String customEmotes = "";
		/** Repeated identical lines become one line with a (xN) counter. */
		public boolean collapseDuplicates = false;
		public boolean highlightKeywords = false;
		/** Comma-separated; {name} is your own name. Case-insensitive. */
		public String keywords = "{name}, RNG";
		@JsonAdapter(HexColorAdapter.class)
		public int highlightColor = 0xFFFFD45C;
		public boolean highlightSound = true;
		/** Hovering an image link (chat open) shows the image. Downloads it from that link. */
		public boolean imagePreviews = false;
		/** Chat filters: matching lines are not shown (they still arrive). */
		public boolean filterAfk = false;
		public boolean filterLobbyJoins = false;
		public boolean filterAbilityCooldown = false;
		public boolean filterAbilityDamage = false;
		public boolean filterBlocksInWay = false;
		/** Your own filter: a regex matched against the plain line text. Empty = off. */
		public String customFilter = "";
		public String messagesPattern = "^(From|To) .*";
		public String partyPattern = "^Party > .*";
		public String guildPattern = "^Guild > .*";
	}

	public enum HotbarStyle { VANILLA, ROUNDED, MINIMAL, BAR }

	public enum StatStyle { VANILLA, NUMERIC, BAR, DISABLED }

	public static final class Hud {
		public HotbarStyle hotbarStyle = HotbarStyle.VANILLA;
		public float hotbarScale = 1.0F;
		public float hotbarOpacity = 0.85F;
		public int hotbarOffsetX = 0;
		public int hotbarOffsetY = 0;
		@JsonAdapter(HexColorAdapter.class)
		public int hotbarBackgroundColor = 0xFF1E1F24;
		@JsonAdapter(HexColorAdapter.class)
		public int selectedSlotColor = 0xFF5B5470;
		@JsonAdapter(HexColorAdapter.class)
		public int borderColor = 0x55E6E6EA;
		public float selectedSlotScale = 1.0F;
		public int cornerRadius = 10;
		public boolean showSlotNumbers = false;
		public StatStyle healthStyle = StatStyle.VANILLA;
		public StatStyle hungerStyle = StatStyle.VANILLA;
		public String hudFontFamily = FontPresets.DEFAULT;
		/** HUD editor: element id to offset from its normal place. Missing = not moved. */
		public Map<String, Offset> layout = new LinkedHashMap<>();
		/** Titles and subtitles in a themed panel. */
		public boolean themedTitles = false;
		/** The action bar line (SkyBlock health/mana) in a themed pill. */
		public boolean themedActionBar = false;
		/** Soft glow behind items, colored by the SkyBlock rarity in their lore. */
		public boolean rarityBackgrounds = false;
		public boolean rarityInHotbar = true;
		public boolean rarityIncludeCommon = false;
		public float rarityOpacity = 0.5F;
		/** GUI scale for inventories and chests (0 = same as the game). */
		public int inventoryScale = 0;
		/** The dancing CaseOh on the HUD (frames bundled in the mod). */
		/** Toasts for alerts (mentions, friends, auctions, downtime, dragons) and a list on a key. */
		public boolean notifications = false;
		/** "Friend > Name joined." as a toast. */
		public boolean friendToasts = false;
		/** Sidebar without blank filler, the date / server line and the website line. */
		public boolean compactScoreboard = false;
		/** A cleaner tab list: rounded panel, tidy columns, ping bars, class badges in dungeons. */
		public boolean cleanTabList = false;
		/** Player name tags in their tab list (rank) colours with a ping marker. */
		public boolean betterNametags = false;
		public boolean caseoh = false;
		public float caseohScale = 1.0F;
		public float caseohFps = 12.0F;
		/** Your own HUD animations (see HudSprites): four slots, each a GIF or frame folder from config/skyvisuals/sprites. */
		public java.util.List<SpriteSlot> sprites = new java.util.ArrayList<>(java.util.List.of(new SpriteSlot(), new SpriteSlot(), new SpriteSlot(), new SpriteSlot()));
	}

	public enum SkyboxMode {
		STATIC, FRAME_SEQUENCE, SCROLL, DAY_NIGHT_BLEND,
		/** A built-in generated sky, see {@link SkyPreset}. "SUNSET_CLOUDS" is accepted from version-1 configs. */
		@com.google.gson.annotations.SerializedName(value = "PRESET", alternate = "SUNSET_CLOUDS") PRESET
	}

	/** How a sky image is laid out. AUTO: 3:2 images are a resource-pack face grid, everything else a 2:1 panorama. */
	public enum ImageLayout { AUTO, PANORAMA, GRID_3X2 }

	/** Built-in skies, all generated in the shader (no bundled images). */
	public enum SkyPreset { SUNSET_CLOUDS, NIGHT_STARFIELD, AURORA, OVERCAST_STORM, DESERT_DUSK, MORNING_MIST, NEBULA }

	/** One sky definition. Used for the global sky and for each dimension override. */
	public static class SkyboxSettings {
		/** For an override: false keeps the vanilla sky in that dimension. Ignored on the global sky. */
		public boolean enabled = true;
		public SkyboxMode mode = SkyboxMode.PRESET;
		public SkyPreset preset = SkyPreset.SUNSET_CLOUDS;
		public String staticImagePath = "skyboxes/panorama.png";
		public String frameFolderPath = "skyboxes/frames";
		public float frameRate = 10.0F;
		public float scrollSpeedX = 0.0F;
		public float scrollSpeedY = 0.0F;
		public float rotationSpeed = 0.0F;
		public String dayImagePath = "skyboxes/day.png";
		public String nightImagePath = "skyboxes/night.png";
		public float brightness = 1.0F;
		@JsonAdapter(HexColorAdapter.class)
		public int tint = 0xFFFFFFFF;
		public boolean drawSunMoonStars = true;
		/** Preset mode: fade to {@link #nightPreset} as the sun sets, and back at sunrise. */
		/** Layout of the sky images (static, scroll, frames, day/night). */
		public ImageLayout imageLayout = ImageLayout.AUTO;
		public boolean dayNightTransition = false;
		public SkyPreset nightPreset = SkyPreset.NIGHT_STARFIELD;

		public void copyFrom(SkyboxSettings o) {
			imageLayout = o.imageLayout;
			dayNightTransition = o.dayNightTransition;
			nightPreset = o.nightPreset;
			enabled = o.enabled;
			mode = o.mode;
			preset = o.preset;
			staticImagePath = o.staticImagePath;
			frameFolderPath = o.frameFolderPath;
			frameRate = o.frameRate;
			scrollSpeedX = o.scrollSpeedX;
			scrollSpeedY = o.scrollSpeedY;
			rotationSpeed = o.rotationSpeed;
			dayImagePath = o.dayImagePath;
			nightImagePath = o.nightImagePath;
			brightness = o.brightness;
			tint = o.tint;
			drawSunMoonStars = o.drawSunMoonStars;
		}
	}

	public static final class Skybox extends SkyboxSettings {
		public Skybox() {
			enabled = false;
		}

		/** Cap for preloaded frame-sequence frames, in MiB of decoded RGBA. */
		public int maxFrameMemoryMb = 256;
		/** Dimension id (e.g. "minecraft:the_end") to sky settings. */
		public Map<String, SkyboxSettings> dimensionOverrides = new LinkedHashMap<>();
	}

	public static final class MotionBlur {
		public boolean enabled = false;
		public float strength = 0.5F;
		public int samples = 8;
	}

	/** Clamp every value into its documented range and replace nulls left by hand-edited JSON. */
	public SkyVisualsConfig sanitize() {
		if (theme == null) theme = new Theme();
		if (theme.name == null) theme.name = "SUNSET";
		if (theme.slot == null) theme.slot = PaletteSlot.LAGOON;
		if (theme.lagoon == null) theme.lagoon = new Palette();
		if (theme.orchid == null) theme.orchid = new Theme().orchid;
		if (theme.ember == null) theme.ember = new Theme().ember;
		for (Palette p : new Palette[]{theme.lagoon, theme.orchid, theme.ember}) p.opacity = clamp(p.opacity, .5F, 1F);
		if (animations == null) animations = new Animations();
		if (animations.inventoryMotion == null) animations.inventoryMotion = OpenMotion.SLIDE;
		if (animations.chestMotion == null) animations.chestMotion = OpenMotion.POP;
		animations.menuSeconds = clamp(animations.menuSeconds, 0, .6F);
		if (commands == null) commands = new Commands();
		if (itemAnimation == null) itemAnimation = new ItemAnimation();
		if (chat == null) chat = new Chat();
		if (hud == null) hud = new Hud();
		if (skybox == null) skybox = new Skybox();
		if (motionBlur == null) motionBlur = new MotionBlur();
		if (combat == null) combat = new Combat();
		if (world == null) world = new World();
		world.selfScale = clamp(world.selfScale, .25F, 1F);
		world.playerScale = clamp(world.playerScale, .25F, 1F);
		world.slayerBossScale = clamp(world.slayerBossScale, .25F, 2F);
		if (skyblock == null) skyblock = new SkyBlock();
		skyblock.slayerScale = clamp(skyblock.slayerScale, .6F, 1.5F);
		skyblock.slayerOpacity = clamp(skyblock.slayerOpacity, .2F, 1F);
		if (mainMenu == null) mainMenu = new MainMenu();
		if (cosmetics == null) cosmetics = new Cosmetics();
		// wings that are no longer in the mod (the old flat and designed sets) fall back to none
		if (cosmetics.wings == null || !dev.skyvisuals.cosmetics.Cosmetics.WINGS.contains(cosmetics.wings)) cosmetics.wings = "NONE";
		// hats that are no longer in the mod (the old built-in and designed sets) fall back to none
		if (cosmetics.hat == null || !"NONE".equals(cosmetics.hat) && (dev.skyvisuals.cosmetics.DesignModels.get(cosmetics.hat) == null
			|| dev.skyvisuals.cosmetics.DesignModels.get(cosmetics.hat).slot() != dev.skyvisuals.cosmetics.DesignModels.Slot.HEAD)) cosmetics.hat = "NONE";
		if (cosmetics.back == null) cosmetics.back = "NONE";
		if (cosmetics.shoulder == null) cosmetics.shoulder = "NONE";
		if (cosmetics.lore == null) cosmetics.lore = "";
		if (cosmetics.lore.length() > 48) cosmetics.lore = cosmetics.lore.substring(0, 48);
		if (updates == null) updates = new Updates();
		if (discord == null) discord = new Discord();
		if (slotLocks == null) slotLocks = new SlotLocks();
		if (dungeons == null) dungeons = new Dungeons();
		if (dungeons.preset == null) dungeons.preset = DungeonPreset.PARTY;
		if (dungeons.layouts == null) dungeons.layouts = new LinkedHashMap<>();
		dungeons.layouts.values().removeIf(java.util.Objects::isNull);
		dungeons.layouts.values().forEach(DungeonLayout::sanitize);
		dungeons.hudScale = clamp(dungeons.hudScale, .6F, 1.5F);
		dungeons.hudOpacity = clamp(dungeons.hudOpacity, .2F, 1F);
		if (visuals == null) visuals = new Visuals();
		if (visuals.colorGrade == null) visuals.colorGrade = ColorGrade.NONE;
		if (visuals.clickSound == null) visuals.clickSound = ClickSound.VANILLA;
		visuals.clickVolume = Math.clamp(visuals.clickVolume, 0.0F, 1.0F);
		if (skyblock.itemNames == null) skyblock.itemNames = new LinkedHashMap<>();
		skyblock.itemNames.values().removeIf(v -> v == null || v.isBlank());
		if (combat.damageStyle == null) combat.damageStyle = DamageStyle.CLASSIC;
		if (combat.killMessageList == null) combat.killMessageList = Combat.KILL_MESSAGES;
		if (cosmetics.pet == null) cosmetics.pet = "NONE";
		if (cosmetics.trail == null) cosmetics.trail = "NONE";
		performance.maxArmorStands = Math.max(0, performance.maxArmorStands);
		visuals.colorGradeStrength = clamp(visuals.colorGradeStrength, 0F, 1F);
		if (slotLocks.locked == null) slotLocks.locked = new java.util.TreeSet<>();
		if (slotLocks.binds == null) slotLocks.binds = new java.util.TreeMap<>();
		dev.skyvisuals.inventory.SlotLocks.clean(slotLocks.locked, slotLocks.binds);
		if (nowPlaying == null) nowPlaying = new NowPlaying();
		nowPlaying.scale = clamp(nowPlaying.scale, 0.5F, 2.0F);
		if (discord.applicationId == null) discord.applicationId = "";
		if (updates.manifestUrl == null) updates.manifestUrl = "";

		Combat cb = combat;
		if (cb.hitParticleType == null) cb.hitParticleType = HitParticle.CRIT;
		cb.hitParticleCount = clamp(cb.hitParticleCount, 1, 40);
		cb.damageNumberScale = clamp(cb.damageNumberScale, 0.3F, 4.0F);
		cb.damageNumberSeconds = clamp(cb.damageNumberSeconds, 0.2F, 5.0F);
		cb.hurtTilt = clamp(cb.hurtTilt, 0.0F, 1.0F);
		cb.maxNewParticlesPerTick = clamp(cb.maxNewParticlesPerTick, 0, 2000);
		if (cb.hiddenParticles == null) cb.hiddenParticles = "";

		World w = world;
		w.outlineWidth = clamp(w.outlineWidth, 0.5F, 10.0F);
		w.fogDistance = clamp(w.fogDistance, 0.25F, 8.0F);
		w.fogColorStrength = clamp(w.fogColorStrength, 0.0F, 1.0F);

		SkyBlock sb = skyblock;
		if (sb.shortcuts == null) sb.shortcuts = new java.util.ArrayList<>();
		sb.shortcuts.replaceAll(v -> v == null ? "" : v);
		java.util.List<String> defaults = new SkyBlock().shortcuts;
		while (sb.shortcuts.size() < SHORTCUT_COUNT) sb.shortcuts.add(defaults.get(sb.shortcuts.size()));
		while (sb.shortcuts.size() > SHORTCUT_COUNT) sb.shortcuts.removeLast();

		if (mainMenu.quickJoinServer == null) mainMenu.quickJoinServer = "";
		if (mainMenu.quickJoinName == null) mainMenu.quickJoinName = "";

		ItemAnimation a = itemAnimation;
		a.itemScale = clamp(a.itemScale, 0.2F, 3.0F);
		a.itemOffsetX = clamp(a.itemOffsetX, -2.0F, 2.0F);
		a.itemOffsetY = clamp(a.itemOffsetY, -2.0F, 2.0F);
		a.itemOffsetZ = clamp(a.itemOffsetZ, -2.0F, 2.0F);
		a.swingSpeedMultiplier = clamp(a.swingSpeedMultiplier, 0.1F, 5.0F);
		a.equipSpeedMultiplier = clamp(a.equipSpeedMultiplier, 0.1F, 5.0F);
		if (a.preset == null) a.preset = "VANILLA";

		Chat c = chat;
		c.backgroundOpacity = clamp(c.backgroundOpacity, 0.0F, 1.0F);
		c.cornerRadius = clamp(c.cornerRadius, 0, 20);
		c.messageSpacing = clamp(c.messageSpacing, 0, 10);
		c.fontFamily = FontPresets.normalize(c.fontFamily);
		if (c.customFontPath == null) c.customFontPath = "";
		c.fadeOutSeconds = clamp(c.fadeOutSeconds, 0.5F, 120.0F);
		c.chatWidth = c.chatWidth <= 0 ? 0 : clamp(c.chatWidth, 40, 1000);
		c.chatHeight = c.chatHeight <= 0 ? 0 : clamp(c.chatHeight, 20, 1000);
		if (c.messagesPattern == null) c.messagesPattern = "";
		if (c.partyPattern == null) c.partyPattern = "";
		if (c.guildPattern == null) c.guildPattern = "";

		Hud h = hud;
		if (h.hotbarStyle == null) h.hotbarStyle = HotbarStyle.VANILLA;
		if (h.healthStyle == null) h.healthStyle = StatStyle.VANILLA;
		if (h.hungerStyle == null) h.hungerStyle = StatStyle.VANILLA;
		h.hotbarScale = clamp(h.hotbarScale, 0.5F, 2.0F);
		h.hotbarOpacity = clamp(h.hotbarOpacity, 0.0F, 1.0F);
		h.hotbarOffsetX = clamp(h.hotbarOffsetX, -500, 500);
		h.hotbarOffsetY = clamp(h.hotbarOffsetY, -500, 500);
		h.selectedSlotScale = clamp(h.selectedSlotScale, 0.8F, 1.5F);
		h.cornerRadius = clamp(h.cornerRadius, 0, 12);
		h.hudFontFamily = FontPresets.normalize(h.hudFontFamily);
		if (h.layout == null) h.layout = new LinkedHashMap<>();
		h.layout.remove("pet");
		h.layout.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null);
		h.layout.values().forEach(o -> {
			o.x = clamp(o.x, -4000, 4000);
			o.y = clamp(o.y, -4000, 4000);
		});
		if (c.keywords == null) c.keywords = "";
		if (c.customFilter == null) c.customFilter = "";
		h.rarityOpacity = clamp(h.rarityOpacity, 0.05F, 1.0F);
		h.caseohScale = clamp(h.caseohScale, 0.25F, 4.0F);
		h.caseohFps = clamp(h.caseohFps, 1.0F, 60.0F);

		Skybox s = skybox;
		sanitizeSky(s);
		s.maxFrameMemoryMb = clamp(s.maxFrameMemoryMb, 16, 2048);
		if (s.dimensionOverrides == null) s.dimensionOverrides = new LinkedHashMap<>();
		s.dimensionOverrides.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null);
		s.dimensionOverrides.values().forEach(SkyVisualsConfig::sanitizeSky);

		MotionBlur m = motionBlur;
		m.strength = clamp(m.strength, 0.0F, 1.0F);
		m.samples = clamp(m.samples, 2, 16);

		Animations an = animations;
		an.namePopupFadeIn = clamp(an.namePopupFadeIn, 0.0F, 2.0F);
		an.namePopupHold = clamp(an.namePopupHold, 0.0F, 10.0F);
		an.namePopupFadeOut = clamp(an.namePopupFadeOut, 0.0F, 2.0F);
		an.hotbarScrollSeconds = clamp(an.hotbarScrollSeconds, 0.01F, 1.0F);
		an.inventoryOpenSeconds = clamp(an.inventoryOpenSeconds, 0.05F, 1.0F);

		Commands cm = commands;
		if (cm.instanceCommands == null) cm.instanceCommands = new LinkedHashMap<>();
		Commands.defaultInstanceCommands().forEach(cm.instanceCommands::putIfAbsent);
		cm.instanceCommands.replaceAll((k, v) -> v == null ? "" : v);
		if (cm.partyMessagePattern == null) cm.partyMessagePattern = new Commands().partyMessagePattern;
		if (cm.warpCommand == null) cm.warpCommand = "";
		if (cm.tpsMessage == null) cm.tpsMessage = "";
		if (cm.requeueCommand == null) cm.requeueCommand = "";
		cm.autoRequeueDelaySeconds = clamp(cm.autoRequeueDelaySeconds, 0.0F, 30.0F);
		if (cm.statsMessage == null) cm.statsMessage = "";
		if (cm.statsMessage.equals(Commands.OLD_STATS_MESSAGE)) cm.statsMessage = Commands.STATS_MESSAGE;
		if (cm.whitelist == null) cm.whitelist = "";
		if (cm.hypixelApiKey == null) cm.hypixelApiKey = "";
		cm.globalCooldownSeconds = clamp(cm.globalCooldownSeconds, 0.0F, 60.0F);
		cm.perPlayerCooldownSeconds = clamp(cm.perPlayerCooldownSeconds, 0.0F, 300.0F);
		cm.minSendIntervalSeconds = clamp(cm.minSendIntervalSeconds, 0.2F, 5.0F);
		version = CURRENT_VERSION;
		return this;
	}

	private static void sanitizeSky(SkyboxSettings s) {
		if (s.mode == null) s.mode = SkyboxMode.PRESET;
		if (s.preset == null) s.preset = SkyPreset.SUNSET_CLOUDS;
		if (s.nightPreset == null) s.nightPreset = SkyPreset.NIGHT_STARFIELD;
		if (s.imageLayout == null) s.imageLayout = ImageLayout.AUTO;
		if (s.staticImagePath == null) s.staticImagePath = "";
		if (s.frameFolderPath == null) s.frameFolderPath = "";
		if (s.dayImagePath == null) s.dayImagePath = "";
		if (s.nightImagePath == null) s.nightImagePath = "";
		s.frameRate = clamp(s.frameRate, 0.1F, 120.0F);
		s.scrollSpeedX = clamp(s.scrollSpeedX, -2.0F, 2.0F);
		s.scrollSpeedY = clamp(s.scrollSpeedY, -2.0F, 2.0F);
		s.rotationSpeed = clamp(s.rotationSpeed, -90.0F, 90.0F);
		s.brightness = clamp(s.brightness, 0.0F, 2.0F);
	}

	public static float clamp(float v, float min, float max) {
		if (Float.isNaN(v)) return min;
		return Math.max(min, Math.min(max, v));
	}

	public static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}
}
