package dev.skyvisuals.chat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class ChatFeaturesTest {
	@Test
	void keywordPatternUsesWholeWordsAndName() {
		Pattern p = ChatFeatures.pattern("{name}, RNG", "Steve");
		assertTrue(p.matcher("hey steve!").find());
		assertTrue(p.matcher("rng gods").find());
		assertFalse(p.matcher("Steven").find(), "whole words only");
		assertNull(ChatFeatures.pattern(" , ", "x"));
	}

	@Test
	void recolorKeepsTextAndLegacyColor() {
		Pattern p = ChatFeatures.pattern("RNG", "x");
		Component out = ChatFeatures.recolor(Component.literal("§aPRAY TO RNG now"), p, 0xFFFFD45C);
		assertEquals("§aPRAY TO RNG§a now", out.getString(), "same text plus the carried color code");
		List<String> pieces = new ArrayList<>();
		List<Style> styles = new ArrayList<>();
		out.visit((style, text) -> {
			pieces.add(text);
			styles.add(style);
			return Optional.empty();
		}, Style.EMPTY);
		assertEquals(List.of("§aPRAY TO ", "RNG", "§a now"), pieces, "the green code is carried past the highlight");
		assertEquals(0xFFD45C, styles.get(1).getColor().getValue());
	}

	@Test
	void activeCodes() {
		assertEquals("§a§l", ChatFeatures.activeCodes("§cX§aY§lZ"));
		assertEquals("", ChatFeatures.activeCodes("§aX§r"));
		assertEquals("", ChatFeatures.activeCodes("plain"));
	}
}
