package dev.skyvisuals;

import dev.skyvisuals.chat.EmotePicker;
import dev.skyvisuals.chat.Emotes;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.hud.GifFrames;
import dev.skyvisuals.hud.HudSprites;
import dev.skyvisuals.skyblock.AbilityCooldowns;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RoundSixTest {
	private static final Map<String, String> ALL = Emotes.table(true, "");

	@Test
	void emotePickerFindsColonWords() {
		EmotePicker.Match m = EmotePicker.find("hi :sh", 6, ALL);
		assertNotNull(m);
		assertEquals(3, m.start());
		assertEquals(":shrug:", m.entries().getFirst().getKey());
		assertNull(EmotePicker.find("hi :", 4, ALL), "needs a letter after the colon");
		assertNull(EmotePicker.find("hi there", 8, ALL));
		assertNull(EmotePicker.find(":sh", 3, Map.of()), "nothing to match");
		assertNull(EmotePicker.find("/pc :sh", 2, ALL), "not while typing the command name");
		assertNotNull(EmotePicker.find("/pc :sh", 7, ALL), "but in the message part of a command");
		assertTrue(EmotePicker.find("a :", 3, ALL) == null);
		assertTrue(EmotePicker.find(":s", 2, ALL).entries().size() <= EmotePicker.MAX_ROWS);
	}

	@Test
	void abilityLoreParsing() {
		AbilityCooldowns.Ability a = AbilityCooldowns.parse(List.of(
			"Gyrokinetic Wand", "Ability: Gravity Storm  RIGHT CLICK", "Create a large rift...", "Mana Cost: 1200", "Cooldown: 30s", "LEGENDARY WAND"));
		assertEquals("Gravity Storm", a.name());
		assertEquals(30, a.cooldown(), 1e-9);
		AbilityCooldowns.Ability b = AbilityCooldowns.parse(List.of("Ability: Wither Impact  RIGHT CLICK", "Mana Cost: 150"));
		assertEquals("Wither Impact", b.name());
		assertEquals(0, b.cooldown(), 1e-9, "no cooldown line");
		assertEquals("", AbilityCooldowns.parse(List.of("Damage: +100", "Cooldown: 5s")).name(), "cooldown without an ability is ignored");
		assertEquals(0.5, AbilityCooldowns.parse(List.of("Ability: Instant Transmission RIGHT CLICK", "Cooldown: 0.5s")).cooldown(), 1e-9);
	}

	@Test
	void abilityMessages() {
		assertEquals("Gravity Storm", AbilityCooldowns.usedAbility("2000/2000❤   -1,200 Mana (Gravity Storm)   800/2000✎ Mana"));
		assertNull(AbilityCooldowns.usedAbility("2000/2000❤   800/2000✎ Mana"));
		assertEquals(12, AbilityCooldowns.cooldownMessage("This ability is on cooldown for 12s."), 1e-9);
		assertEquals(-1, AbilityCooldowns.cooldownMessage("hello"), 1e-9);
		AbilityCooldowns.set("Test Ability", 1000, 10_000);
		assertEquals(1.0F, AbilityCooldowns.remaining("test ability", 1000), 1e-6);
		assertEquals(0.5F, AbilityCooldowns.remaining("Test Ability", 6000), 1e-6);
		assertEquals(0, AbilityCooldowns.remaining("Test Ability", 11_000), 1e-6);
	}

	@Test
	void spriteFrameTiming() {
		int[] ends = {100, 150, 400};
		assertEquals(0, HudSprites.frameAt(0, ends));
		assertEquals(1, HudSprites.frameAt(120, ends));
		assertEquals(2, HudSprites.frameAt(399, ends));
		assertEquals(0, HudSprites.frameAt(400, ends), "loops");
		assertEquals(0, HudSprites.frameAt(5, new int[0]));
	}

	@Test
	void gifDecodesWithDelays(@TempDir Path dir) throws Exception {
		Path gif = dir.resolve("anim.gif");
		ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
		try (ImageOutputStream out = ImageIO.createImageOutputStream(gif.toFile())) {
			writer.setOutput(out);
			writer.prepareWriteSequence(null);
			int[] colors = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF};
			for (int i = 0; i < 3; i++) {
				BufferedImage img = new BufferedImage(40, 400, BufferedImage.TYPE_INT_ARGB);
				for (int y = 0; y < 400; y++) for (int x = 0; x < 40; x++) img.setRGB(x, y, colors[i]);
				ImageTypeSpecifier type = ImageTypeSpecifier.createFromRenderedImage(img);
				IIOMetadata meta = writer.getDefaultImageMetadata(type, null);
				String format = meta.getNativeMetadataFormatName();
				IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);
				IIOMetadataNode gce = new IIOMetadataNode("GraphicControlExtension");
				gce.setAttribute("disposalMethod", "none");
				gce.setAttribute("userInputFlag", "FALSE");
				gce.setAttribute("transparentColorFlag", "FALSE");
				gce.setAttribute("delayTime", String.valueOf(5 * (i + 1)));
				gce.setAttribute("transparentColorIndex", "0");
				root.appendChild(gce);
				meta.setFromTree(format, root);
				writer.writeToSequence(new IIOImage(img, null, meta), null);
			}
			writer.endWriteSequence();
		} finally {
			writer.dispose();
		}
		GifFrames.Decoded d = GifFrames.read(gif, 10, 200);
		assertEquals(3, d.frames().size());
		assertEquals(List.of(50, 100, 150), d.delaysMs());
		assertEquals(200, d.frames().getFirst().getHeight(), "scaled down to the max height");
		assertEquals(20, d.frames().getFirst().getWidth());
		assertEquals(0xFF00FF00, d.frames().get(1).getRGB(10, 100) | 0xFF000000);
	}

	@Test
	void newDefaultsAreOff() {
		SkyVisualsConfig c = new SkyVisualsConfig();
		assertEquals("NONE", c.cosmetics.cape);
		assertEquals("NONE", c.cosmetics.wings);
		assertFalse(c.cosmetics.halo);
		assertEquals("NONE", c.combat.hitSound);
		assertFalse(c.skyblock.abilityCooldowns);
		assertFalse(c.itemAnimation.noCooldownDip);
		assertEquals(4, c.hud.sprites.size());
	}
}
