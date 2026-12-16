package dev.skyvisuals.world;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BossHelpersTest {
	@Test
	void lividColourNamesTheRealOne() {
		assertEquals("red", BossHelpers.colorOf("red_wool"));
		assertEquals("light_blue", BossHelpers.colorOf("light_blue_stained_glass"));
		assertEquals("", BossHelpers.colorOf("stone"));
		assertEquals("Hockey Livid", BossHelpers.lividName("red"));
		assertNull(BossHelpers.lividName("orange"));
	}

	@Test
	void arrowPathAndClicks() {
		// an L: (y 5, col 0) -> (5,1) -> (4,1), plus a dead end at (5,2)
		Set<Long> cells = new HashSet<>(List.of(BossHelpers.key(5, 0), BossHelpers.key(5, 1), BossHelpers.key(4, 1), BossHelpers.key(5, 2)));
		List<Long> path = BossHelpers.path(cells, BossHelpers.key(5, 0), BossHelpers.key(4, 1));
		assertEquals(List.of(BossHelpers.key(5, 0), BossHelpers.key(5, 1), BossHelpers.key(4, 1)), path);
		assertEquals(1, BossHelpers.rotationFor(path.get(0), path.get(1)));
		assertEquals(3, BossHelpers.rotationFor(path.get(1), path.get(2)));
		assertEquals(7, BossHelpers.rotationFor(BossHelpers.key(4, 1), BossHelpers.key(5, 1)));
		assertEquals(2, BossHelpers.clicks(7, 1));
		assertEquals(0, BossHelpers.clicks(3, 3));
		assertTrue(BossHelpers.path(cells, BossHelpers.key(5, 0), BossHelpers.key(9, 9)).isEmpty());
	}

	@Test
	void iceFillCoversEveryBlockOnce() {
		boolean[][] free = new boolean[3][3];
		for (boolean[] row : free) java.util.Arrays.fill(row, true);
		free[1][1] = false; // a pillar in the middle
		List<int[]> path = PuzzleSolvers.icePath(free, 0, 0);
		assertEquals(8, path.size());
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < path.size(); i++) {
			assertTrue(seen.add(path.get(i)[0] + "," + path.get(i)[1]));
			if (i > 0) assertEquals(1, Math.abs(path.get(i)[0] - path.get(i - 1)[0]) + Math.abs(path.get(i)[1] - path.get(i - 1)[1]));
		}
		boolean[][] stuck = {{true, false, true}};
		assertTrue(PuzzleSolvers.icePath(stuck, 0, 0).isEmpty());
	}
}
