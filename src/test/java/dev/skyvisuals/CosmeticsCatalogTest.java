package dev.skyvisuals;

import dev.skyvisuals.cosmetics.Accessories;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CosmeticsCatalogTest {
	@Test
	void everyBuiltInAccessoryBlockStaysInsideItsColourBand() {
		// A block's box UVs span 2*(w+d) by (d+h) pixels from (u, v); outside its 64-wide band they would pick up the
		// next colour. Designed accessories are models instead and have no blocks.
		for (Accessories.Accessory a : Accessories.ALL.values()) {
			// the vanilla fox is the game's own model: neither blocks nor a design
			if (a.id().equals(dev.skyvisuals.cosmetics.NeckFox.ID)) continue;
			assertEquals(a.design() == null, !a.blocks().isEmpty(), a.id());
			for (Accessories.Block b : a.blocks()) {
				float uw = 2 * (b.w() + b.d()), vh = b.d() + b.h();
				assertTrue(b.u() >= 0 && b.u() + uw <= 64 && b.v() + vh <= a.palette().length * Accessories.BAND, a.id() + " block " + b + " fits");
				assertEquals(b.v() / Accessories.BAND, (int) Math.ceil(b.v() + vh - 1) / Accessories.BAND, a.id() + " band");
			}
		}
	}

	@Test
	void everySlotHasChoicesAndIdsAreUnique() {
		Set<String> seen = new HashSet<>();
		for (Accessories.Slot slot : Accessories.Slot.values()) {
			var ids = Accessories.ids(slot);
			assertEquals(Accessories.NONE, ids.getFirst());
			assertTrue(ids.size() >= 4, slot + " has a few choices");
			for (String id : ids.subList(1, ids.size())) assertTrue(seen.add(id), "unique id " + id);
		}
		assertEquals("NONE", new dev.skyvisuals.config.SkyVisualsConfig().cosmetics.hat, "accessories are off by default");
	}

	@Test
	void designedAccessoriesLoadIntoEverySlot() {
		for (String id : new String[] {"PROPELLER_CAP", "JESTER_HAT", "CLOCKWORK_TOP_HAT", "TREASURE_CHEST", "DIAMOND_TOOLS", "BABY_AXOLOTL", "MINI_CREEPER"})
			assertNotNull(Accessories.get(id), id);
		assertEquals(java.util.List.of("NONE", "PROPELLER_CAP", "JESTER_HAT", "STAR_CIRCLET", "BUNNY_EARS", "CLOCKWORK_TOP_HAT"),
			Accessories.ids(Accessories.Slot.HEAD), "only the new hats ship");
		for (Accessories.Slot slot : java.util.List.of(Accessories.Slot.BACK, Accessories.Slot.SHOULDER)) assertTrue(Accessories.ids(slot).size() >= 14, slot + " has the designs");
		assertEquals(Accessories.Slot.HEAD, Accessories.get("JESTER_HAT").slot());
		assertEquals("Clockwork Top Hat", Accessories.get("CLOCKWORK_TOP_HAT").name());
		for (var m : dev.skyvisuals.cosmetics.DesignModels.ALL.values()) {
			String file = "/assets/skyvisuals/" + m.texture().getPath();
			assertNotNull(getClass().getResource(file), file);
		}
		assertEquals(15, dev.skyvisuals.cosmetics.DesignModels.ids(dev.skyvisuals.cosmetics.DesignModels.Slot.SHOULDER).size());
	}

	@Test
	void designedCapesAndWingsShipTheirTextures() {
		for (String id : dev.skyvisuals.cosmetics.AnimatedCapes.PIXEL) {
			assertTrue(dev.skyvisuals.cosmetics.Cosmetics.CAPES.contains(id), id);
			assertArrayEquals(new int[] {512, 256}, dev.skyvisuals.cosmetics.Cosmetics.capeTextureSize(id), id);
			for (int f = 0; f < 8; f++) {
				String file = "/assets/skyvisuals/textures/cosmetics/capes/" + id.toLowerCase() + "_" + f + ".png";
				assertNotNull(getClass().getResource(file), file);
			}
		}
		for (String id : dev.skyvisuals.cosmetics.Cosmetics.WINGS) {
			assertTrue(id.equals("NONE") || dev.skyvisuals.cosmetics.DesignModels.get(id) != null, id + " is a designed wing");
		}
	}

	@Test
	void designedModelsMoveExactlyAsDesigned() throws Exception {
		// The importer saved bone poses from the design board; the Java port of its animation must match them.
		assertEquals(java.util.List.of("SERAPH", "PEACOCK", "DRAGONFLY", "VALKYRIE_BLADES", "HOLOGRAM"),
			dev.skyvisuals.cosmetics.DesignModels.ids(dev.skyvisuals.cosmetics.DesignModels.Slot.WINGS), "only the new wings ship");
		int checked = 0;
		try (var in = getClass().getResourceAsStream("/assets/skyvisuals/cosmetics/models.json")) {
			for (var e : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray()) {
				var o = e.getAsJsonObject();
				var m = dev.skyvisuals.cosmetics.DesignModels.get(o.get("id").getAsString());
				assertNotNull(m);
				if (m.slot() == dev.skyvisuals.cosmetics.DesignModels.Slot.WINGS) assertTrue(dev.skyvisuals.cosmetics.Cosmetics.WINGS.contains(m.id()), m.id() + " is listed");
				for (var se : o.getAsJsonArray("samples")) {
					var sm = se.getAsJsonObject();
					float fly = sm.get("mode").getAsString().equals("fly") ? 1 : 0;
					float[][] pose = dev.skyvisuals.cosmetics.DesignModels.pose(m, sm.get("t").getAsDouble(), fly);
					var bones = sm.getAsJsonArray("bones");
					assertEquals(bones.size(), pose.length, m.id());
					for (int i = 0; i < pose.length; i++) {
						var bo = bones.get(i).getAsJsonObject();
						String at = m.id() + " " + sm.get("mode").getAsString() + " t=" + sm.get("t").getAsDouble() + " bone " + i;
						for (int k = 0; k < 9; k++) assertEquals(bo.getAsJsonArray("R").get(k).getAsFloat(), pose[i][k], 2e-4, at);
						for (int k = 0; k < 3; k++) assertEquals(bo.getAsJsonArray("t").get(k).getAsFloat(), pose[i][9 + k], 2e-3, at);
						checked++;
					}
				}
			}
		}
		assertTrue(checked > 400, "checked " + checked + " bone poses");
	}

	@Test
	void animatedCapesCycleAndAreListed() {
		for (String id : dev.skyvisuals.cosmetics.AnimatedCapes.IDS) assertTrue(dev.skyvisuals.cosmetics.Cosmetics.CAPES.contains(id), id);
		assertTrue(dev.skyvisuals.cosmetics.AnimatedCapesTestAccess.frames() > 1);
		assertEquals(0, dev.skyvisuals.cosmetics.AnimatedCapesTestAccess.frameAt(0, 16));
		assertNotEquals(dev.skyvisuals.cosmetics.AnimatedCapesTestAccess.frameAt(0, 16), dev.skyvisuals.cosmetics.AnimatedCapesTestAccess.frameAt(500, 16));
		assertEquals(0xFF, dev.skyvisuals.cosmetics.AnimatedCapesTestAccess.pixel("AURORA", 10, 10, 0.3F) >>> 24, "capes are opaque");
	}
}
