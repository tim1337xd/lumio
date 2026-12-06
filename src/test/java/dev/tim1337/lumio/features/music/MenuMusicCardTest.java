package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The main menu's music card: there with a song, and for a moment after the last one, so a gap between two songs does not make it blink. */
class MenuMusicCardTest {
	@Test
	void itIsThereWithASongAndTwoSecondsAfter() {
		assertTrue(MenuMusicCard.wanted(true, true, 0f));
		assertTrue(MenuMusicCard.wanted(true, true, 100f));
		assertTrue(MenuMusicCard.wanted(true, false, 0.5f), "a gap between two songs");
		assertTrue(MenuMusicCard.wanted(true, false, MenuMusicCard.HIDE_DELAY_SECONDS - 0.01f));
		assertFalse(MenuMusicCard.wanted(true, false, MenuMusicCard.HIDE_DELAY_SECONDS), "the music stopped: it goes");
		assertFalse(MenuMusicCard.wanted(true, false, 60f));
	}

	@Test
	void withSongCardOffItIsNeverThere() {
		assertFalse(MenuMusicCard.wanted(false, true, 0f), "a song plays, but the card is switched off");
		assertFalse(MenuMusicCard.wanted(false, false, 0.5f), "nor in the gap between two songs");
	}
}
