package dev.skyvisuals.perf;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AreaTweaksTest {
	@Test
	void areaComesFromTheTabList() {
		assertEquals(AreaTweaks.Area.HUB, AreaTweaks.areaFrom(List.of("Players (20)", "Area: Hub"), false));
		assertEquals(AreaTweaks.Area.OTHER, AreaTweaks.areaFrom(List.of("Area: Dungeon Hub"), false));
		assertEquals(AreaTweaks.Area.DUNGEON, AreaTweaks.areaFrom(List.of("Area: Hub"), true));
		assertEquals(AreaTweaks.Area.OTHER, AreaTweaks.areaFrom(List.of(), false));
	}
}
