package dev.skyvisuals.combat;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Extra sounds when you hit something, kill something or break a block, played only for you. The hit sound can replace
 * vanilla's player attack sounds and the kill sound the mob's death sound. Kill sounds include styles modelled on the
 * SkyBlock weapon kill runes (approximations from vanilla sounds; the exact rune sounds are not documented). Nothing
 * about the hit, the kill or the block changes.
 */
public final class CustomSounds {
	public static final String NONE = "NONE";
	/** Name shown in settings to vanilla sound id. */
	public static final Map<String, String> SOUNDS = new LinkedHashMap<>();
	/** Kill sound styles: name to the notes played together. */
	public static final Map<String, List<Note>> KILL_SOUNDS = new LinkedHashMap<>();
	/** How long after your hit a death still counts as your kill. */
	static final long KILL_WINDOW_MS = 6000;
	/** Entities you hit recently: entity id to the time of the hit. */
	private static final Map<Integer, Long> RECENT_HITS = new LinkedHashMap<>();

	/** One sound of a kill style: vanilla sound id, pitch and volume factor. */
	public record Note(String id, float pitch, float volume) {}

	static {
		SOUNDS.put(NONE, "");
		SOUNDS.put("DING", "entity.experience_orb.pickup");
		SOUNDS.put("PLING", "block.note_block.pling");
		SOUNDS.put("BELL", "block.note_block.bell");
		SOUNDS.put("CHIME", "block.amethyst_block.chime");
		SOUNDS.put("BASS", "block.note_block.basedrum");
		SOUNDS.put("CLICK", "ui.button.click");
		SOUNDS.put("CRIT", "entity.player.attack.crit");
		SOUNDS.put("ANVIL", "block.anvil.land");
		SOUNDS.put("POP", "entity.chicken.egg");
		SOUNDS.put("GLASS", "block.glass.break");
		SOUNDS.put("LEVEL_UP", "entity.player.levelup");

		KILL_SOUNDS.put(NONE, List.of());
		// Rune styles (SkyBlock weapon kill runes).
		KILL_SOUNDS.put("BLOOD_RUNE", List.of(new Note("entity.slime.squish", 0.7F, 1), new Note("block.honey_block.break", 0.6F, 0.8F)));
		KILL_SOUNDS.put("SNOW_RUNE", List.of(new Note("block.snow.break", 1.0F, 1), new Note("block.glass.break", 1.6F, 0.4F)));
		KILL_SOUNDS.put("LIGHTNING_RUNE", List.of(new Note("entity.lightning_bolt.thunder", 1.4F, 0.35F), new Note("entity.lightning_bolt.impact", 1.0F, 0.6F)));
		KILL_SOUNDS.put("MUSIC_RUNE", List.of(new Note("block.note_block.harp", 1.0F, 1), new Note("block.note_block.harp", 1.26F, 1), new Note("block.note_block.harp", 1.5F, 1)));
		KILL_SOUNDS.put("HEARTS_RUNE", List.of(new Note("block.note_block.chime", 1.4F, 0.9F), new Note("entity.experience_orb.pickup", 1.2F, 0.6F)));
		KILL_SOUNDS.put("SPIRIT_RUNE", List.of(new Note("entity.allay.ambient_without_item", 1.2F, 1), new Note("entity.vex.ambient", 1.4F, 0.5F)));
		KILL_SOUNDS.put("SOULTWIST_RUNE", List.of(new Note("particle.soul_escape", 0.8F, 1), new Note("entity.vex.ambient", 0.7F, 0.6F)));
		KILL_SOUNDS.put("JERRY_RUNE", List.of(new Note("entity.villager.ambient", 1.0F, 1)));
		KILL_SOUNDS.put("PESTILENCE_RUNE", List.of(new Note("entity.zombie.infect", 1.0F, 0.8F), new Note("entity.slime.squish_small", 0.6F, 0.8F)));
		KILL_SOUNDS.put("BARK_TUNES_RUNE", List.of(new Note("entity.wolf_angry.ambient", 1.0F, 1), new Note("entity.wolf.ambient", 1.2F, 0.7F)));
		KILL_SOUNDS.put("MEOW_MUSIC_RUNE", List.of(new Note("entity.cat.ambient", 1.0F, 1), new Note("block.note_block.harp", 1.5F, 0.4F)));
		KILL_SOUNDS.put("HEARTSPLOSION_RUNE", List.of(new Note("entity.firework_rocket.blast", 1.0F, 0.9F), new Note("block.note_block.chime", 1.5F, 0.6F)));
		KILL_SOUNDS.put("EXPLOSIFALL_RUNE", List.of(new Note("entity.generic.explode", 1.3F, 0.35F), new Note("entity.firework_rocket.blast_far", 1.0F, 0.7F)));
		// Simple sounds.
		for (Map.Entry<String, String> e : SOUNDS.entrySet()) {
			if (!e.getKey().equals(NONE)) KILL_SOUNDS.put(e.getKey(), List.of(new Note(e.getValue(), 1.0F, 1)));
		}
	}

	private CustomSounds() {}

	public static List<String> names() {
		return List.copyOf(SOUNDS.keySet());
	}

	public static List<String> killNames() {
		return List.copyOf(KILL_SOUNDS.keySet());
	}

	private static SkyVisualsConfig.Combat cfg() {
		return SkyVisualsClient.cfg().combat;
	}

	/** You attacked an entity (client side). Plays the hit sound and remembers it for kill detection. */
	public static void onHit(Entity target) {
		play(cfg().hitSound);
		if (target instanceof LivingEntity && (!NONE.equals(cfg().killSound) || cfg().killMessages)) {
			synchronized (RECENT_HITS) {
				RECENT_HITS.put(target.getId(), Util.getMillis());
			}
		}
	}

	public static void onBlockBroken() {
		play(cfg().breakSound);
	}

	/** Plays one of {@link #SOUNDS} for you only, at the configured volume and pitch. */
	public static void play(String name) {
		String id = SOUNDS.get(name);
		if (id == null || id.isEmpty()) return;
		playNote(new Note(id, 1.0F, 1.0F));
	}

	/** Kills detected so far (for tests). */
	public static int killsPlayed;

	/** A kill of yours was detected: count it and play the kill sound. */
	private static void onKill(String mob) {
		killsPlayed++;
		playKill(cfg().killSound);
		if (cfg().killMessages) {
			String line = killMessage(cfg().killMessageList, mob, RANDOM_PICK.nextInt(1000));
			if (!line.isEmpty()) dev.skyvisuals.commands.PartyCommands.local(line, net.minecraft.ChatFormatting.GRAY);
		}
	}

	private static final java.util.Random RANDOM_PICK = new java.util.Random();

	/** One of the ";"-separated messages (picked by {@code pick}) with {mob} filled in, or "". Pure (unit-tested). */
	public static String killMessage(String list, String mob, int pick) {
		List<String> options = java.util.Arrays.stream(list.split(";")).map(String::strip).filter(s -> !s.isEmpty()).toList();
		return options.isEmpty() ? "" : options.get(pick % options.size()).replace("{mob}", mob);
	}

	/** Plays a kill style for you only. */
	public static void playKill(String name) {
		List<Note> notes = KILL_SOUNDS.get(name);
		if (notes != null) notes.forEach(CustomSounds::playNote);
	}

	private static void playNote(Note n) {
		SkyVisualsConfig.Combat c = cfg();
		SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(n.id()));
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, c.soundPitch * n.pitch(), c.soundVolume * n.volume()));
	}

	/** Each client tick: a mob you hit recently that is now dying is your kill. */
	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			synchronized (RECENT_HITS) {
				RECENT_HITS.clear();
			}
			return;
		}
		long now = Util.getMillis();
		List<String> killed = new ArrayList<>();
		synchronized (RECENT_HITS) {
			for (Iterator<Map.Entry<Integer, Long>> it = RECENT_HITS.entrySet().iterator(); it.hasNext(); ) {
				Map.Entry<Integer, Long> e = it.next();
				Entity entity = mc.level.getEntity(e.getKey());
				if (now - e.getValue() > KILL_WINDOW_MS || entity == null) {
					it.remove();
				} else if (entity instanceof LivingEntity living && living.isDeadOrDying()) {
					it.remove();
					killed.add(ChatTextName.of(entity));
				}
			}
		}
		for (String mob : killed) onKill(mob);
	}

	/** A mob's death sound is about to play: when it is your kill, it counts now and may be replaced. */
	private static String claimKillAt(double x, double y, double z) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return null;
		long now = Util.getMillis();
		synchronized (RECENT_HITS) {
			for (Iterator<Map.Entry<Integer, Long>> it = RECENT_HITS.entrySet().iterator(); it.hasNext(); ) {
				Map.Entry<Integer, Long> e = it.next();
				Entity entity = mc.level.getEntity(e.getKey());
				if (entity != null && now - e.getValue() <= KILL_WINDOW_MS && entity.distanceToSqr(x, y, z) < 9) {
					it.remove();
					return ChatTextName.of(entity);
				}
			}
		}
		return null;
	}

	/** Death sound ids look like {@code entity.zombie.death}. Pure (unit-tested). */
	public static boolean isDeathSound(Identifier id) {
		return id.getPath().startsWith("entity.") && id.getPath().endsWith(".death");
	}

	/**
	 * Whether a sound about to play is muted: vanilla player attack sounds while a hit sound replaces them, and the
	 * death sound of your kill while a kill sound replaces it (the kill sound plays instead).
	 */
	public static boolean muted(SoundInstance sound) {
		if (SkyVisualsClient.configManager() == null) return false;
		SkyVisualsConfig.Combat c = cfg();
		Identifier id = sound.getIdentifier();
		if (!id.getNamespace().equals("minecraft")) return false;
		if (c.replaceHitSound && !NONE.equals(c.hitSound) && id.getPath().startsWith("entity.player.attack.")) return true;
		if (!NONE.equals(c.killSound) && isDeathSound(id)) {
			String mob = claimKillAt(sound.getX(), sound.getY(), sound.getZ());
			if (mob == null) return false;
			onKill(mob);
			return c.replaceKillSound;
		}
		return false;
	}

	/** Test hook: whether an entity is waiting for kill detection. */
	public static boolean tracking(int entityId) {
		synchronized (RECENT_HITS) {
			return RECENT_HITS.containsKey(entityId);
		}
	}
}

/** A mob's display name without colours or SkyBlock level / health decorations. */
final class ChatTextName {
	private ChatTextName() {}

	static String of(Entity entity) {
		String n = dev.skyvisuals.chat.ChatText.plain(entity.getName().getString()).strip();
		return n.isEmpty() ? "That mob" : n;
	}
}
