package dev.skyvisuals.skyblock;

import dev.skyvisuals.chat.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;

/** The sidebar scoreboard as plain text lines, read the same way the vanilla sidebar draws them. */
public final class Sidebar {
	private Sidebar() {}

	public static List<String> lines(Minecraft mc) {
		List<String> out = new ArrayList<>();
		if (mc.level == null) return out;
		Scoreboard board = mc.level.getScoreboard();
		Objective objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (objective == null) return out;
		for (PlayerScoreEntry entry : board.listPlayerScores(objective)) {
			if (entry.isHidden()) continue;
			PlayerTeam team = board.getPlayersTeam(entry.owner());
			out.add(ChatText.plain(PlayerTeam.formatNameForTeam(team, entry.ownerName()).getString()));
		}
		return out;
	}
}
