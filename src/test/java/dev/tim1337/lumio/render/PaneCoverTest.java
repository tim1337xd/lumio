package dev.tim1337.lumio.render;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A HUD pane's glass and glow are left out only where a window over it hides every pixel of it: fully covered, it is skipped; partly covered,
 * behind a window that fades or sees through to it, it is drawn.
 */
class PaneCoverTest {
	private static final float WIDTH = 1920;
	private static final float HEIGHT = 1080;
	private static final float RADIUS = 12;

	private final PaneCover cover = new PaneCover();

	@BeforeEach
	void frame() {
		cover.clear(WIDTH, HEIGHT);
	}

	/** The menu's window in the middle of the screen. */
	private void window() {
		cover.window(400, 200, 1500, 900, RADIUS, 1f);
	}

	@Test
	void aPaneFullyUnderTheWindowIsSkipped() {
		int pane = cover.pane(600, 400, 900, 440, true);
		window();
		assertTrue(cover.hidden(pane));
	}

	/** The HUD run a second time in one frame (Gnetum's catch-up): the first run's panes are forgotten, the second run's numbered from the same place. */
	@Test
	void aSecondRunOfTheHudStartsFromTheMark() {
		int mark = cover.panes();
		cover.pane(600, 400, 900, 440, true);
		cover.pane(100, 50, 300, 90, true);
		cover.rewind(mark);
		assertEquals(mark, cover.panes());
		int again = cover.pane(600, 400, 900, 440, true);
		assertEquals(mark, again);
		window();
		assertTrue(cover.hidden(again));
		cover.rewind(mark);
		assertEquals(1, cover.panes(), "once a window came, nothing is forgotten");
	}

	@Test
	void aPanePartlyUnderTheWindowIsDrawn() {
		int pane = cover.pane(300, 400, 600, 440, true);
		window();
		assertFalse(cover.hidden(pane));
	}

	@Test
	void aPaneWhoseGlowReachesPastTheWindowIsDrawn() {
		// the pane itself is inside, its glow (in the rectangle given) reaches out over the window's soft edge
		int pane = cover.pane(399.5f, 400, 600, 440, true);
		window();
		assertFalse(cover.hidden(pane));
		cover.clear(WIDTH, HEIGHT);
		int justInside = cover.pane(400 + PaneCover.SOFT_EDGE, 400, 600, 440, true);
		window();
		assertTrue(cover.hidden(justInside));
	}

	@Test
	void aPaneInARoundedCornerOfTheWindowIsDrawn() {
		// inside the window's rectangle, but in the open square of its bottom left corner
		int pane = cover.pane(402, 202, 420, 220, true);
		window();
		assertFalse(cover.hidden(pane));
	}

	@Test
	void aPaneAlongOneEdgeAwayFromTheCornersIsSkipped() {
		int pane = cover.pane(402, 400, 420, 440, true);
		window();
		assertTrue(cover.hidden(pane));
	}

	@Test
	void aSeeThroughWindowDoesNotHideAPaneItShows() {
		// drawn before the frame's split, the pane is part of the picture the glass window shows
		int pane = cover.pane(600, 400, 900, 440, false);
		window();
		assertEquals(PaneCover.NONE, pane);
		assertFalse(cover.hidden(pane));
	}

	@Test
	void aFadingWindowHidesNothing() {
		int pane = cover.pane(600, 400, 900, 440, true);
		cover.window(400, 200, 1500, 900, RADIUS, 0.98f);
		assertFalse(cover.hidden(pane));
	}

	@Test
	void aWindowDrawnBeforeThePaneHidesNothing() {
		window();
		int pane = cover.pane(600, 400, 900, 440, true);
		assertFalse(cover.hidden(pane));
	}

	@Test
	void twoWindowsThatOnlyCoverItTogetherHideNothing() {
		int pane = cover.pane(600, 400, 900, 440, true);
		cover.window(400, 200, 750, 900, 0f, 1f);
		cover.window(750, 200, 1500, 900, 0f, 1f);
		assertFalse(cover.hidden(pane));
	}

	@Test
	void aWholeScreenBackdropHidesPanesAtTheScreensEdge() {
		// the info bar at the top edge, its glow reaching past the screen
		int pane = cover.pane(-10, 1040, 1930, 1090, true);
		cover.window(0, 0, WIDTH, HEIGHT, 0f, 1f);
		assertTrue(cover.hidden(pane));
	}

	@Test
	void theNextFrameStartsEmpty() {
		int pane = cover.pane(600, 400, 900, 440, true);
		window();
		cover.clear(WIDTH, HEIGHT);
		assertFalse(cover.hidden(pane));
	}
}
