package dev.skyvisuals.skyblock;

import dev.skyvisuals.skyblock.TerminalHelper.Kind;
import dev.skyvisuals.skyblock.TerminalHelper.TermSlot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DungeonToolsTest {
	@Test
	void scoreIsReadAndEstimated() {
		DungeonScore.Stats s = DungeonScore.parse(List.of(" Secrets Found: 45.5%", " Crypts: 5", "Team Deaths: (0)",
			"Puzzles: (2)", " Three Weirdos: [✔]", " Tic Tac Toe: [✖]", "Cleared: 100% (5)"));
		assertEquals(new DungeonScore.Stats(45.5, 5, 0, 2, 1, 100), s);
		DungeonScore.Score score = DungeonScore.estimate(s, new DungeonFloor.Floor(7, false));
		assertEquals(90, score.skill());
		assertEquals(78, score.exploration()); // F7 wants 100% of secrets: 60 + 40 * 0.455
		assertEquals(5, score.bonus());
		assertEquals(273, score.total());
		assertEquals("S", score.grade());
		assertEquals("S+", new DungeonScore.Score(100, 100, 100, 5).grade());
	}

	@Test
	void terminalsAreCountedPerSectionAndPlayer() {
		Terminals.reset();
		Terminals.onLine("[BOSS] Goldor: Who dares trespass into my domain?");
		Terminals.onLine("Alice activated a terminal! (1/7)");
		Terminals.onLine("Bob activated a lever! (2/7)");
		Terminals.onLine("Alice completed a device! (7/7)");
		Terminals.onLine("Bob activated a terminal! (1/8)");
		assertEquals(2, Terminals.sections().size());
		Terminals.Section first = Terminals.sections().getFirst();
		assertEquals(7, first.done);
		assertArrayEquals(new int[] {1, 0, 1}, first.players.get("Alice"));
		assertArrayEquals(new int[] {0, 1, 0}, first.players.get("Bob"));
		assertFalse(Terminals.coreOpen());
		Terminals.onLine("The Core entrance is opening!");
		assertTrue(Terminals.coreOpen());
		Terminals.reset();
		assertFalse(Terminals.active());
	}

	@Test
	void leapOrderPutsTheLastLeapFirstThenTheParty() {
		assertEquals(List.of("Cara", "Alice", "Bob", "zed"),
			LeapMenu.sortNames(List.of("zed", "Bob", "Cara", "Alice"), List.of("Alice", "Bob", "Cara"), "cara"));
		int[] a = LeapMenu.cardPos(0, 4, 400, 300), b = LeapMenu.cardPos(3, 4, 400, 300);
		assertTrue(b[0] > a[0] && b[1] > a[1]);
	}

	@Test
	void terminalTitlesAreRecognised() {
		assertEquals(Kind.ORDER, TerminalHelper.parseTitle("Click in order!").kind());
		assertEquals(new TerminalHelper.Terminal(Kind.LETTER, "S"), TerminalHelper.parseTitle("What starts with: 'S'?"));
		assertEquals(new TerminalHelper.Terminal(Kind.COLOR, "LIGHT BLUE"), TerminalHelper.parseTitle("Select all the LIGHT BLUE items!"));
		assertNull(TerminalHelper.parseTitle("Spirit Leap"));
	}

	@Test
	void terminalAnswers() {
		var order = TerminalHelper.solve(new TerminalHelper.Terminal(Kind.ORDER, ""), List.of(
			new TermSlot(10, "red_stained_glass_pane", 3, "", false), new TermSlot(11, "lime_stained_glass_pane", 1, "", false),
			new TermSlot(12, "red_stained_glass_pane", 2, "", false)));
		assertEquals(List.of(12, 10), List.copyOf(order.keySet()));
		assertEquals("2", order.get(12).label());

		var letter = TerminalHelper.solve(new TerminalHelper.Terminal(Kind.LETTER, "S"), List.of(
			new TermSlot(1, "stone", 1, "Stone", false), new TermSlot(2, "sand", 1, "Sand", true), new TermSlot(3, "dirt", 1, "Dirt", false)));
		assertEquals(List.of(1), List.copyOf(letter.keySet()));

		var color = TerminalHelper.solve(new TerminalHelper.Terminal(Kind.COLOR, "BLUE"), List.of(
			new TermSlot(1, "blue_wool", 1, "Blue Wool", false), new TermSlot(2, "light_blue_wool", 1, "", false),
			new TermSlot(3, "lapis_lazuli", 1, "", false), new TermSlot(4, "blue_stained_glass_pane", 1, "", false)));
		assertEquals(List.of(1, 3), List.copyOf(color.keySet()));

		// red, red, blue: going to red costs 0+0+1 (blue -> red is one left click forward)
		Map<Integer, TerminalHelper.Hint> rubix = TerminalHelper.solve(new TerminalHelper.Terminal(Kind.RUBIX, ""), List.of(
			new TermSlot(1, "red_stained_glass_pane", 1, "", false), new TermSlot(2, "red_stained_glass_pane", 1, "", false),
			new TermSlot(3, "blue_stained_glass_pane", 1, "", false)));
		assertEquals(Map.of(3, rubix.get(3)), rubix);
		assertEquals("1", rubix.get(3).label());
	}
}
