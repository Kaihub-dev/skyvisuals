package dev.skyvisuals.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.render.GpuImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Cosmetics drawn only on your own client, on your own player: a cape (built-in designs or your own image), wings and a
 * halo. Other players never see them; nothing is sent.
 */
public final class Cosmetics {
	public static final String NONE = "NONE";
	public static final String CUSTOM = "CUSTOM";
	public static final List<String> CAPES = List.of(NONE, "SKY", "SUNSET", "OCEAN", "FLAME", "VOID", "AURORA", "STARFIELD", "RAINBOW", "EMBER",
		"NIGHT_SKY", "DRAGON_SCALE", "LAVA_ROCK", "OCEAN_WAVE", "CHERRY_BLOSSOM", "ROYAL_CAPE", "ENDERMAN", "SUNSET_PALM", "CIRCUIT_BOARD", "WITHER", CUSTOM);
	/** None, then the designed wings ({@link DesignModels}). */
	public static final List<String> WINGS = java.util.stream.Stream.concat(java.util.stream.Stream.of(NONE),
		DesignModels.ids(DesignModels.Slot.WINGS).stream()).toList();
	private static final Identifier CUSTOM_CAPE = SkyVisualsClient.id("cosmetics/custom_cape");
	private static long customLoadedAt = -1;
	private static boolean customOk;
	private static int customW = 64;
	private static int customH = 32;
	/** Frames of an animated custom cape (its image holds several 2:1 frames stacked top to bottom), or null. */
	private static Identifier[] customFrames;
	/** Your cloth cape (only one: it is only ever on your own player). */
	public static final CapePhysics CAPE = new CapePhysics();

	private Cosmetics() {}

	static SkyVisualsConfig.Cosmetics cfg() {
		return SkyVisualsClient.cfg().cosmetics;
	}

	/** Your cape image: {@code config/skyvisuals/cosmetics/cape.png} (64x32 cape layout, or any 2:1 multiple). */
	public static Path customCapeFile() {
		return SkyVisualsClient.configManager().assetDir().resolve("cosmetics").resolve("cape.png");
	}

	public static Identifier texture(String folder, String name) {
		return SkyVisualsClient.id("textures/cosmetics/" + folder + "/" + name.toLowerCase(java.util.Locale.ROOT) + ".png");
	}

	/** Cape texture for your player, or null for none. */
	public static @Nullable Identifier capeTexture() {
		return capeTexture(cfg().cape);
	}

	/** Texture of a cape choice (the current frame for animated ones), or null for none. */
	public static @Nullable Identifier capeTexture(String cape) {
		if (cape == null || NONE.equals(cape) || !CAPES.contains(cape)) return null;
		if (AnimatedCapes.isAnimated(cape)) return AnimatedCapes.current(cape);
		if (!CUSTOM.equals(cape)) return texture("capes", cape);
		Path file = customCapeFile();
		try {
			long modified = Files.exists(file) ? Files.getLastModifiedTime(file).toMillis() : 0;
			if (modified != customLoadedAt) {
				customLoadedAt = modified;
				customOk = false;
				customFrames = null;
				if (modified != 0) {
					try (InputStream in = Files.newInputStream(file)) {
						NativeImage img = NativeImage.read(in);
						customW = img.getWidth();
						int frameH = Math.max(1, customW / 2);
						int frames = img.getHeight() / frameH;
						if (frames > 1 && img.getHeight() % frameH == 0) {
							// an animated cape: 2:1 frames stacked from top to bottom
							customH = frameH;
							customFrames = new Identifier[frames];
							for (int f = 0; f < frames; f++) {
								NativeImage frame = new NativeImage(customW, frameH, false);
								img.copyRect(frame, 0, f * frameH, 0, 0, customW, frameH, false, false);
								customFrames[f] = SkyVisualsClient.id("cosmetics/custom_cape_" + f);
								Minecraft.getInstance().getTextureManager().register(customFrames[f], new GpuImage("Sky Visuals cape frame", frame));
							}
							img.close();
						} else {
							customH = img.getHeight();
							Minecraft.getInstance().getTextureManager().register(CUSTOM_CAPE, new GpuImage("Sky Visuals cape", img));
						}
						customOk = true;
					}
				}
			}
		} catch (Exception e) {
			SkyVisualsClient.LOGGER.warn("Custom cape could not be loaded from {}", file, e);
		}
		if (!customOk) return null;
		return customFrames != null ? customFrames[AnimatedCapes.frameAt(net.minecraft.util.Util.getMillis(), customFrames.length)] : CUSTOM_CAPE;
	}

	/** Your skin with the chosen cape (also used by the elytra; empty when the cloth cape draws it), or the skin unchanged. */
	public static PlayerSkin withCape(PlayerSkin skin) {
		Identifier cape = capeTexture();
		if (cape == null) return skin;
		ClientAsset.Texture tex = new ClientAsset.ResourceTexture(cape, cape);
		// With cloth physics the cape is drawn by CosmeticsLayer, so the stiff vanilla cape gets none (the elytra keeps it).
		return new PlayerSkin(skin.body(), cfg().clothPhysics ? null : tex, tex, skin.model(), skin.secure());
	}

	public static boolean isLocalPlayer(int entityId) {
		var player = Minecraft.getInstance().player;
		return player != null && player.getId() == entityId;
	}

	/** Texture size {w, h} of the cape texture in use (bundled designs are 256x128). */
	public static int[] capeTextureSize() {
		return capeTextureSize(cfg().cape);
	}

	/** Texture size {w, h} of a cape choice (one frame for animated ones; most bundled designs are 256x128). */
	public static int[] capeTextureSize(String cape) {
		if (CUSTOM.equals(cape)) return new int[] {customW, customH};
		return AnimatedCapes.isAnimated(cape) ? AnimatedCapes.size(cape) : new int[] {256, 128};
	}

	/** True when the cloth cape replaces the vanilla stiff cape model. */
	public static boolean clothCape() {
		return cfg().clothPhysics && capeTexture() != null;
	}

	/** Steps the cloth cape once per client tick. */
	public static void tick(Minecraft mc) {
		var p = mc.player;
		if (p == null || SkyVisualsClient.configManager() == null || !clothCape()) return;
		double yaw = Math.toRadians(p.yBodyRot);
		double height = p.isCrouching() ? 1.2 : 1.45;
		net.minecraft.world.phys.Vec3 anchor = p.position().add(Math.sin(yaw) * 0.13, height, -Math.cos(yaw) * 0.13);
		// clear a crouching back (tilted 0.5 rad) and the legs as far back as they swing (1.4 rad times the walk speed)
		double lean = CapePhysics.REST_FLARE + (p.isCrouching() ? CapePhysics.CROUCH_LEAN : 0);
		double legs = Math.max(CapePhysics.REST_FLARE, Math.sin(Math.min(1.2, 1.4 * p.walkAnimation.speed())));
		CAPE.tick(anchor, p.yBodyRot, cfg().capeStiffness, lean, legs);
	}
}
