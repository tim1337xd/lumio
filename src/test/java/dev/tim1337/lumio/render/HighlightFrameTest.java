package dev.tim1337.lumio.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * One frame of Lumio's outline: it is laid only in a frame where an entity the frame extracted asked for it and the game drew its silhouettes anew
 * (the case of 2026-11-30, where another mod asked whether a mob glows, the frame did not draw the mob, and the last frame's silhouettes were laid at
 * the last frame's places), and each entity keeps one slot with its color.
 */
class HighlightFrameTest {
	private static final int GOLD = 0xFFD60A;
	private static final int RED = 0xFF453A;

	@Test
	void layingNeedsAnEntityOfTheFrameAndNewSilhouettes() {
		HighlightFrame frame = new HighlightFrame();
		frame.reset();
		// no entity extracted with Lumio's outline: a frame with the game's own silhouettes (or none) lays nothing of Lumio's
		frame.silhouettes(true);
		assertFalse(frame.lays());

		frame.reset();
		frame.code(7, GOLD, 2f, 0f);
		// the mob was extracted, but the game drew no silhouettes this frame (its model not drawn): the target holds an earlier frame's
		frame.silhouettes(false);
		assertTrue(frame.asked());
		assertFalse(frame.lays(), "never the last frame's silhouettes");

		frame.silhouettes(true);
		assertTrue(frame.lays());
	}

	@Test
	void aNewFrameForgetsTheLastOne() {
		HighlightFrame frame = new HighlightFrame();
		frame.reset();
		frame.code(7, GOLD, 3f, 4f);
		frame.silhouettes(true);
		assertTrue(frame.lays());

		frame.reset();
		assertFalse(frame.asked());
		assertFalse(frame.lays());
		assertEquals(0, frame.slots());
		frame.code(9, RED, 2f, 0f);
		assertFalse(frame.lays(), "the silhouettes drawn in the last frame do not count for this one");
	}

	@Test
	void theGameOwnOutlineAsksForNothing() {
		HighlightFrame frame = new HighlightFrame();
		frame.reset();
		frame.ask(0f, 8f);
		frame.silhouettes(true);
		assertFalse(frame.lays());
	}

	@Test
	void eachEntityKeepsOneSlotWithItsColor() {
		HighlightFrame frame = new HighlightFrame();
		frame.reset();
		int first = frame.code(7, GOLD, 2f, 0f);
		int second = frame.code(8, RED, 2f, 0f);
		assertEquals(0, HighlightFrame.slotOf(first));
		assertEquals(1, HighlightFrame.slotOf(second));
		assertEquals(first, frame.code(7, GOLD, 2f, 0f), "asked twice in a frame (another extraction), the same slot");
		assertEquals(2, frame.slots());
		assertEquals(GOLD, frame.color(0));
		assertEquals(RED, frame.color(1));
		assertEquals(-1, HighlightFrame.slotOf(GOLD), "the game's own colors are no code");
	}

	@Test
	void theWidestLineAndGlowWithinTheirBounds() {
		HighlightFrame frame = new HighlightFrame();
		frame.reset();
		frame.code(1, GOLD, 2f, 4f);
		frame.code(2, GOLD, 30f, -1f);
		frame.code(3, GOLD, 3f, 100f);
		assertEquals(HighlightFrame.MOST_WIDTH, frame.width());
		assertEquals(HighlightFrame.MOST_GLOW, frame.glow());
	}

	@Test
	void aFullTableGivesTheColorItself() {
		HighlightFrame frame = new HighlightFrame();
		frame.reset();
		for (int id = 0; id < HighlightFrame.MOST_SLOTS; id++) {
			frame.code(id, GOLD, 2f, 0f);
		}
		assertEquals(RED, frame.code(HighlightFrame.MOST_SLOTS, RED, 2f, 0f));
		assertEquals(255, HighlightFrame.slotOf(frame.code(HighlightFrame.MOST_SLOTS - 1, GOLD, 2f, 0f)) + 1);
	}
}
