package dev.tim1337.lumio.features.visual.hud;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The scoreboard's address line is told exactly as before its pattern lost the repeated group. */
class ScoreboardAddressTest {
	/** The pattern as it was until 2026-12-07: the same answers, but one level of recursion per ".name". */
	private static final Pattern BEFORE = Pattern.compile("^(?:www\\.)?[a-z0-9-]+(?:\\.[a-z0-9-]+)+$", Pattern.CASE_INSENSITIVE);
	private static final String ALPHABET = "aZ9-._ \n";
	private static final int LONGEST = 6;

	@Test
	void theAddressesAreTold() {
		assertTrue(matches("www.hypixel.net"));
		assertTrue(matches("mc.hypixel.net"));
		assertTrue(matches("HYPIXEL.NET"));
		assertTrue(matches("alpha-2.example.com"));
		assertFalse(matches("hypixel"));
		assertFalse(matches("www..hypixel.net"));
		assertFalse(matches(".hypixel.net"));
		assertFalse(matches("hypixel.net."));
		assertFalse(matches("Purse: 1.5"));
	}

	/** Every text of up to six characters from letters, a digit, the dash, the dot and what must not match gets the old pattern's answer. */
	@Test
	void everyShortTextGetsTheOldAnswer() {
		List<String> differ = new ArrayList<>();
		List<String> texts = new ArrayList<>();
		texts.add("");
		int from = 0;
		for (int length = 1; length <= LONGEST; length++) {
			int to = texts.size();
			for (int i = from; i < to; i++) {
				for (char c : ALPHABET.toCharArray()) {
					texts.add(texts.get(i) + c);
				}
			}
			from = to;
		}
		for (String text : texts) {
			if (BEFORE.matcher(text).matches() != matches(text)) {
				differ.add(text.replace("\n", "\\n"));
			}
		}
		assertEquals(List.of(), differ, "texts the new pattern answers differently");
	}

	@Test
	void aLongLineIsReadWithoutDeepRecursion() {
		assertTrue(matches("a.".repeat(20_000) + "a"));
		assertFalse(matches("a.".repeat(20_000) + "!"));
	}

	private static boolean matches(String text) {
		return ScoreboardHudFeature.ADDRESS.matcher(text).matches();
	}
}
