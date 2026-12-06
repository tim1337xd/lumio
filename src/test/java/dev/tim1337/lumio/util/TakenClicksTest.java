package dev.tim1337.lumio.util;

import dev.tim1337.lumio.api.experimental.util.ScreenInput;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A click the mod takes keeps its release, and only its own: never that of another button, of a later click, or one that ends spreading an item. */
class TakenClicksTest {
	@BeforeEach
	void nothingKept() {
		for (int button = ScreenInput.LEFT; button <= ScreenInput.FORWARD; button++) {
			TakenClicks.pressed(button);
		}
	}

	@Test
	void theReleaseOfATakenClickIsKeptOnce() {
		TakenClicks.taken(null, ScreenInput.LEFT);
		assertTrue(TakenClicks.releaseTaken(ScreenInput.LEFT, false));
		assertFalse(TakenClicks.releaseTaken(ScreenInput.LEFT, false), "the next release is the game's again");
	}

	@Test
	void anotherButtonKeepsItsRelease() {
		TakenClicks.taken(null, ScreenInput.RIGHT);
		assertFalse(TakenClicks.releaseTaken(ScreenInput.LEFT, false));
		assertTrue(TakenClicks.releaseTaken(ScreenInput.RIGHT, false));
	}

	@Test
	void aNewPressForgetsAReleaseThatNeverCame() {
		TakenClicks.taken(null, ScreenInput.LEFT);
		TakenClicks.pressed(ScreenInput.LEFT);
		assertFalse(TakenClicks.releaseTaken(ScreenInput.LEFT, false), "the release of a click the game saw is never held back");
	}

	@Test
	void theReleaseThatEndsSpreadingIsTheGames() {
		TakenClicks.taken(null, ScreenInput.RIGHT);
		assertFalse(TakenClicks.releaseTaken(ScreenInput.RIGHT, true));
		assertFalse(TakenClicks.releaseTaken(ScreenInput.RIGHT, false), "kept only once");
	}

	@Test
	void aPressHeldBackBeforeAnyoneSawItHoldsBackItsRelease() {
		TakenClicks.heldBack(ScreenInput.MIDDLE);
		assertFalse(TakenClicks.releaseHeldBack(ScreenInput.LEFT));
		assertTrue(TakenClicks.releaseHeldBack(ScreenInput.MIDDLE));
		assertFalse(TakenClicks.releaseHeldBack(ScreenInput.MIDDLE));
		TakenClicks.heldBack(ScreenInput.MIDDLE);
		TakenClicks.pressed(ScreenInput.MIDDLE);
		assertFalse(TakenClicks.releaseHeldBack(ScreenInput.MIDDLE), "a new press of the button is the game's");
	}
}
