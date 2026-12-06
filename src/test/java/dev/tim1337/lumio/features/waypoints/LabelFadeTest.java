package dev.tim1337.lumio.features.waypoints;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The fade of a farther label where it overlaps a nearer one, and its dead band: it neither starts nor ends at the edge, a meeting or a parting while
 * the player is up in a jump changes nothing, and it eases out and back in a short time. Frames of 20 ms (50 fps) unless said otherwise.
 */
class LabelFadeTest {
	private static final long FRAME = 20;
	private static final float FREE = Float.MAX_VALUE;
	/** The game's jump: 12 ticks in the air, in frames. */
	private static final int JUMP_FRAMES = 30;

	/** Runs frames with the same room and returns the last opacity. */
	private static float run(LabelFade.State state, float room, int frames) {
		for (int i = 0; i < frames; i++) {
			LabelFade.step(state, room, FRAME, false);
		}
		return LabelFade.opacity(state);
	}

	@Test
	void aFreeLabelShowsWhole() {
		LabelFade.State state = new LabelFade.State();
		assertTrue(LabelFade.step(state, FREE, FRAME, false));
		assertEquals(1f, LabelFade.opacity(state));
	}

	@Test
	void touchingOrOverlappingByAPixelOrTwoIsNoOverlap() {
		LabelFade.State state = new LabelFade.State();
		assertEquals(1f, run(state, 0f, 120), "texts that touch");
		assertEquals(1f, run(state, -LabelFade.START_OVERLAP_PIXELS, 120), "overlapping by the dead band itself");
		assertFalse(state.hidden);
	}

	@Test
	void anOverlapFadesTheLabelOutAfterItsDelayAndEasing() {
		LabelFade.State state = new LabelFade.State();
		float deep = -LabelFade.START_OVERLAP_PIXELS - 1f;
		int delay = (int) Math.ceil(LabelFade.OUT_AFTER_MILLIS / (double) FRAME);
		assertEquals(1f, run(state, deep, delay - 1), "not before the overlap lasted its delay");
		LabelFade.step(state, deep, FRAME, false);
		assertTrue(state.hidden, "meant to go once the delay is over");
		assertFalse(LabelFade.step(state, deep, FRAME, false), "a label on its way out keeps no room");
		float half = run(state, deep, (int) (LabelFade.OUT_MILLIS / FRAME / 2) - 1);
		assertTrue(half > 0.2f && half < 0.8f, "on its way out half way through: " + half);
		assertEquals(0f, run(state, deep, (int) (LabelFade.OUT_MILLIS / FRAME)), "gone after its easing");
	}

	@Test
	void itComesBackOnlyWhenClearPastTheBandForItsDelay() {
		LabelFade.State state = new LabelFade.State();
		run(state, -10f, 60);
		assertEquals(0f, LabelFade.opacity(state));
		assertEquals(0f, run(state, 0f, 120), "touching keeps it gone");
		assertEquals(0f, run(state, LabelFade.END_APART_PIXELS - 0.5f, 120), "apart by less than the band keeps it gone");
		int delay = (int) Math.ceil(LabelFade.BACK_AFTER_MILLIS / (double) FRAME);
		assertEquals(0f, run(state, LabelFade.END_APART_PIXELS, delay - 1), "not before the room lasted its delay");
		run(state, LabelFade.END_APART_PIXELS, 1);
		assertFalse(state.hidden, "meant to show once the delay is over");
		assertEquals(1f, run(state, LabelFade.END_APART_PIXELS, (int) (LabelFade.IN_MILLIS / FRAME) + 1), "whole after its easing");
	}

	/** Runs frames of a jump: up in the air the whole time, the room this. */
	private static float jump(LabelFade.State state, float room) {
		for (int i = 0; i < JUMP_FRAMES; i++) {
			LabelFade.step(state, room, FRAME, true);
		}
		return LabelFade.opacity(state);
	}

	@Test
	void meetingAnotherLabelAllThroughAJumpChangesNothing() {
		// apart, then they meet for the whole jump (the near label slides over the far one as the eye rises), then apart again on landing
		LabelFade.State state = new LabelFade.State();
		run(state, 20f, 30);
		for (int jump = 0; jump < 5; jump++) {
			assertEquals(1f, jump(state, -12f), "meeting in jump " + jump);
			assertEquals(1f, run(state, 20f, 2), "landed " + jump);
		}
	}

	@Test
	void partingAllThroughAJumpBringsNothingBack() {
		// overlapping, then apart for the whole jump, then overlapping again on landing: it stays gone, jump after jump, no blink
		LabelFade.State state = new LabelFade.State();
		run(state, -12f, 60);
		for (int jump = 0; jump < 5; jump++) {
			assertEquals(0f, jump(state, 20f), "apart in jump " + jump);
			assertEquals(0f, run(state, -12f, 2), "landed " + jump);
		}
	}

	@Test
	void aFadeOnItsWayGoesOnInAJump() {
		LabelFade.State state = new LabelFade.State();
		run(state, -12f, (int) Math.ceil(LabelFade.OUT_AFTER_MILLIS / (double) FRAME));
		assertTrue(state.hidden);
		assertEquals(0f, jump(state, 20f), "it finishes going, and does not turn back up in the air");
	}

	@Test
	void landingWhereTheyStillMeetStartsTheDelayAfresh() {
		LabelFade.State state = new LabelFade.State();
		run(state, -12f, (int) (LabelFade.OUT_AFTER_MILLIS / FRAME) - 2);
		jump(state, -12f);
		assertEquals(1f, run(state, -12f, 2), "the time before the jump does not count");
	}

	@Test
	void anEdgeThatWobblesInsideTheBandNeverBlinks() {
		LabelFade.State state = new LabelFade.State();
		for (int i = 0; i < 600; i++) {
			// the room wobbling between touching and a band's overlap, as rounding and a changing width move a text by a pixel
			LabelFade.step(state, i % 2 == 0 ? 0f : -LabelFade.START_OVERLAP_PIXELS, FRAME, false);
			assertEquals(1f, LabelFade.opacity(state), "frame " + i);
		}
		run(state, -10f, 60);
		for (int i = 0; i < 600; i++) {
			LabelFade.step(state, i % 2 == 0 ? 0f : LabelFade.END_APART_PIXELS - 0.1f, FRAME, false);
			assertEquals(0f, LabelFade.opacity(state), "frame " + i);
		}
	}

	@Test
	void aLongFrameDoesNotFinishAFadeAtOnce() {
		LabelFade.State state = new LabelFade.State();
		run(state, -10f, 25);
		assertTrue(state.hidden);
		state.shown = 1f;
		LabelFade.step(state, -10f, 5000, false);
		assertTrue(LabelFade.opacity(state) > 0.2f, "a stalled frame counts as 100 ms at most");
	}

	@Test
	void aNewLabelStartsWhole() {
		LabelFade.State state = new LabelFade.State();
		run(state, -10f, 60);
		state.reset();
		assertEquals(1f, LabelFade.opacity(state));
		assertFalse(state.hidden);
	}
}
