package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The scroll of a text longer than its room: in one direction, its next copy behind a gap, a rest at the start of every round; soft fades only where text is hidden. */
class EdgeScrollTest {
	private static final float WIDTH = 160f;
	private static final float ROOM = 100f;
	/** One round: the rest, then the glide over the text and the gap, 184 px at 20 px a second. */
	private static final double ROUND = EdgeScroll.REST_SECONDS + EdgeScroll.loop(WIDTH) / EdgeScroll.SPEED;

	@Test
	void itRestsAtTheStartOfEveryRound() {
		for (int round = 0; round < 3; round++) {
			double start = round * ROUND;
			assertEquals(0f, EdgeScroll.offset(WIDTH, ROOM, start + 0.01), 1e-4, "resting at the start of round " + round);
			assertEquals(0f, EdgeScroll.offset(WIDTH, ROOM, start + EdgeScroll.REST_SECONDS - 0.01), 1e-4, "still resting just before the glide");
		}
		assertEquals(10f, EdgeScroll.offset(WIDTH, ROOM, EdgeScroll.REST_SECONDS + 0.5), 1e-4, "half a second at 20 px a second");
	}

	@Test
	void itGoesOneWayOnlyAndTheNextCopyComesInBehindTheGap() {
		// the gap: the next copy starts one text and one gap after the first
		assertEquals(WIDTH + EdgeScroll.GAP, EdgeScroll.loop(WIDTH), 1e-4);
		float before = 0f;
		for (double t = EdgeScroll.REST_SECONDS; t < ROUND - 0.01; t += 0.1) {
			float now = EdgeScroll.offset(WIDTH, ROOM, t);
			assertTrue(now >= before, "never back to the right within a round, at " + t + " s");
			before = now;
		}
	}

	@Test
	void itNeverJumps() {
		// what is seen is the text and its copy a loop further: the place within one loop moves at most the speed times the time between two frames
		float loop = EdgeScroll.loop(WIDTH);
		for (double frame : new double[] {1.0 / 30.0, 1.0 / 144.0}) {
			float before = EdgeScroll.offset(WIDTH, ROOM, 0);
			for (double t = frame; t < 3 * ROUND; t += frame) {
				float now = EdgeScroll.offset(WIDTH, ROOM, t);
				float step = ((now - before) % loop + loop) % loop;
				assertTrue(step <= EdgeScroll.SPEED * frame + 1e-3, "no jump at " + t + " s: " + step + " px");
				before = now;
			}
		}
	}

	@Test
	void aTextThatFitsNeverMoves() {
		assertEquals(0f, EdgeScroll.offset(90f, ROOM, 5.0));
		assertEquals(0f, EdgeScroll.offset(ROOM, ROOM, 5.0));
	}

	@Test
	void onlyAnEdgeWithHiddenTextFades() {
		assertEquals(0.25f, EdgeScroll.visibility(0f, 6f, 0f, 100f, true, false), 1e-4, "3 px into a 12 px fade");
		assertEquals(1f, EdgeScroll.visibility(0f, 6f, 0f, 100f, false, true), 1e-4, "resting: no fade on the left");
		assertEquals(0.25f, EdgeScroll.visibility(94f, 100f, 0f, 100f, false, true), 1e-4, "text still coming on the right");
		assertEquals(1f, EdgeScroll.visibility(40f, 46f, 0f, 100f, true, true), 1e-4, "the middle is never faded");
	}
}
