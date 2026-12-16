package dev.skyvisuals.world;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PuzzleSolversTest {
	@Test
	void weirdoWithTheRewardIsFound() {
		assertEquals("Ardis", PuzzleSolvers.weirdoAnswer("[NPC] Ardis: The reward is not in my chest!"));
		assertEquals("Pere", PuzzleSolvers.weirdoAnswer("[NPC] Pere: Both of them are telling the truth. Also, Ardis has the reward in their chest!"));
		assertNull(PuzzleSolvers.weirdoAnswer("[NPC] Ardis: One of us is telling the truth!"));
		assertNull(PuzzleSolvers.weirdoAnswer("Ardis: The reward is not in my chest!"));
	}

	@Test
	void blazeHealthIsRead() {
		assertEquals(1234, PuzzleSolvers.blazeHp("[Lv15] Blaze 1,234/2,000❤"));
		assertEquals(-1, PuzzleSolvers.blazeHp("[Lv15] Zombie 10/10❤"));
	}

	@Test
	void beamPairsGoThroughTheCreeper() {
		Vec3 c = new Vec3(0, 0, 0);
		List<Vec3> lanterns = List.of(new Vec3(-7, 0, 0), new Vec3(7, 0, 0), new Vec3(0, 5, 7), new Vec3(0, -5, -7), new Vec3(7, 3, 7));
		List<Vec3[]> pairs = PuzzleSolvers.beamPairs(lanterns, c, 0.9);
		assertEquals(2, pairs.size());
		for (Vec3[] p : pairs) assertTrue(PuzzleSolvers.distanceToSegment(c, p[0], p[1]) < 0.9);
	}

	@Test
	void ticTacToeBlocksAndWins() {
		char[] block = "XX O     ".toCharArray();
		assertEquals(2, PuzzleSolvers.bestMove(block, 'O'));
		char[] win = "OO XX    ".toCharArray();
		assertEquals(2, PuzzleSolvers.bestMove(win, 'O'));
		assertEquals('O', PuzzleSolvers.playerMark("X        ".toCharArray()));
		assertEquals(-1, PuzzleSolvers.bestMove("XXXOO    ".toCharArray(), 'O'));
	}
}
