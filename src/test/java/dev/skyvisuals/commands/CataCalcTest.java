package dev.skyvisuals.commands;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CataCalcTest {
	private static CataCalc.Floor floor(String name) {
		return CataCalc.FLOORS.stream().filter(f -> f.name().equals(name)).findFirst().orElseThrow();
	}

	@Test
	void levelsAndTotalsMatchTheWikiAndGoPastFifty() {
		assertEquals(3_084_640, CataCalc.totalXp(30));
		assertEquals(569_809_640, CataCalc.totalXp(50));
		assertEquals(769_809_640, CataCalc.totalXp(51));
		assertEquals(30, CataCalc.level(3_084_640), 1e-9);
		assertEquals(50.5, CataCalc.level(669_809_640), 1e-9);
	}

	@Test
	void runsCountTheGrowingClearBonusUpToItsCap() {
		// 100 clears: the bonus is at its cap, 28,000 x 1.5 = 42,000 a run
		assertEquals(1, CataCalc.runs(floor("F7"), 100, 42_000));
		assertEquals(2, CataCalc.runs(floor("F7"), 100, 42_001));
		// the first clears give 28,000 and 28,560
		assertEquals(1, CataCalc.runs(floor("F7"), 0, 28_000));
		assertEquals(2, CataCalc.runs(floor("F7"), 0, 56_560));
		assertEquals(3, CataCalc.runs(floor("F7"), 0, 56_561));
		assertEquals(0, CataCalc.runs(floor("M7"), 0, 0));
	}

	@Test
	void showsTheBestClearedFloorsOnly() {
		assertEquals(List.of("M3", "F7", "F1"), CataCalc.shown(Map.of("F7", 30, "M3", 2, "F1", 1, "M7", 0)).stream().map(CataCalc.Floor::name).toList());
		assertEquals(List.of("F1", "E"), CataCalc.shown(Map.of()).stream().map(CataCalc.Floor::name).toList());
	}

	@Test
	void readsXpAndClearsFromTheApiAndBuildsTheCard() {
		var profiles = JsonParser.parseString("""
			{"profiles":[{"cute_name":"Apple","selected":true,"members":{"ab":{"dungeons":{"dungeon_types":{
			 "catacombs":{"experience":3042640,"tier_completions":{"0":3,"7":100.0,"total":103}},
			 "master_catacombs":{"tier_completions":{"3":2,"total":2}}}}}}}]}""").getAsJsonObject();
		var r = SkyblockStats.parse("Me", "AB", profiles, Map.of());
		assertEquals(3_042_640, r.dungeons().xp());
		assertEquals(Map.of("E", 3, "F7", 100, "M3", 2), r.dungeons().clears());
		String card = CataCalc.card(r.profile(), r.dungeons(), 30).getString();
		assertTrue(card.contains("29.94 ➜ 30") && card.contains("42,000 XP to go") && card.contains("F7  1 run\n") && card.contains("M3  2 runs\n"), card);
		assertFalse(card.contains("M7"), card);
		assertTrue(CataCalc.card(r.profile(), r.dungeons(), 20).getString().contains("already reached Catacombs 20"));
		assertNull(SkyblockStats.parse("Me", "cd", profiles, Map.of()).dungeons(), "no member data is an error, not level 0");
	}
}
