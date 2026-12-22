# Sky Visuals

A client-side Fabric mod for Minecraft Java Edition **26.2**: customizable first-person item animations (with
one-click presets and a 1.7 blockhit look), hit feedback, a restyled chat (copy, duplicate collapsing, keyword
highlights, image previews), a remodeled HUD/hotbar with a drag-and-drop layout editor, themed titles and a custom main
menu, block outline / fog / rain options, custom skyboxes (static, animated, day/night, and seven generated presets that
can fade into a night preset), motion blur, global color themes, SkyBlock helpers (ether warp outline, Voidgloom beacon
helper, slayer tracker, party finder auto-stats, command shortcut keys), chat filters, SkyBlock rarity backgrounds, an inventory open animation, a particle limiter and optional party commands, all edited from a custom
in-game settings screen.

Every option defaults to the vanilla look. Nothing changes gameplay: attack cooldown, reach, damage, mining speed and
hit timing are untouched and no input is automated. The only feature that sends anything is the optional party
command system, which auto-answers party !commands when you turn it on (see [Party commands](#party-commands)).

Note: a few options are on by default because they fix behaviour that looked broken or add something vanilla does
not have at all: **Smooth swing** (Animations), on custom hotbar styles only the item name popup and scroll slide,
**Right-click to copy** in chat (vanilla does nothing on right-click), and **Fog matches sky preset** (only while a
custom sky preset is on). Turn them off to get vanilla behaviour back.

## Install

1. Install **Fabric Loader 0.20.1** (or newer) for Minecraft **26.2** (<https://fabricmc.net/use/>).
2. Put **Fabric API 0.161.0+26.2** (or a newer 26.2 build) in `mods/`.
3. Put `skyvisuals-<version>.jar` from the [latest release](https://github.com/Kaihub-dev/skyvisuals/releases/latest) in `mods/`.
   Java 25 or newer is required. Later versions install themselves (see [Auto update](#auto-update)).
4. Optional: **Mod Menu** (20.x for 26.2) adds a "Configure" button. The mod works without it.

Open the settings with **Right Shift** (rebindable under Controls > Key Binds > Sky Visuals) or the chat command
`/visuals` (aliases `/sv` and `/skyvisuals`; the older `/visual` still works).

`/calccata <level>` (1-100) looks up your own Catacombs XP with your Hypixel API key and shows the XP and the number of
runs per floor left to that level. It counts your clears of each floor (+2% XP each, up to the floor's cap) and assumes
S+ runs without Expert Ring, Hecatomb, daily or mayor boosts. Only you see the result.

## Building

```
./gradlew build                 # compiles, runs unit tests, writes build/libs/skyvisuals-<mod_version>.jar and update.json
./gradlew runClient             # dev client
./gradlew runClient -PsvAudit   # starts the client, force-applies every mixin, logs the result, quits
./gradlew runClientGameTest     # real client: creates a world, exercises every feature, saves screenshots
```

Game-test screenshots land in `build/run/clientGameTest/screenshots/`. The game test lives in its own `gametest`
source set and is not part of the mod jar.

Toolchain: Minecraft 26.2 (official Mojang names, not obfuscated), Fabric Loader 0.20.1, Fabric API
0.161.0+26.2, Loom `net.fabricmc.fabric-loom` 1.19.4 (from `1.19-SNAPSHOT`), Gradle 9.9.1, Java release 25.

## Configuration

Everything is editable in the settings screen and stored in `config/skyvisuals.json`. Changes apply immediately while
the screen is open; **Escape** or **Save** writes the file. The close button asks before discarding unsaved changes.
Colors are stored as `"#AARRGGBB"` strings. Out-of-range values in a hand-edited file are clamped on load; a broken
file is backed up to `skyvisuals.json.bak` and replaced with defaults.

User files (fonts, skies) live in `config/skyvisuals/`. All paths in the settings are relative to that folder.

### `itemAnimation`

| Option | Default | Range | Effect |
|---|---|---|---|
| `itemScale` | 1.0 | 0.2–3.0 | Size of the held item model in first person |
| `itemOffsetX/Y/Z` | 0 | -2–2 | Moves the item in view space (X is mirrored for the left hand) |
| `swingSpeedMultiplier` | 1.0 | 0.1–5.0 | Speed of the first-person swing animation only |
| `ignoreHaste` | false | | The swing animation ignores haste's visual speed-up |
| `equipSpeedMultiplier` | 1.0 | 0.1–5.0 | Speed of the raise/lower animation when switching items |
| `bobbing` | true | | Hand/item bob while walking (camera bob still follows the vanilla option) |
| `sway` | true | | Hand lags slightly when turning the camera |
| `blockhit` | false | | 1.7 blockhit look: holding use with a sword shows the old block pose and swings play inside it |
| `minimalSwing`, `minimalSwingStrength` | false, 1 | 0.1–2 | the item only tips forward in your hand; strength sets how far |
| `hideEmptyHand`, `hideOffhand` | false | | no empty hand, no off-hand item in first person |
| `perItem` + `sword`, `bow`, `tool` | false | | own scale, offsets and swing speed per item group |
| `preset` | `VANILLA` | | Last preset applied: `VANILLA`, `SMOOTH`, `OLD_1_7`, `LOW_SWORD`, `SMALL_ITEMS`. Choosing one sets the values above; they stay editable |

How it works: the mod tracks a visual copy of the swing (it only reads `swinging`/`swingTime`) and feeds that progress
to the first-person renderer. The swing duration mirrors vanilla's rule (item swing duration, minus haste, plus mining
fatigue); `ignoreHaste` drops only the haste term. Real attacks, cooldown and mining are computed by vanilla as usual.

### `chat`

| Option | Default | Effect |
|---|---|---|
| `backgroundEnabled` | false | One rounded panel instead of the per-line black background |
| `backgroundColor`, `backgroundOpacity`, `borderColor` | `#FF1E1F24`, 0.85, `#33FFFFFF` | Panel colors |
| `cornerRadius` | 10 | Panel corner radius (GUI px) |
| `messageSpacing` | 0 | Extra space between lines |
| `fontFamily` | `default` | `default`, `sans` (Inter), `monospace` (JetBrains Mono), `serif` (Noto Serif), `custom` |
| `customFontPath` | `fonts/custom.ttf` | TTF used when the font is `custom` |
| `textShadow` | true | Drop shadow on chat text |
| `fadeOutSeconds` | 10 | How long messages stay while chat is closed (vanilla: 10) |
| `chatWidth`, `chatHeight` | 0 | Size override in GUI px; 0 keeps the vanilla Chat Width/Height options |
| `timestamps` | false | `[HH:mm]` prefix |
| `unlimitedHistory` | true | Keep up to 20,000 messages instead of vanilla's 100 |
| `roundedInput` | false | Rounded chat input box |
| `tabsEnabled` | false | All / Messages / Party / Public / Guild tabs while chat is open |
| `tabsSendToChannel` | true | With tabs on, what you type goes to the selected tab's chat: Party `/pc`, Guild `/gc`, Messages `/msg` to the last private conversation (`/r` before there is one). All and Public send as typed (no `/ac`); commands are never changed. A label above the input shows where the line goes |
| `accentColor` | `#FF5B5470` | Selected tab color |
| `emotes` | false | Shortcuts like `o/`, `:shrug:`, `<3`, `:tableflip:` in messages you send (and in /pc, /gc, /ac, /msg) become the MVP++ emote text. Whole words only, so links stay intact |
| `customEmotes` | "" | Your own: `shortcut=text; shortcut=text` |
| `copyOnRightClick` | true | With chat open, right-click a line to copy its plain text |
| `collapseDuplicates` | false | The same message again replaces the previous copy with a `(x2)`, `(x3)` ... counter |
| `highlightKeywords`, `keywords`, `highlightColor`, `highlightSound` | false, `{name}, RNG`, gold, true | Recolor whole-word matches (`{name}` = your name) and ping once (not for your own messages) |
| `filterAfk`, `filterLobbyJoins`, `filterAbilityCooldown`, `filterAbilityDamage`, `filterBlocksInWay` | false | Chat filters, each with its own switch: "You are now AFK.", "... joined the lobby!", "This ability is on cooldown for 1s.", "Your Implosion hit 3 enemies for 1,234,567 damage." (Hyperion and other abilities), "There are blocks in the way!". Hidden lines still arrive; they are just not shown |
| `customFilter` | empty | Your own regex; matching lines are hidden |
| `imagePreviews` | false | Hover an https image link with chat open to see the image. It is downloaded from that site (max 8 MB), which sees your IP address |
| `messagesPattern`, `partyPattern`, `guildPattern` | Hypixel-style prefixes | Regexes matched on the plain message text; "Public" is everything else |

Tabs only filter what the chat view shows. Every message is still received, logged and kept in history.

### `hud`

| Option | Default | Effect |
|---|---|---|
| `hotbarStyle` | `VANILLA` | `VANILLA`, `ROUNDED`, `MINIMAL`, `BAR` |
| `hotbarScale`, `hotbarOpacity`, `hotbarOffsetX/Y` | 1.0, 0.85, 0, 0 | Custom styles only |
| `hotbarBackgroundColor`, `selectedSlotColor`, `borderColor` | dark, lavender, light | Custom styles only |
| `selectedSlotScale` | 1.0 | Size of the selected-slot highlight |
| `cornerRadius` | 10 | Rounded corners for HUD panels |
| `showSlotNumbers` | false | Small 1–9 labels |
| `healthStyle`, `hungerStyle` | `VANILLA` | `VANILLA`, `NUMERIC` (`❤ 20 / 20`), `BAR`, `DISABLED` (hidden) |
| `hudFontFamily` | `default` | Same presets as chat |
| `infoPanel.*` | disabled | Top-left panel: FPS, Ping, TPS, Speed, XYZ, Day; each row can be toggled |
| `themedTitles`, `themedActionBar` | false | Titles/subtitles on a rounded panel, the action bar (SkyBlock health/mana) on a rounded pill, in the theme colors |
| `rarityBackgrounds`, `rarityInHotbar`, `rarityIncludeCommon`, `rarityOpacity` | false, true, false, 0.5 | Soft glow behind items in inventories (and the hotbar), colored by the SkyBlock rarity word at the bottom of the item lore (COMMON … DIVINE, SPECIAL, VERY SPECIAL) |
| `layout` | `{}` | Offsets written by the HUD editor, e.g. `"hotbar": {"x": -60, "y": -40}` |

**HUD editor** (HUD > Edit layout, or bind "Open HUD layout editor" in Controls): drag the hotbar, health, hunger,
armor, air, XP bar, potion effects, scoreboard, boss bar, action bar, titles, info panel, Slayer health and Slayer tracker. Boxes snap to the screen edges and center (hold Shift to place freely), arrow keys nudge the selected box
(Shift = 10 px), R or right-click resets one, "Reset all" resets everything. The real HUD keeps drawing behind the
boxes, so moves show live. Each element is drawn shifted by its offset; the box sizes are close approximations of the
vanilla element sizes and are used only for dragging and snapping.

The custom hotbar keeps all gameplay information: 9 slots, offhand slot, counts and durability bars, and the hotbar
attack indicator. The selected item name, armor, air and XP bars stay vanilla. Uses Fabric API's
`HudElementRegistry`, so the vanilla elements run unchanged unless a custom style is chosen.

### `combat`

| Option | Default | Effect |
|---|---|---|
| `hitColorEnabled`, `hitColor` | false, vanilla red | Color of the flash a mob shows while hurt (alpha sets its strength) |
| `hitParticles`, `hitParticleType`, `hitParticleCount` | false, `CRIT`, 8 | Extra client-side particles on the mob you hit: `CRIT`, `ENCHANTED_HIT`, `HEART`, `FLAME`, `SOUL_FIRE`, `END_ROD` |
| `damageNumbers`, `damageNumberColor`, `damageNumberScale`, `damageNumberSeconds` | false, red, 1.0, 1.0 s | Floating numbers from the health drop of a mob in the 3 s after you hit it (health the client already receives) |

| `hurtTilt`, `smoothHurtTilt` | 1.0, false | Camera tilt when you take damage, times vanilla (0 = none); smooth eases in and out |
| `particleLimiter`, `maxNewParticlesPerTick`, `hideExplosions`, `hiddenParticles` | false, 150, false, empty | Hide explosions and any listed particle ids (`witch, crit, minecraft:end_rod`), and cap new particles per tick |

Hit feedback reacts to the attack the game already made (Fabric's attack callback, which it never cancels) and only
draws locally.

### `world`

| Option | Default | Effect |
|---|---|---|
| `customOutline`, `outlineColor`, `outlineWidth` | false, lavender, 2.5 | Block outline color and thickness |
| `outlineFill`, `outlineFillColor` | false, translucent lavender | Fills the targeted block's shape |
| `customFog`, `fogDistance` | false, 1.0 | Multiplies where fog starts and ends (air only; water/lava fog stay vanilla) |
| `customFogColor`, `fogColor`, `fogColorStrength` | false, lavender, 0.6 | Blends the fog toward a color |
| `fogMatchesSky` | true | With a custom sky preset on, the fog takes that sky's horizon color (no effect while the custom sky is off) |
| `showRain`, `rainSound` | true, true | Hide rain/snow/splashes, mute rain; the weather itself is unchanged |

### `mainMenu`

| Option | Default | Effect |
|---|---|---|
| `enabled` | true | Replaces the title screen with a themed one: animated sky gradient with stars and clouds, Singleplayer, Multiplayer, Join (see below), Mods (with Mod Menu), Sky Visuals, Options, Quit |
| `quickJoinServer` | `mc.hypixel.net` | The Join button joins this server's entry from your multiplayer list, with its saved settings (resource pack choice). Pick any entry of your list in the settings; empty hides the button. Without a matching entry it joins the address directly |
| `quickJoinName` | `Hypixel` | Text after "Join"; empty uses the name from the server list |
| `showVanillaButton` | true | "Vanilla menu" shows the original title screen until the game restarts |

**Account switcher** (1.0.39): click your name tag under your character. Click an account to switch to it. "Add
account" signs in with Microsoft: you enter the code it shows on microsoft.com/link in your own browser, so the mod never
sees your password. Saved accounts keep only their name, id and Microsoft refresh token, in
`config/skyvisuals/accounts.json`. That file is never part of the settings or a share code, so don't share it. The
account the launcher started with is always listed so you can switch back. Switching only works from the menu, not in a
world.

### `skyblock`

| Option | Default | Effect |
|---|---|---|
| `etherWarp`, `etherWarpColor`, `etherWarpInvalidColor`, `etherWarpFill` | false | While sneaking with an item whose SkyBlock data has `ethermerge` (or the Etherwarp Conduit): outlines the targeted block within 57 blocks (+ Tuned Transmission), green when the two blocks above are free, red otherwise |
| `beaconHelper`, `beaconColor`, `beaconAlert` | false | While an entity named "Voidgloom ..." is within 30 blocks: boxes beacon blocks within 14 blocks with a beam line, shows "BEACON x.xm" with a direction dot, pings when a new one lands |
| `slayerTracker` | false | Panel: status (grinding / boss timer), last boss and quest time, average boss time, kills and kills per hour, RNG meter XP, rare drops. Reads chat ("SLAYER QUEST STARTED!", "NICE! SLAYER BOSS SLAIN!", "RNG Meter - ... Stored XP", "... DROP! (Item)") and "Slay the boss!" on the sidebar. Reset in SkyBlock → Slayers |
| `partyFinderStats` | false | When someone joins your Party Finder group ("Party Finder > Name joined the dungeon group! (Mage Level 32)"), their Catacombs level, skill average and armor are looked up with your API key and shown as a chat line only you see. Nothing is sent to the server or party chat. One lookup per 1.5 s, the same player at most every 10 min |
| `shortcuts` | `/wardrobe`, `/pets`, `/storage`, `/equipment`, `/craft`, `/enderchest`, `/sbmenu`, `/warp hub` | Commands for the 8 "Shortcut" keys (unbound; bind them on the SkyBlock page or in Controls). One press sends one command |

The helpers read only what the client already shows. The boxes are depth-tested, so they never show through walls.

### `dungeons` and `visuals` (1.0.38)

| Option | Default | Effect |
|---|---|---|
| `dungeons.scoreTracker`, `scoreCallouts` | false | Score panel: skill, exploration, speed (assumed 100), bonus and grade from the tab list and sidebar, plus the room's secrets from the action bar. Callouts send one party chat line at 270 and 300 |
| `dungeons.terminalTracker` | false | F7 / M7 Goldor phase: terminals, levers and devices per section and per player, from chat |
| `dungeons.dragonHud` | false | Wither King room: a list of the five dragons with spawn countdowns, and a title when one starts spawning |
| `dungeons.leapMenu` | false | Spirit Leap / Infinileap menus become big cards in class colours, last leap first, keys 1-5 |
| `dungeons.terminalHelper`, `blockWrongClicks` | false | **Risky.** F7 terminal menus (order, panes, letter, colour, same colour, melody): the answer is lit up, the rest dimmed; optionally wrong clicks are not sent |
| `dungeons.highlightMobs` | false | **Risky.** Through walls: starred mobs, Shadow Assassins and bats glow; Wither and Blood keys get a box |
| `dungeons.secretHelper` | false | **Risky.** Through walls: chests, levers, skulls and dropped items near you, until you use them |
| `dungeons.puzzleSolvers` | false | **Risky.** Three Weirdos, Higher or Lower, Creeper Beams, Tic Tac Toe answers. Other puzzles are not solved |
| `visuals.colorGrade`, `colorGradeStrength` | None, 1 | Colour filter over the world: Warm, Cold, Vibrant, Cinematic, Noir, Sepia, Dreamy |
| `visuals.perfGraph` | false | FPS and ping line graph (HUD editor movable) |
| `nowPlaying.coverTint` | true | The Spotify card's border and bar take the cover's main colour |
| `dungeons.lividFinder` | false | **Risky.** F5 / M5: the real Livid glows, from the colour of the arena's wool block (position from community solvers) |
| `dungeons.deviceHelper` | false | **Risky.** F7 / M7 devices: Simon Says buttons numbered in flash order; arrow alignment clicks per frame on the lime-to-red path |
| `dungeons.autoCloseChests` | false | In dungeons, a plain "Chest" / "Large Chest" that opens with an item in it closes again after 2 ticks |
| `commands.downtimeBanner`, `downtimeAnnounce` | true, true | `!dt reason`: a "Down time needed!!!" title with who and why. When the run ends: "Down time needed by name : reason" in party chat, and auto requeue is skipped for that run |
| `chat.chatSearch` | false | Ctrl+F with chat open: only lines containing the typed text are shown; Enter sends nothing while searching |
| `hud.notifications`, `friendToasts` | false | Toasts for your name in party / guild chat, sold auctions, `!dt`, dragons and (optionally) friends; hold the Notifications key for the last 20 |
| `hud.compactScoreboard` | false | Sidebar without blank filler, the date / server line and the website line |
| `hud.cleanTabList` | false | Rounded tab list with tidy columns, ping bars and class badges in dungeons |
| `hud.betterNametags` | false | Player name tags in tab list (rank) colours with a ping dot |
| `combat.damageStyle`, `restyleSkyBlockDamage` | Classic, false | Crit stars or colour by size, for your damage numbers and (optionally) SkyBlock's own |
| `combat.killMessages`, `killMessageList` | false | A chat line only you see when a mob you hit dies; `{mob}` is its name |
| `world.itemDropGlow` | false | Dropped items get a box in their rarity colour (depth-tested) |
| `cosmetics.pet`, `cosmetics.trail` | NONE | A client-side pet that floats beside you; a particle trail while you move. Nothing is sent to the server |
| `performance.maxArmorStands` | 0 | Only the nearest N armor stands are drawn |
| `performance.areaTweaks` and the hub / dungeon values | false | Render distance, fog distance and particle budget per area (Hub from the tab list "Area:" line, dungeons from the sidebar). Your render distance comes back when you leave |
| `visuals.clickSound`, `clickVolume` | Vanilla, 1 | Menu button click: Vanilla, Off, Soft click, Wooden button, Tick, Pling, Bell or Chime, at a chosen volume |
| `skyblock.itemRenames` | false | Hover an item in a menu and press N: your own name for it, shown only to you (`&` colour codes work; empty = real name). SkyBlock items are matched by their uuid, others by type and name |
| `skyblock.tooltipCopy` | false | Hover an item in a menu and press K: its tooltip is copied to the clipboard as a picture (cut from the screen) |
| `chat.nameMenu` | false | With chat open, click or right-click a player's line: party invite, message, view profile (`/sbpv pv <name>` with SkyBlock Profile Viewer installed, else Hypixel's lobby-only `/viewprofile`), ignore (`/ignore add`), copy name, copy message. Nothing is sent until you pick one; a left click on something with its own click action keeps it |
| `skyblock.dianaHelper` | false | **Risky.** Mythological Ritual: each Ancestral Spade use draws a guess line (from its lava drip particles) through walls; where two lines from different spots cross is marked as the burrow guess. Digging a burrow clears them |

**Share code** (About page): "Copy my settings" puts all settings on the clipboard as one line starting with `SV1:`;
"Paste from clipboard" imports a friend's code after asking (press Save to keep it). The Hypixel API key, command
whitelist, Discord application, slot locks and item names are never in a code and stay as they are on import.

Options marked risky show things through walls or solve puzzles; Hypixel's rules may not allow them. None of them
click for you. The water board puzzle is not solved (it needs a per-variant solution table we do not have). Every Hypixel format here (tab list, chat lines, menu titles, map pixels) was written from community
knowledge and tested only with stand-ins in singleplayer.

### `skybox`

| Option | Default | Effect |
|---|---|---|
| `enabled` | false | Master switch |
| `mode` | `PRESET` | `PRESET`, `STATIC`, `FRAME_SEQUENCE`, `SCROLL`, `DAY_NIGHT_BLEND` (old `SUNSET_CLOUDS` configs load as `PRESET`) |
| `preset` | `SUNSET_CLOUDS` | `SUNSET_CLOUDS`, `NIGHT_STARFIELD`, `AURORA`, `OVERCAST_STORM`, `DESERT_DUSK`, `MORNING_MIST`, `NEBULA` |
| `staticImagePath` | `skyboxes/panorama.png` | PNG for STATIC and SCROLL: a 3:2 resource-pack sky or a 2:1 panorama |
| `imageLayout` | `AUTO` | `AUTO` (3:2 = resource-pack face grid, otherwise panorama), `PANORAMA`, `GRID_3X2`; applies to every image mode |
| `frameFolderPath`, `frameRate` | `skyboxes/frames`, 10 | Folder of numbered PNG frames, played in a loop |
| `scrollSpeedX/Y`, `rotationSpeed` | 0 | Texture widths per second; degrees per second |
| `dayImagePath`, `nightImagePath` | | Blended by the sun angle (vanilla sky-brightness curve) |
| `brightness`, `tint` | 1.0, white | Multiplies the sky color (0–2) |
| `drawSunMoonStars` | true | Draw vanilla sun, moon and stars over the custom sky (overworld) |
| `maxFrameMemoryMb` | 256 | Cap for preloaded frame-sequence frames |
| `dimensionOverrides` | `{}` | Per-dimension sky settings, e.g. `"minecraft:the_end": { ... }` |
| `dayNightTransition`, `nightPreset` | false, `NIGHT_STARFIELD` | Preset mode, Overworld: the preset fades into the night preset at sunset and back at sunrise |

In the settings screen, "Editing sky for" switches between the global sky and an override for the overworld, nether
or end. An override with `enabled: false` keeps the vanilla sky in that dimension. Overrides for modded dimensions can
be added in the JSON with the dimension id as key.

**Presets** are generated entirely in one shader (`sky_presets.fsh`) from a noise texture created at runtime; no image
ships. Sunset Clouds: gradient from the theme palette, slow drifting clouds lit warmer on the sun side. Night
Starfield: twinkling stars and a faint galactic band. Aurora: animated green-to-violet curtains over a starry sky.
Overcast Storm: dark fast clouds with occasional lightning flashes. Desert Dusk: dusty pink-orange haze with streaky
cirrus. Morning Mist: pale blue sky, soft sun, low mist band. Nebula: colorful gas clouds and stars.

The sky is drawn on an inside cube; the fragment shader turns each pixel's view direction into equirectangular UVs, so
looking straight up or down shows no pinching or seam. A missing or unreadable image logs one warning and the vanilla
sky is drawn instead.

Memory: images are uploaded to the GPU and the CPU copy is freed. A frame costs `width × height × 4` bytes of GPU
memory (a 2048×1024 frame is 8 MiB, so the default 256 MiB cap holds 32 such frames). The loaded count and size are
logged and shown on the Skybox page.

### `theme`

`theme.name`: `SUNSET` (default), `NIGHT`, `MONO`. Choosing a theme copies its colors into the chat, hotbar and info
panel color options, recolors the settings screen and selects the matching sky preset (Sunset Clouds, Night Starfield,
Overcast Storm). It does not switch the custom sky on. Any single color can be changed afterwards in Chat or HUD;
choosing a theme again resets them. The Sunset Clouds shader takes its gradient colors from the active theme.

Under **Interface → Theme**, enable **Custom theme**. Lagoon, Orchid and Ember each remember an accent,
two gradient colors and menu opacity. Use **Apply colors** to copy the palette to chat and the hotbar.
Selecting a landscape returns to its standard colors and keeps the three custom palettes for later.

### Player size

**World & Sky → World** has separate sliders for your own character and other players from 25% to 100%.
The model, armor and attached cosmetics scale together. Hitboxes, camera height and reach stay unchanged.

### Slayers

Open **SkyBlock → Slayers** to set **Slayer boss size** from 25% to 200% (default 100%). The old Enderman
setting carries over. The slider covers Zombie, Spider, Wolf, Enderman, Blaze and Vampire bosses. Detection
matches the model with a name, armor stand or text display. If only a boss bar is present, scaling requires
a single matching glowing mob nearby. Model scaling is visual and leaves the server hitbox unchanged.

Enable **Slayer health HUD** and press **Edit layout** to drag the panel next to your crosshair. Hold Shift
to place it freely. Right-click it to restore the default position. Use **Compact mode**, scale and opacity
to adjust the panel. You can set phase sounds, mechanic hints, timer, distance and HP loss rate separately.
**Only during my quest** hides the panel unless the sidebar shows a matching active boss quest.

- Health comes from boss bar or overhead text. A server countdown takes priority over elapsed time, marked
  with a +. The five-second HP loss rate includes damage from other players.
- The panel displays an observed cue when available, such as a hit shield, attunement or Twinclaws.
  Hints about upcoming thresholds are estimates. A percentage alone doesn't confirm an active mechanic.
- The older session tracker and Voidgloom beacon options are also in **Slayers**. They work independently.

Server labels can change. Overlapping bosses and missing labels can affect matching, distance and phase cues.
See the [Slayer reference](https://hypixelskyblock.minecraft.wiki/w/Slayer) for the boss families and the
[Voidgloom mechanics](https://hypixelskyblock.minecraft.wiki/w/Voidgloom_Seraph) for shield and beam thresholds.

### Dungeon layouts and session tracking

Under **SkyBlock → Dungeons**, choose Party, Floor 7 or Minimal and press **Load preset**. Adjust panel visibility,
scale and opacity, then use **Edit layout** to move the panels. **Store in preset** replaces that slot with the
current positions and settings for the dashboard, score, terminals and dragons. Press Save to keep the changes.
The presets leave party chat commands and puzzle helpers alone.

The party dashboard reads dungeon tab entries and Party Finder joins. A ready message or explicit ready marker
updates the player's status. A question mark means no status was observed. The list resets between worlds.

Under **SkyBlock → SkyBlock**, turn on **Session stats and profit**. The first visible Purse or Piggy balance
sets the baseline. The panel shows elapsed time, increases, spending, net change, hourly rate after one minute,
run summaries and Slayer kills. Use **Exclude** to remove the latest purse change or **Adjust** to correct an
older transfer. Enter +1000 for a 1,000 coin bank deposit or -1000 for a withdrawal. The adjustment changes net
profit and the hourly rate, leaving observed earnings and spending intact. Use one method per transfer. The tracker sees
only changes between samples, so simultaneous transactions are combined. It does not price unsold items or track
bank balances. Reset the session when switching profiles. Disconnecting clears the totals.

### `animations`

In **Interface → Animations**, turn on **Inventory & chest motion** to see a looping preview. When
**Animate chests** is enabled, the preview alternates between the inventory and chest styles.

| Option | Default | Effect |
|---|---|---|
| `smoothSwing` | true | A swing in progress is never restarted by new attack input; a click in the second half of the swing queues one more (at most one), a click in the first half merges into it, so no extra swing plays after you stop clicking. Visual only |
| `namePopup` | true | Custom hotbar styles: item name fades and slides up above the bar when the selection changes |
| `namePopupFadeIn`, `namePopupHold`, `namePopupFadeOut` | 0.3, 0.5, 0.3 s | Popup timing (ease-out) |
| `hotbarScroll` | true | Custom hotbar styles: highlight slides to the new slot (ease-out), slightly enlarged while moving |
| `hotbarScrollSeconds` | 0.15 | Slide duration |
| `menuSeconds` | 0.22 s | Duration of category transitions, zero for instant switching |
| `inventoryOpen`, `inventoryOpenSeconds` | false, 0.18 s | Enable inventory and chest motion and set its duration |
| `inventoryMotion`, `chestMotion` | Slide, Pop | Select Slide, Pop or Fade for each screen type |
| `animateChests` | true | Include chests when inventory motion is enabled |
| `themedSlotHighlight` | false | Hovered inventory slot gets a rounded highlight in the theme accent |

### `motionBlur`

| Option | Default | Range |
|---|---|---|
| `enabled` | false | |
| `strength` | 0.5 | 0–1 |
| `samples` | 8 | 2–16 |

A GLSL post pass blends the world image with an accumulated history target:
`out = mix(current, history, strength × (1 − 1/samples))`, then `out` becomes the new history. It runs after the world
and before the GUI, never while a screen is open or the game is paused, follows window resizes, and frees its targets
when turned off.

### `camera`

| Option | Default | Notes |
|---|---|---|
| `zoomFactor` | 4 | 1.5–20; hold **C** to zoom, scroll while zoomed to change it (`zoomScroll`) |
| `smoothZoom`, `zoomSensitivity` | true | ease in/out; lower mouse sensitivity while zoomed |
| `fullbright` | false | lights everything like night vision; also a key (unbound) |
| `fireHeight` | 1 | burning overlay height, 0 hides it |
| `hideNausea`, `hidePortalSwirl`, `hidePumpkin`, `hideBlindness`, `hideDarkness` | false | screen effect switches |
| `lowHealthWarning`, `lowHealthThreshold` | false, 0.3 | red pulse at the screen edges at low health |

Freelook: hold **Left Alt** to look around your character in third person without turning it; release to return.
`hud.inventoryScale` (0 = same as the game) gives chests and inventories their own GUI scale.

### `performance`

| Option | Default | Notes |
|---|---|---|
| `armorStandDistance` | 0 | armor stands farther than this (blocks) are not drawn; 0 = no limit |
| `skipEmptyArmorStands` | false | skip invisible armor stands that hold nothing and show no name |
| `entityDistance` | 0 | other non-player entities; players are always drawn |
| `nameTagDistance` | 0 | name tag range (vanilla 64) |
| `blockEntityDistance` | 0 | heads, signs, chests, banners |
| `backgroundFps` | 0 | FPS cap while the window is in the background; skipped when Dynamic FPS is installed |

Every check only skips drawing something; nothing is replaced, so it stacks with Sodium, Lithium, FerriteCore,
ImmediatelyFast, EntityCulling and ModernFix (those give the biggest gains for rendering and memory). The Performance
page has a *SkyBlock boost* button with recommended values and shows memory use and FPS.

### `cosmetics`

Only you see these, on your own player; nothing is sent. `cape`: NONE, SKY, SUNSET, OCEAN, FLAME, VOID or CUSTOM
(your own image as `config/skyvisuals/cosmetics/cape.png`, vanilla 64x32 cape layout or a 2:1 multiple). `wings`: NONE,
SERAPH, PEACOCK, DRAGONFLY, VALKYRIE_BLADES or HOLOGRAM with `wingSize`, `wingSpeed` (flap) and `wingsGlow`. `halo`: a glowing ring above your head.

With `clothPhysics` (on by default) the cape is a simulated cloth strip (12 links, Verlet with gravity and air drag,
kept behind your back) that trails while you walk, lifts when you jump or fall and swings when you turn;
`capeStiffness` sets how much it resists folding. Wings are boned models that move as designed:
they rest half folded, fold back while you walk or sprint and spread into their flying motion while flying or falling.

### More in this round

- **HUD sprites** (`hud.sprites`, four slots): put an animated `.gif` or a folder of numbered `.png` frames in
  `config/skyvisuals/sprites/`, pick it in HUD > Sprite 1–4, size and speed it, move it in Edit layout. Videos need
  converting to a GIF first.
- **Screenshot gallery**: About > Screenshots or a key (unbound). Thumbnails of `.minecraft/screenshots`; view, copy
  the image to the clipboard (PowerShell on Windows, osascript on macOS, wl-copy/xclip on Linux), open, or delete
  (asks twice).
- **Emote picker**: with chat emotes on, type `:` and a letter; Up/Down choose, Tab or a click inserts.
- **Ability cooldowns** (`skyblock.abilityCooldowns`): a sweep and seconds left over hotbar items with a SkyBlock
  ability, from the item's `Cooldown:` lore line and the action bar `-X Mana (Ability)` message.
- **Hit / kill / block break sounds** (`combat.hitSound`, `killSound`, `breakSound`, `replaceHitSound`,
  `replaceKillSound`, volume, pitch). Kill sounds play when a mob you hit in the last 6 seconds dies; styles named
  after the SkyBlock kill runes (Blood, Snow, Lightning, Music, Hearts, Spirit, Soultwist, Jerry, Pestilence, Bark
  Tunes, Meow Music, Heartsplosion, Explosifall) are built from vanilla sounds as close as possible; the runes' exact
  sounds are not documented anywhere we could find.
- **No attack-cooldown dip** (`itemAnimation.noCooldownDip`).

### Compatibility check

`./gradlew runClientGameTest -PwithCompat` runs every in-game check with the jars in `compat/` (Sodium 0.9.2, Lithium
0.24.7, EntityCulling 1.12.2, from Modrinth, SHA-512 checked; last run on 26.1.2, put 26.2 builds in `compat/` to re-run). Screenshots in that run use
the game's F2 key, because the test framework's own screenshot frame is not allowed by Sodium.

## Party commands

Off by default (`commands.enabled`, "Auto-answer party commands"). When on, party chat lines that start with `!` are
answered automatically, right away:

| Request | What happens |
|---|---|
| `!tps` | posts `/pc TPS: {tps}` |
| `!warp`, `!w` | runs `/p warp` |
| `!f1`–`!f7` | runs `/joininstance CATACOMBS_FLOOR_ONE` … `_SEVEN` |
| `!m1`–`!m7` | runs `/joininstance MASTER_CATACOMBS_FLOOR_ONE` … `_SEVEN` |
| `!k1`–`!k5` | runs `/joininstance KUUDRA_NORMAL`, `_HOT`, `_BURNING`, `_FIERY`, `_INFERNAL` |
| `!stats [name]` | looks the player up with your Hypixel API key, shows the details (skills, catacombs, armor, equipment) only to you, and posts a one-line summary to party chat |
| `!dt [reason]` | shows a downtime banner at the top of the screen; nothing is sent |

Color codes in the chat text (`§9Party §8> ...`, as Hypixel sends them) are ignored when matching. Every command string
and each `!` command can be turned off or edited. `/joininstance` only works for the party leader on Hypixel.

Safeguards: only party lines are read; a player can trigger one command per 3 s and any two commands are at least 1 s
apart; replies are queued and sent at least 0.6 s apart (max 4 waiting); optional whitelist of names. `!stats` lookups
run at most once per 5 s. Lookup errors (bad key, unknown player, API off) are shown to you only.

Keybinds (unbound by default, set them in Sky Visuals > Commands or Controls): one per instance command (19) and a
requeue key that sends `/instancerequeue`. These work even when auto-answer is off.

The instance names follow the SkyBlock wiki (`CATACOMBS_FLOOR_ONE`, `MASTER_CATACOMBS_FLOOR_SIX`, `KUUDRA_INFERNAL`);
`KUUDRA_NORMAL` and `/instancerequeue` come from other mods and were not checked in game.

`!stats` uses `https://api.mojang.com` (name to UUID), `https://api.hypixel.net/v2/resources/skyblock/skills` (public XP
tables) and `https://api.hypixel.net/v2/skyblock/profiles` with your key in the `API-Key` header. The key is stored in
plain text in `config/skyvisuals.json` and shown masked in the settings.

## Adding your own files

- **Resource-pack sky** (the usual OptiFine / MCPatcher / FabricSkyBoxes single image): a 3:2 PNG split into a 3x2 grid,
  top row *bottom, top, south*, bottom row *west, north, east*; side faces upright, north at the top edge of the bottom
  face and at the bottom edge of the top face (the layout of OptiFine's labelled template). Copy it to
  `config/skyvisuals/skyboxes/`, choose mode *Static* and set *Panorama image* to it; *Image layout: Auto* detects
  the 3:2 shape. Checked in game with a labelled test image in all six directions. Sky packs that ship several layers
  with `.properties` files (fading, rotation per layer) are not read; use the layer's PNG.

- **Font**: copy a TrueType `.ttf` to `config/skyvisuals/fonts/`, set Chat > Font to *Custom* and *Custom font file*
  to `fonts/yourfont.ttf`, then press **Reload fonts** (a resource reload; Minecraft reads TTFs only then). OpenType CFF
  (`.otf` with `OTTO` header) is not supported by Minecraft's font loader. A missing or invalid file logs a warning and
  the vanilla font is used.
- **Panorama**: save a 2:1 equirectangular PNG as `config/skyvisuals/skyboxes/panorama.png` (or any path), enable the
  skybox with mode *Static* (or *Scroll* to make it move).
- **Frame sequence**: put numbered PNGs (`frame_000.png`, `frame_001.png`, …) in `config/skyvisuals/skyboxes/frames/`
  and choose *Frame Sequence*. Frames sort by the last number in the file name.

## Auto update

Sky Visuals can update itself on every computer it is installed on. The jar carries the address of a small
`update.json`; the game fetches it (https only) at startup and every 3 hours while it runs. When it lists a newer
version for the same Minecraft version it downloads the jar next to the current one as
`skyvisuals-<version>.jar.pending` (Fabric ignores that name), checks it (SHA-256 from `update.json`, mod id
`skyvisuals` and the promised version inside the jar) and shows a notice. Only the newest download is kept.

Installing happens after the game has ended:

- **Windows**: a loaded jar cannot be replaced while the game runs, so as soon as an update is waiting a hidden
  PowerShell helper starts and waits for this game process to end (a normal close, a crash or "Stop" in the launcher).
  It then moves every `skyvisuals*.jar` in the mods folder aside, renames the newest `.pending` download to
  `skyvisuals-<version>.jar` and deletes the old jars. If a jar is still in use (the game was started again right away)
  every file is put back and the next close installs it. Two versions are never left installed side by side.
- **Linux / macOS**: the same swap runs while the game shuts down.

At the next start, leftovers (unfinished downloads, outdated `.pending` files, `.jar.old` backups) are cleaned up and a
waiting update is armed again. Nothing is installed when a check fails. Settings (About page): *Check for updates*,
*Install updates automatically* (off = notice only), *Update address* (empty = the one built in), *Check now*, and the
last status.

Publishing an update: see [Releasing](#releasing).

Security note: whoever controls the update address can install code on every computer that uses it. Keep that account
safe, use https, and turn auto install off if you do not want it. The SHA-256 in `update.json` only protects against
broken or wrong downloads, not against someone who can change `update.json` itself.

## Releasing

Releases are built by GitHub Actions, never uploaded by hand:

- **Build** (`.github/workflows/build.yml`): every push to `main` and every pull request runs `./gradlew build`
  (compile + unit tests) on Windows and keeps the jar as a workflow artifact.
- **Release** (`.github/workflows/release.yml`): pushing a tag `v<version>` builds that commit, checks that the tag
  matches `mod_version` and that the release does not exist yet, and publishes the release "Sky Visuals <version>"
  with `skyvisuals-<version>.jar` and `update.json` attached, marked as latest. From that moment installed copies pick
  it up (`update_manifest_url` points at `releases/latest/download/update.json`).

To release:

1. Raise `mod_version` in `gradle.properties` (a version that has no release yet).
2. Write the player-facing notes in `release-notes/<version>.md` (without it the commit message is used).
3. Check locally: `./gradlew build`, `./gradlew runClient -PsvAudit` and `./gradlew runClientGameTest` (these need
   a real client, so they do not run in Actions).
4. Commit, then `git tag v<version>` and `git push origin main v<version>`.

If the release job fails, fix it, delete the tag (`git push origin :v<version>`, `git tag -d v<version>`) and tag again.
Two people can never publish the same version: the job refuses a version that already has a release.

The two addresses in `gradle.properties` are built into the jar: `update_manifest_url` (the `update.json`) and
`update_download_url` (the jar; `{version}` and `{file}` are filled in). Any https host works; leave both empty to
build without auto update.

## Settings screen

Choose a tab in the sidebar, then a section across the top. **Ctrl+Tab** and **Ctrl+Shift+Tab** cycle sections.
**Ctrl+F** searches all tabs. Press Enter to focus the first match. Click the preview to enlarge it, or use the
**Preview** button at small window sizes. Escape returns from an enlarged preview to the settings.

Click a theme landscape to apply its colors. Choosing the same theme again restores its palette. Tab and Shift+Tab
move focus, Enter or Space activates the focused control, and arrows adjust sliders and choices. Hold Shift to step
sliders ten increments at a time or click a number to type an exact value. Right-click a setting to reset it.
**Reset tab** covers all sections in that tab. Both tab and global resets ask for confirmation.

Changes apply immediately. **Ctrl+S** and **Save** write changes to disk. Escape saves and closes the menu.
The close button lets you save, discard pending edits or keep editing.

## In-game test notes

What each option should look like (verified in the client game test unless noted):

- **Item scale** 1.6: the sword fills more of the lower-right corner; 0.5 makes it small. Offsets slide it
  left/right (X), up/down (Y), toward/away from the camera (Z).
- **Swing speed** 0.5: a click plays a slow, drawn-out swing; 3.0 a snappy one. Attack cooldown indicator is unchanged.
  *(needs manual check: swing timing is not captured by still screenshots)*
- **Ignore haste**: with Haste II the swing looks like the normal-speed swing while blocks still break at haste speed.
  *(manual check)*
- **Equip speed** 0.3: switching hotbar slots lowers and raises the hand slowly. *(manual check)*
- **Bobbing** off: the hand stays still while walking even with View Bobbing on (the camera still bobs). *(manual check)*
- **Sway** off: the hand no longer lags behind when turning quickly. *(manual check)*
- **Smooth swing**: a click in the second half of a swing starts it over; earlier clicks are ignored and nothing plays
  after the clicking stops. Verified by sampling the swing progress while attacking every 2 ticks.
- **Hotbar slide / name popup** (custom styles): scrolling slides the highlight; the item name fades in above the bar,
  holds, fades out. Verified by screenshots during and after the animation.
- **Old 1.7 preset**: holding right-click with a sword shows the block pose (screenshot `extra_01_blockhit_pose`).
- **Hit feedback**: hitting a zombie shows the custom flash color, particles and a floating number
  (`extra_02_hit_color_particles_number`, checked that a number appears).
- **HUD editor**: dragging the hotbar box by (-60, -40) moves it by exactly that, closing saves it, the HUD draws there
  (`extra_03`–`extra_05`).
- **Themed title / action bar**: `extra_06_themed_title_actionbar`.
- **Chat extras**: three identical lines become one with (x3), RNG is highlighted, right-click copies the newest line to
  the clipboard (`extra_07`, all checked).
- **Outline, fog, rain**: `extra_08`–`extra_11`. **Sky fade**: at time 13000 the sky is fading to the night preset
  (`extra_12`, checked).
- **SkyBlock helpers**: ether warp box (`extra_13`), slayer panel and beacon box (`extra_14`); the
  tracker counted the kill, RNG XP and the drop, the beacon helper found the beacon, party finder stats saw both joins, and
  Shortcut 1 sent /wardrobe once (all checked in singleplayer with Hypixel-formatted lines).
- **Round 4**: rarity glow in the hotbar and inventory, the inventory mid-animation and the themed slot highlight
  (`extra_16`–`extra_18`); AFK, Hyperion damage and lobby join lines hidden by the chat filters (`extra_19`, checked);
  explosion and heart particles hidden by the limiter (checked); no camera tilt with the tilt at 0 (`extra_20`).
- **Round 5**: empty hand hidden (`extra_21_empty_hand_hidden`), minimal swing at strength 0.4, zoom in and out
  (checked), freelook turns the camera and not the player (checked), fullbright at night (`extra_25`/`extra_26`), nausea
  hidden and lowered fire (`extra_27`/`extra_28`), low health warning (`extra_29`), inventory at its own GUI scale and
  restored on close (checked), far armor stands culled while near ones and players stay (checked).
- **Main menu**: the title screen is replaced when enabled and is vanilla again when disabled (`extra_15_main_menu`).

## Known limitations

- The custom sky does not blend with distance fog, so far terrain fades to the vanilla fog color, which may not match
  the custom horizon.
- Custom fonts need a resource reload (button in Chat) after changing the file. Chat line wrapping uses the chosen
  font's real glyph widths.
- Chat timestamps are derived from the client tick counter; messages re-wrapped later (after a settings change) can be
  off by a second.
- Chat tabs are client-side regex filters on message text, not server channels. Writing to the tab's chat uses
  Hypixel's `/pc`, `/gc`, `/msg` and `/r`.
- Motion blur is an exponential accumulation buffer, not an N-frame ring buffer; `samples` sets trail length. It also
  blurs the first-person hand (it is part of the world image).
- Hotbar scale/offset/opacity apply to the custom styles only; the custom hotbar does not replicate the item "pop"
  squash animation.
- TPS in multiplayer is estimated from how fast server time advances (`~` prefix); in singleplayer it is exact.
- Settings previews: the item preview is a 2D approximation; on the title screen item previews show placeholders (item
  stacks cannot be created before a world is loaded); the frame-sequence preview shows load status only. There is no
  "Browse" file dialog; "Open folder" opens the user-files folder in your file manager instead.
- The settings UI uses the vanilla font for readability at every GUI scale.
- Mod Menu integration compiles against Mod Menu 18.0.2 but was not run with Mod Menu installed.
- Party commands, keybinds and limits were tested in singleplayer with Hypixel-formatted party lines sent by the server.
  They were not tested on Hypixel itself, and the `!stats` lookup was not run against the real API (no key available).
- Tabs and party cards strip legacy color codes (`§9Party §8> ...`, as Hypixel sends them) before matching. This was the
  cause of "tabs show nothing" and "commands do nothing". Verified with color-coded messages sent server-to-client via
  `/tellraw`, not on Hypixel itself.
- Bundled fonts are rasterized at your GUI scale (re-rasterized automatically, fonts only, when the scale changes) and
  use a one-pixel shadow. At GUI scale 1 they are rasterized at 2x and scaled down, so they are slightly softer there.
- Tested on Windows with the game's default graphics backend only.
- SkyBlock helpers were tested in singleplayer with lines and items shaped like Hypixel's (2026-11), not on Hypixel. The
  ether warp target uses a plain ray cast (57 + Tuned Transmission), so blocks the server treats differently (for
  example some non-full blocks) can disagree with the real warp. The slayer and party trackers depend on Hypixel's
  current chat wording.
- Image previews decode PNG, JPEG, GIF (first frame) and BMP through Java's ImageIO; WebP is not supported.
- HUD editor boxes for the scoreboard, potion effects and boss bar use typical sizes, not the exact drawn size.
- Damage numbers use health changes the client receives; on servers that hide mob health (or show it only in name tags,
  as SkyBlock does for many mobs) numbers may not appear or may not match the server's damage.

## Credits and licenses

Code: MIT (see `LICENSE`). Bundled fonts under the SIL Open Font License 1.1: Inter, JetBrains Mono, Noto Serif
(license texts in the jar under `licenses/`). No third-party textures or branding are included.
