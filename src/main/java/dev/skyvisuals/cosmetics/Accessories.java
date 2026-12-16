package dev.skyvisuals.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyvisuals.SkyVisualsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3D accessories made of coloured blocks: hats on the head, items on the back and little buddies on the right
 * shoulder. The first few are built in code and coloured from a palette texture made at runtime (colour i is a solid
 * band, and a block of colour i takes its UVs from that band). The designed ones are {@link DesignModels}, drawn and
 * animated as designed.
 */
public final class Accessories {
	public static final String NONE = "NONE";

	/** Where an accessory is worn; coordinates are relative to that model part. */
	public enum Slot { HEAD, BACK, SHOULDER }

	/**
	 * An accessory: {@code palette} gives its swatch colours; a built-in one is {@code blocks} on a palette texture, a
	 * designed one is its {@code design} (and has no blocks).
	 */
	public record Accessory(String id, String name, Slot slot, int[] palette, DesignModels.Model design, List<Block> blocks) {}

	/**
	 * A block: where its box UVs start, its corner and size in pixels, and a turn (radians, applied z, y, x like any
	 * model part) about the pivot {@code px, py, pz}.
	 */
	public record Block(int u, int v, float x, float y, float z, float w, float h, float d,
			float px, float py, float pz, float xRot, float yRot, float zRot) {
		boolean turned() {
			return xRot != 0 || yRot != 0 || zRot != 0;
		}
	}

	/** Rows of texture per palette colour; a block's box UVs (2*(w+d) by d+h) must fit inside its colour's band. */
	public static final int BAND = 32;

	public static final Map<String, Accessory> ALL = new LinkedHashMap<>();
	private static final Map<String, ModelPart> MODELS = new LinkedHashMap<>();
	private static final Map<String, Identifier> TEXTURES = new LinkedHashMap<>();

	private static Builder of(String id, String name, Slot slot, int... palette) {
		return new Builder(id, name, slot, palette);
	}

	static {
		// ---- hats (head: x -4..4, y -8..0, z -4..4, the face is at -z) ----
		of("TOP_HAT", "Top Hat", Slot.HEAD, 0xFF1E1E24, 0xFFB23A48)
			.box(0, -5.5F, -8.6F, -5.5F, 11, 1, 11).box(0, -3.5F, -15.5F, -3.5F, 7, 7, 7).box(1, -3.6F, -10.2F, -3.6F, 7.2F, 1.4F, 7.2F).add();
		of("CROWN", "Crown", Slot.HEAD, 0xFFF2C230, 0xFFE0344A, 0xFF3FA9F5)
			.box(0, -4.6F, -10, -4.6F, 9.2F, 2, 0.6F).box(0, -4.6F, -10, 4, 9.2F, 2, 0.6F)
			.box(0, -4.6F, -10, -4.6F, 0.6F, 2, 9.2F).box(0, 4, -10, -4.6F, 0.6F, 2, 9.2F)
			.box(0, -4.6F, -12, -4.6F, 1.2F, 2, 0.6F).box(0, -0.6F, -12.6F, -4.6F, 1.2F, 2.6F, 0.6F).box(0, 3.4F, -12, -4.6F, 1.2F, 2, 0.6F)
			.box(0, -4.6F, -12, 4, 1.2F, 2, 0.6F).box(0, -0.6F, -12.6F, 4, 1.2F, 2.6F, 0.6F).box(0, 3.4F, -12, 4, 1.2F, 2, 0.6F)
			.box(1, -0.7F, -9.6F, -4.9F, 1.4F, 1.2F, 0.4F).box(2, -3.2F, -9.5F, -4.8F, 1, 1, 0.3F).box(2, 2.2F, -9.5F, -4.8F, 1, 1, 0.3F).add();
		of("CAT_EARS", "Cat Ears", Slot.HEAD, 0xFF2B2B33, 0xFFF4A6C8)
			.box(0, -3.9F, -10.6F, -0.6F, 2.4F, 2.6F, 1.2F).box(1, -3.4F, -10, -0.75F, 1.4F, 1.6F, 0.2F)
			.box(0, 1.5F, -10.6F, -0.6F, 2.4F, 2.6F, 1.2F).box(1, 2, -10, -0.75F, 1.4F, 1.6F, 0.2F).add();
		of("HEADPHONES", "Headphones", Slot.HEAD, 0xFF26262E, 0xFF4DD4E8)
			.box(0, -4.7F, -9.3F, -0.8F, 9.4F, 1, 1.6F).box(0, -4.9F, -9.3F, -0.8F, 0.6F, 4.5F, 1.6F).box(0, 4.3F, -9.3F, -0.8F, 0.6F, 4.5F, 1.6F)
			.box(1, -5.7F, -5.2F, -1.8F, 1.4F, 3.4F, 3.6F).box(1, 4.3F, -5.2F, -1.8F, 1.4F, 3.4F, 3.6F).add();
		of("PARTY_HAT", "Party Hat", Slot.HEAD, 0xFFFF6FA5, 0xFFFFD54F, 0xFFFFFFFF)
			.box(0, -3, -10, -3, 6, 2, 6).box(1, -2.2F, -12, -2.2F, 4.4F, 2, 4.4F).box(0, -1.4F, -14, -1.4F, 2.8F, 2, 2.8F)
			.box(1, -0.7F, -15.8F, -0.7F, 1.4F, 1.8F, 1.4F).box(2, -0.9F, -17, -0.9F, 1.8F, 1.3F, 1.8F).add();
		of("DEVIL_HORNS", "Devil Horns", Slot.HEAD, 0xFFB3202A, 0xFF6E0F16)
			.box(0, -4.3F, -10, -1, 1.8F, 2.4F, 1.8F).box(0, -4.9F, -11.8F, -0.8F, 1.3F, 2.2F, 1.4F).box(1, -5.3F, -13.4F, -0.6F, 0.9F, 1.8F, 1)
			.box(0, 2.5F, -10, -1, 1.8F, 2.4F, 1.8F).box(0, 3.6F, -11.8F, -0.8F, 1.3F, 2.2F, 1.4F).box(1, 4.4F, -13.4F, -0.6F, 0.9F, 1.8F, 1).add();

		// ---- back (body: x -4..4, y 0..12, z -2..2, the back is at +z) ----
		of("BACKPACK", "Backpack", Slot.BACK, 0xFF8A5A34, 0xFF6B4426, 0xFFD9B44A)
			.box(0, -3.5F, 1, 2.1F, 7, 8, 3).box(1, -3.6F, 0.8F, 4.9F, 7.2F, 3.4F, 0.5F).box(1, -2.5F, 5.5F, 5, 5, 3, 0.7F)
			.box(2, -0.5F, 3.6F, 5.3F, 1, 1, 0.3F).add();
		of("BACK_SWORD", "Back Sword", Slot.BACK, 0xFF6FE3E8, 0xFFF2C230, 0xFF6B4426)
			.tilted(0, -0.5F, -5, 2.4F, 1, 11, 0.5F, 0.7F).tilted(1, -2, 5.6F, 2.3F, 4, 1, 0.7F, 0.7F)
			.tilted(2, -0.5F, 6.6F, 2.4F, 1, 3, 0.5F, 0.7F).tilted(1, -0.75F, 9.6F, 2.35F, 1.5F, 1, 0.6F, 0.7F).add();
		of("JETPACK", "Jetpack", Slot.BACK, 0xFFC7CCD6, 0xFFE0344A, 0xFF2E3138, 0xFFFF9A3C)
			.box(0, -3.7F, 1.5F, 2.1F, 3, 7, 2.8F).box(0, 0.7F, 1.5F, 2.1F, 3, 7, 2.8F).box(1, -3.7F, 0.8F, 2.1F, 3, 0.8F, 2.8F).box(1, 0.7F, 0.8F, 2.1F, 3, 0.8F, 2.8F)
			.box(2, -3.2F, 8.5F, 2.5F, 2, 1, 2).box(2, 1.2F, 8.5F, 2.5F, 2, 1, 2).box(3, -2.7F, 9.5F, 3, 1, 1.6F, 1).box(3, 1.7F, 9.5F, 3, 1, 1.6F, 1).add();
		of("ORB", "Floating Orb", Slot.BACK, 0xFFB388FF, 0xFFFFFFFF)
			.box(0, -1.5F, 2, 5.5F, 3, 3, 3).box(1, -0.5F, 2.6F, 5.4F, 1, 1, 0.2F).add();

		// ---- shoulder buddies (body coordinates; the right arm's top is around x -8..-4, y 0) ----
		of("SLIME", "Slime Buddy", Slot.SHOULDER, 0xFF6CC349, 0xFF1F3A16, 0xFF4E9A35)
			.box(0, -7.6F, -3.4F, -1.6F, 3.2F, 3.2F, 3.2F).box(1, -7, -2.6F, -1.7F, 0.6F, 0.7F, 0.15F).box(1, -5.6F, -2.6F, -1.7F, 0.6F, 0.7F, 0.15F)
			.box(2, -6.6F, -1.3F, -1.7F, 1.2F, 0.4F, 0.15F).add();
		of("CHICK", "Chick Buddy", Slot.SHOULDER, 0xFFFFE066, 0xFFFF9A3C, 0xFF1E1E24)
			.box(0, -7.4F, -2.8F, -1.2F, 2.6F, 2.4F, 2.4F).box(0, -7.1F, -4.6F, -1.4F, 2, 1.9F, 2).box(1, -6.5F, -3.9F, -1.9F, 0.8F, 0.5F, 0.6F)
			.box(2, -6.9F, -4.2F, -1.45F, 0.4F, 0.4F, 0.1F).box(2, -5.7F, -4.2F, -1.45F, 0.4F, 0.4F, 0.1F).add();
		of("BEE", "Bee Buddy", Slot.SHOULDER, 0xFFFFC93C, 0xFF1E1E24, 0xFFE8F6FF)
			.box(0, -7.6F, -3.4F, -1.4F, 3, 2.4F, 3).box(1, -7.65F, -3.45F, -0.1F, 3.1F, 2.5F, 0.6F).box(1, -7.65F, -3.45F, 1.0F, 3.1F, 2.5F, 0.4F)
			.box(2, -7.1F, -4.1F, -0.4F, 0.8F, 0.4F, 1.8F).box(2, -5.7F, -4.1F, -0.4F, 0.8F, 0.4F, 1.8F)
			.box(1, -7.1F, -2.6F, -1.45F, 0.5F, 0.5F, 0.1F).box(1, -5.6F, -2.6F, -1.45F, 0.5F, 0.5F, 0.1F).add();
		of("GHOST", "Ghost Buddy", Slot.SHOULDER, 0xFFF4F4FA, 0xFF1E1E24)
			.box(0, -7.4F, -4.4F, -1.4F, 2.8F, 3.6F, 2.8F).box(0, -7.4F, -0.8F, -1.4F, 0.8F, 0.6F, 2.8F).box(0, -5.4F, -0.8F, -1.4F, 0.8F, 0.6F, 2.8F)
			.box(1, -6.8F, -3.4F, -1.5F, 0.5F, 0.8F, 0.15F).box(1, -5.6F, -3.4F, -1.5F, 0.5F, 0.8F, 0.15F).add();

		for (DesignModels.Model m : DesignModels.ALL.values()) {
			if (m.slot() == DesignModels.Slot.WINGS) continue;
			ALL.put(m.id(), new Accessory(m.id(), m.name(), Slot.valueOf(m.slot().name()), m.palette(), m, List.of()));
		}
	}

	private Accessories() {}

	/** Ids for a slot, "NONE" first. */
	public static List<String> ids(Slot slot) {
		List<String> out = new ArrayList<>();
		out.add(NONE);
		for (Accessory a : ALL.values()) if (a.slot() == slot) out.add(a.id());
		return out;
	}

	public static Accessory get(String id) {
		return id == null ? null : ALL.get(id);
	}

	/** The baked model of an accessory (built once). */
	public static ModelPart model(Accessory a) {
		return MODELS.computeIfAbsent(a.id(), id -> {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			int i = 0;
			for (Block b : a.blocks()) {
				CubeListBuilder cube = CubeListBuilder.create().texOffs(b.u(), b.v());
				if (!b.turned()) {
					cube.addBox(b.x(), b.y(), b.z(), b.w(), b.h(), b.d());
					root.addOrReplaceChild("b" + i++, cube, PartPose.ZERO);
				} else {
					cube.addBox(b.x() - b.px(), b.y() - b.py(), b.z() - b.pz(), b.w(), b.h(), b.d());
					root.addOrReplaceChild("b" + i++, cube, PartPose.offsetAndRotation(b.px(), b.py(), b.pz(), b.xRot(), b.yRot(), b.zRot()));
				}
			}
			return LayerDefinition.create(mesh, 64, a.palette().length * BAND).bakeRoot();
		});
	}

	/** The palette texture of a built-in accessory: one solid 64-wide band per colour (made once, nearest filtering). */
	public static Identifier palette(Accessory a) {
		return TEXTURES.computeIfAbsent(a.id(), id -> {
			NativeImage img = new NativeImage(64, a.palette().length * BAND, false);
			for (int c = 0; c < a.palette().length; c++) img.fillRect(0, c * BAND, 64, BAND, a.palette()[c]);
			Identifier tex = SkyVisualsClient.id("dynamic/accessory_" + id.toLowerCase(java.util.Locale.ROOT));
			Minecraft.getInstance().getTextureManager().register(tex, new DynamicTexture(() -> "Sky Visuals accessory " + id, img));
			return tex;
		});
	}

	private static final class Builder {
		private final String id;
		private final String name;
		private final Slot slot;
		private final int[] palette;
		private final List<Block> blocks = new ArrayList<>();

		Builder(String id, String name, Slot slot, int[] palette) {
			this.id = id;
			this.name = name;
			this.slot = slot;
			this.palette = palette;
		}

		Builder box(int color, float x, float y, float z, float w, float h, float d) {
			blocks.add(new Block(0, color * BAND + 1, x, y, z, w, h, d, 0, 0, 0, 0, 0, 0));
			return this;
		}

		/** A block tilted about z around the accessory's centre line (x 0, y 4 on the back). */
		Builder tilted(int color, float x, float y, float z, float w, float h, float d, float zRot) {
			blocks.add(new Block(0, color * BAND + 1, x, y, z, w, h, d, 0, 4, 0, 0, 0, zRot));
			return this;
		}

		void add() {
			ALL.put(id, new Accessory(id, name, slot, palette, null, List.copyOf(blocks)));
		}
	}
}
