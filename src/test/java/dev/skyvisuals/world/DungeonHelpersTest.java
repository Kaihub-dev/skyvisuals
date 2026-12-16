package dev.skyvisuals.world;

import dev.skyvisuals.skyblock.DungeonFloor;
import dev.skyvisuals.skyblock.DungeonParty;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DungeonHelpersTest {
	@Test
	void floorSevenIsReadFromTheSidebar() {
		assertTrue(DungeonFloor.onFloorSeven(List.of("12/02/26 m77CA", " ⏣ The Catacombs (M7)", "Time Elapsed: 5m")));
		assertTrue(DungeonFloor.onFloorSeven(List.of(" ⏣ The Cata🎂combs (F7)")));
		assertFalse(DungeonFloor.onFloorSeven(List.of(" ⏣ The Catacombs (M6)", "Cleared: 100%")));
		assertFalse(DungeonFloor.onFloorSeven(List.of(" ⏣ Dungeon Hub")));
		assertFalse(DungeonFloor.onFloorSeven(List.of()));
	}

	@Test
	void thePartyIsReadFromTheTabList() {
		List<DungeonParty.Member> party = DungeonParty.parse(List.of(
			"         Party (5)", "[312] Steve ♲ (Mage XLV)", "[289] [MVP+] Alex (Archer L)", "[201] Notch (DEAD)",
			"[150] jeb_ (Tank 7)", "[312] Steve (Mage XLV)", "Dungeon: Catacombs", "[99] Herobrine (Healer IX)", "[1] Extra (Berserk I)"));
		assertEquals(List.of(new DungeonParty.Member("Steve", "Mage", 45), new DungeonParty.Member("Alex", "Archer", 50),
			new DungeonParty.Member("Notch", "DEAD", 0), new DungeonParty.Member("jeb_", "Tank", 7),
			new DungeonParty.Member("Herobrine", "Healer", 9)), party);
		assertEquals(49, DungeonParty.level("XLIX"));
		assertEquals(0, DungeonParty.level(null));
	}

	@Test
	void eachMemberFillsOneRow() {
		assertArrayEquals(new String[] {"Steve", "Mage 45", "42"}, RelicJobSign.row(new DungeonParty.Member("Steve", "Mage", 45), 42.7));
		assertArrayEquals(new String[] {"Notch", "DEAD", "?"}, RelicJobSign.row(new DungeonParty.Member("Notch", "DEAD", 0), -1));
		DungeonParty.rememberCatacombs("Alex", 38.2);
		assertEquals(38.2, DungeonParty.catacombs("alex"), 1e-9);
		assertEquals(-1, DungeonParty.catacombs("nobody"), 1e-9);
	}

	@Test
	void thePictureStandsBehindTheAltarAboveTheCauldrons() {
		assertTrue(RelicJobSign.BOTTOM.z < 41, "behind the furthest cauldron");
		assertTrue(RelicJobSign.BOTTOM.y > 7, "above the cauldrons");
		assertEquals(704f / 512f, RelicJobSign.HEIGHT / RelicJobSign.WIDTH, 1e-4);
	}

	@Test
	void necronsLastWordsBringTheLetterWhichFacesYou() {
		assertTrue(NecronNotice.isDyingLine("[BOSS] Necron: All this, for nothing..."));
		assertFalse(NecronNotice.isDyingLine("[BOSS] Necron: Finally, I heard so much about you."));
		Vec3 at = new Vec3(10, 0, 10);
		assertEquals(0, NecronNotice.facing(at, new Vec3(10, 0, 20)), 1e-4, "viewer to the south (+Z): yaw 0");
		assertEquals(90, Math.abs(NecronNotice.facing(at, new Vec3(0, 0, 10))), 1e-4, "viewer to the west: yaw 90");
	}

	@Test
	void theFloorNumberAndModeAreRead() {
		assertEquals(new DungeonFloor.Floor(6, true), DungeonFloor.parse(List.of(" ⏣ The Catacombs (M6)")));
		assertEquals(new DungeonFloor.Floor(6, false), DungeonFloor.parse(List.of("x", " The Cata🎂combs (F6)")));
		assertNull(DungeonFloor.parse(List.of(" The Catacombs (E)")));
	}

	@Test
	void terracottaCountdownsRunGreenToRed() {
		TerracottaTimers.clear();
		TerracottaTimers.potPlaced(new net.minecraft.core.BlockPos(1, 2, 3), false, 0);
		TerracottaTimers.potPlaced(new net.minecraft.core.BlockPos(1, 2, 3), false, 100);
		assertEquals(1, TerracottaTimers.active(), "one pot, one timer");
		assertEquals("15.0s", TerracottaTimers.label(15_000, 0));
		assertEquals("0.0s", TerracottaTimers.label(15_000, 20_000));
		assertEquals(0x00FF00, TerracottaTimers.color(12_000, 0, true) & 0xFFFF00, "fresh: green");
		assertEquals(0xFF0000, TerracottaTimers.color(12_000, 12_000, true) & 0xFFFF00, "due: red");
		assertEquals(TerracottaTimers.LABEL, TerracottaTimers.scale(4), 1e-6, "up close: name-tag size");
		assertEquals(TerracottaTimers.LABEL * 3, TerracottaTimers.scale(30), 1e-6, "across the arena: bigger");
		TerracottaTimers.clear();
	}

	@Test
	void terracottaTimersOnlyInTheBossRoomAndNeverRestart() {
		assertTrue(TerracottaTimers.inBoss(0, 50), "Sadan's arena");
		assertFalse(TerracottaTimers.inBoss(-100, 50), "the dungeon rooms");
		assertFalse(TerracottaTimers.inBoss(0, -20), "the dungeon rooms");
		TerracottaTimers.clear();
		net.minecraft.core.BlockPos pot = new net.minecraft.core.BlockPos(1, 2, 3);
		assertTrue(TerracottaTimers.potPlaced(pot, false, 0));
		assertFalse(TerracottaTimers.potPlaced(pot, false, 5_000), "the same pot sent again keeps its time");
		assertTrue(TerracottaTimers.potPlaced(pot, true, 16_000), "after the respawn it can count again");
		TerracottaTimers.clear();
	}

	@Test
	void flamesAtAStatueStartOneCountdown() {
		WitherDragons.reset();
		assertNull(WitherDragons.flames(0, 0, 0, 1000));
		assertEquals(WitherDragons.Dragon.RED, WitherDragons.flames(27, 18, 59, 1000));
		assertEquals("Red 5.0s", WitherDragons.label(WitherDragons.Dragon.RED, 1000));
		WitherDragons.flames(27, 18, 59, 3000);
		assertEquals("Red 3.0s", WitherDragons.label(WitherDragons.Dragon.RED, 3000), "more flames of the same spawn keep the countdown");
		assertEquals("Red SPAWNED", WitherDragons.label(WitherDragons.Dragon.RED, 6500));
		assertEquals("Red", WitherDragons.label(WitherDragons.Dragon.RED, 9000));
		WitherDragons.flames(27, 18, 59, 20_000);
		assertEquals("Red 5.0s", WitherDragons.label(WitherDragons.Dragon.RED, 20_000), "a later spawn counts down again");
		assertEquals("Purple", WitherDragons.label(WitherDragons.Dragon.PURPLE, 20_000));
		WitherDragons.reset();
	}
}
