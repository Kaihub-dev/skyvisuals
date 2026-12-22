# Sky Visuals on Hypixel

With the party command system, the shortcut keys and the SkyBlock helpers off (the defaults), Sky Visuals is
visual-only:

- no change to attack cooldown, reach, damage, mining speed or hit timing ("swing speed", "ignore haste", the swing
  presets and the 1.7 blockhit look change only the first-person animation; nothing is blocked);
- no extra or modified network packets;
- no automated input, no information the vanilla client does not already show (chat tabs only filter lines you
  already received; the info panel shows FPS, ping from the tab list, an estimated TPS, your own speed and coordinates).

Hit particles, damage numbers, the block outline, fog, rain, titles, the HUD editor and the main menu are drawn on your
screen only. Damage numbers use mob health your client already receives.

**These features go further. Check the rules before turning them on:**

- **Party commands** ("Auto-answer party commands") send chat messages and commands **automatically** in response to
  other players' party messages (`!tps`, `!warp`, `!f1`–`!f7`, `!m1`–`!m7`, `!k1`–`!k5`, `!stats`), and `!stats`
  queries the Hypixel API with your key. Automated replies and commands triggered by other players are the kind of
  automation server rules often restrict.
- **Keybinds that send commands** (instance keys, requeue, the 8 SkyBlock shortcuts such as `/wardrobe`): one press,
  one command, the same as typing it. A smaller gray area, but still a macro-like key.
- **Ether warp outline**: shows where an ether transmission would land before you use it. Information the vanilla
  client does not draw for you.
- **Voidgloom beacon helper**: boxes beacon blocks near a Voidgloom Seraph and shows an alert. The boxes are
  depth-tested (no through-wall view), but highlighting boss mechanics is the kind of thing rules about unfair
  advantages cover.
- **Slayer health HUD** reads the boss bar, titles and nearby entity labels for health, timers and mechanic cues.
  **Slayer boss size** changes the rendered model only. The server still uses its original hitbox.
- **Slayer tracker** reads chat and the sidebar. **Party finder stats** queries the Hypixel API with your key
  automatically for each player who joins your Party Finder group (the result is shown only to you).
- **`/calccata <level>`** queries the Hypixel API with your key for your own profile when you type it. The result is shown
  only to you.
- **Chat tabs** with "Write to the tab's chat" turn what you type in the Party / Guild / Messages tab into `/pc`, `/gc`
  or `/msg`: the same command you would type yourself, sent only when you press Enter.
- **Chat filters**, **rarity backgrounds**, the **inventory animation**, **damage tilt** and the **particle limiter**
  only change what you see.
- **Auto update** downloads the mod jar from the update address built into it (it talks to that host, not to
  Minecraft servers).
- **Image previews** download images from links in chat (the image host sees your IP address).

Other popular SkyBlock mods offer similar features, but that does not make them allowed. Leave a feature off if in doubt.

**Before joining, check Hypixel's current rules yourself:**

- Allowed modifications: <https://support.hypixel.net/hc/en-us/articles/6472550754962> — at the time of writing it
  allows performance, aesthetic and brightness mods, bans anything that changes how the client talks to the server, and
  says anything not clearly in an allowed category should be treated as disallowed.
- Supported versions: Hypixel's support article on versions (<https://support.hypixel.net/hc/en-us/articles/360019634940>).
  Sky Visuals is built for Minecraft **26.2**; check that page for whether Hypixel accepts it before relying on the
  mod there.

That is not a guarantee it is allowed. Use it at your own risk on any server; server rules change, and only the server
staff decide what is allowed.
