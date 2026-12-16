package dev.skyvisuals.world;

import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.skyblock.DungeonFloor;
import dev.skyvisuals.skyblock.DungeonParty;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A giant "Job Application" picture standing over the relic altar in the Floor 7 / Master Mode 7 Wither King room
 * (the cauldrons the relics are placed in, around x 49..59, z 41..44 at y 7), facing the way players come in. Your
 * party is written into its applicant table: name, class and class level, and Catacombs level when a stats lookup
 * found it this session.
 */
public final class RelicJobSign {
	private static final Identifier TEXTURE = SkyVisualsClient.id("textures/dungeons/job_application.png");
	/** Bottom centre of the picture: just behind the altar, a block above the cauldrons. */
	static final Vec3 BOTTOM = new Vec3(54.5, 9, 38.5);
	static final float WIDTH = 12;
	/** The picture is 512 by 704 pixels; the table below is in those pixels. */
	static final float PIXELS_WIDE = 512, PIXELS_HIGH = 704;
	static final float HEIGHT = WIDTH * PIXELS_HIGH / PIXELS_WIDE;
	/** Applicant table: first row's middle and row spacing, and each column's left edge and width. */
	static final float FIRST_ROW = 220, ROW = 40;
	static final float NAME_X = 40, NAME_W = 200, CLASS_X = 260, CLASS_W = 125, CATA_X = 400, CATA_W = 76;
	static final float TEXT_PIXELS = 20;
	private static final int INK = 0xFF1A2A80, DEAD_INK = 0xFFB01818;

	private RelicJobSign() {}

	static void emitGizmos() {
		Minecraft mc = Minecraft.getInstance();
		if (!SkyVisualsClient.cfg().skyblock.relicJobSign || !DungeonFloor.inWitherKingRoom(mc)) return;
		WorldDraw.image(TEXTURE, BOTTOM, WIDTH, HEIGHT, 0);
		List<DungeonParty.Member> party = DungeonParty.members(mc);
		for (int i = 0; i < party.size(); i++) {
			String[] row = row(party.get(i), DungeonParty.catacombs(party.get(i).name()));
			float v = (FIRST_ROW + i * ROW) / PIXELS_HIGH;
			int ink = "DEAD".equals(party.get(i).cls()) ? DEAD_INK : INK;
			write(NAME_X, v, row[0], ink, NAME_W);
			write(CLASS_X, v, row[1], ink, CLASS_W);
			write(CATA_X, v, row[2], ink, CATA_W);
		}
	}

	private static void write(float x, float v, String text, int ink, float maxPixels) {
		float block = WIDTH / PIXELS_WIDE;
		WorldDraw.imageText(BOTTOM, WIDTH, HEIGHT, 0, x / PIXELS_WIDE, v, text, ink, TEXT_PIXELS * block, maxPixels * block);
	}

	/** {name, class and level, Catacombs level or "?"} for one table row. Pure (unit-tested). */
	static String[] row(DungeonParty.Member m, double catacombs) {
		String cls = m.level() > 0 ? m.cls() + " " + m.level() : m.cls();
		return new String[] {m.name(), cls, catacombs < 0 ? "?" : Integer.toString((int) catacombs)};
	}
}
