package dev.skyvisuals;

import dev.skyvisuals.chat.NameMenu;
import dev.skyvisuals.config.ShareCode;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.inventory.ItemRenames;
import dev.skyvisuals.inventory.TooltipCopy;
import dev.skyvisuals.world.DianaHelper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UtilityBatchTest {
	@Test
	void shareCodeLeavesPersonalValuesOut() {
		SkyVisualsConfig mine = new SkyVisualsConfig();
		mine.commands.hypixelApiKey = "secret-key";
		mine.commands.whitelist = "Friend";
		mine.skyblock.itemNames.put("uuid:abc", "My Sword");
		mine.slotLocks.locked.add(3);
		mine.visuals.clickSound = SkyVisualsConfig.ClickSound.PLING;
		mine.chat.nameMenu = true;
		String code = ShareCode.export(mine);
		assertTrue(code.startsWith(ShareCode.PREFIX));

		SkyVisualsConfig friend = new SkyVisualsConfig();
		friend.commands.hypixelApiKey = "friend-key";
		SkyVisualsConfig read = ShareCode.read(code, friend);
		assertEquals(SkyVisualsConfig.ClickSound.PLING, read.visuals.clickSound);
		assertTrue(read.chat.nameMenu);
		assertEquals("friend-key", read.commands.hypixelApiKey);
		assertEquals("", read.commands.whitelist);
		assertTrue(read.skyblock.itemNames.isEmpty());
		assertTrue(read.slotLocks.locked.isEmpty());

		// the code itself has no trace of the key
		SkyVisualsConfig blank = new SkyVisualsConfig();
		assertEquals("", ShareCode.read(code, blank).commands.hypixelApiKey);
	}

	@Test
	void badShareCodesAreRefused() {
		SkyVisualsConfig local = new SkyVisualsConfig();
		assertThrows(IllegalArgumentException.class, () -> ShareCode.read("hello", local));
		assertThrows(IllegalArgumentException.class, () -> ShareCode.read(ShareCode.PREFIX + "!!!", local));
		assertThrows(IllegalArgumentException.class, () -> ShareCode.read(ShareCode.PREFIX + "AAAA", local));
		assertThrows(IllegalArgumentException.class, () -> ShareCode.read(null, local));
		String code = ShareCode.export(local);
		assertNotNull(ShareCode.read("  " + code + "\n", local));
	}

	@Test
	void senderNames() {
		assertEquals("Steve", NameMenu.senderName("Party > [MVP+] Steve: hi"));
		assertEquals("Alex_2", NameMenu.senderName("Guild > [VIP] Alex_2 [Officer]: gm"));
		assertEquals("Notch", NameMenu.senderName("[302] ⚔ [MVP++] Notch: wts hyperion"));
		assertEquals("Notch", NameMenu.senderName("[120] Notch: hello"));
		assertEquals("Bob", NameMenu.senderName("From [MVP+] Bob: you there?"));
		assertEquals("Bob", NameMenu.senderName("To Bob: yes"));
		assertEquals("Herobrine", NameMenu.senderName("Party Finder > Herobrine joined the dungeon group! (Mage Level 30)"));
		assertEquals("Jeb_", NameMenu.senderName("<Jeb_> vanilla chat"));
		assertNull(NameMenu.senderName("You dug out a Griffin Burrow! (1/4)"));
		assertNull(NameMenu.senderName("-----------------------------"));
		assertEquals("/p invite Steve", NameMenu.command(NameMenu.Entry.INVITE, "Steve", true));
		assertEquals("/msg Steve ", NameMenu.command(NameMenu.Entry.MESSAGE, "Steve", true));
		assertEquals("/sbpv pv Steve", NameMenu.command(NameMenu.Entry.PROFILE, "Steve", true), "SkyBlock Profile Viewer works outside lobbies");
		assertEquals("/viewprofile Steve", NameMenu.command(NameMenu.Entry.PROFILE, "Steve", false), "without it: Hypixel's lobby command");
		assertEquals("/ignore add Steve", NameMenu.command(NameMenu.Entry.IGNORE, "Steve", true));
	}

	@Test
	void renameKeys() {
		assertEquals("uuid:1234", ItemRenames.key("1234", "minecraft:diamond_sword", "Hyperion"));
		assertEquals("item:minecraft:stone|Stone", ItemRenames.key("", "minecraft:stone", "Stone"));
		assertEquals("item:minecraft:stone|Rock", ItemRenames.key(null, "minecraft:stone", "§aRock"));
		assertEquals("§cRed §lBold", ItemRenames.display("&cRed &lBold").getString());
		assertEquals("A & B", ItemRenames.display("A & B").getString());
	}

	@Test
	void tooltipCrop() {
		assertArrayEquals(new int[] {20, 40, 200, 100}, TooltipCopy.crop(10, 20, 100, 50, 2, 1920, 1080));
		assertArrayEquals(new int[] {0, 0, 30, 30}, TooltipCopy.crop(-5, -5, 20, 20, 2, 1920, 1080));
		assertArrayEquals(new int[] {1900, 1060, 20, 20}, TooltipCopy.crop(950, 530, 100, 100, 2, 1920, 1080));
		assertNull(TooltipCopy.crop(2000, 10, 50, 50, 2, 1920, 1080));
	}

	@Test
	void dianaLineAndCrossing() {
		List<double[]> pts = new ArrayList<>();
		for (int i = 1; i <= 8; i++) pts.add(new double[] {100 + i * 0.6, 70, 200 + i * 0.8});
		DianaHelper.Ray ray = DianaHelper.fit(pts, 100, 70, 200);
		assertNotNull(ray);
		assertEquals(0.6, ray.dx(), 1e-6);
		assertEquals(0.8, ray.dz(), 1e-6);
		// particles behind the start still point away from it
		DianaHelper.Ray back = DianaHelper.fit(pts, 110, 70, 215);
		assertNotNull(back);
		assertTrue(back.dx() < 0 && back.dz() < 0);
		assertNull(DianaHelper.fit(pts.subList(0, 2), 0, 0, 0));

		DianaHelper.Ray a = new DianaHelper.Ray(0, 70, 0, 1, 0);
		DianaHelper.Ray b = new DianaHelper.Ray(50, 70, -30, 0, 1);
		double[] at = DianaHelper.intersect(a, b);
		assertNotNull(at);
		assertEquals(50, at[0], 1e-6);
		assertEquals(0, at[1], 1e-6);
		assertNull(DianaHelper.intersect(a, new DianaHelper.Ray(0, 70, 10, 1, 0)), "parallel");
		assertNull(DianaHelper.intersect(a, new DianaHelper.Ray(50, 70, 30, 0, 1)), "crosses behind b");
	}
}
