package dev.tim1337.lumio.api.experimental.draw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.api.experimental.waypoint.WaypointLook;

import org.junit.jupiter.api.Test;

/**
 * A text gives way only where its drawn rectangle really touches another drawn text: the marker the line points to first, a thing seen before a
 * guess, the nearer before the farther; settled, so a label at the edge never flickers.
 */
class LabelRoomTest {
	/** The user's screen: 1920 × 1080 at GUI scale 3 (640 × 360 GUI pixels), plain labels of text size 1, smaller far away. */
	private static final double GUI_SCALE = 3.0;
	/** "Guess · 193 m" with the warp hint under it: the size a label with a note keeps (0.9), and "Guess · 181 m" at 181 m (0.65). */
	private static final float TARGET_SIZE = 0.9f;
	private static final float FAR_SIZE = 0.65f;
	/** Their widths in label pixels, from the game font: "Guess" 30 at the body size, "193 m" 28 at the small one (23.8), gap 5, pads 2 × 3. */
	private static final float GUESS_WIDTH = 64.8f;
	private static final float NOTE_WIDTH = 65f;
	private static final float PLAIN_HEIGHT = WaypointLook.plainLabelHeight();
	/** The note hangs this far under the label, in label pixels (the renderer's NOTE_GAP). */
	private static final float NOTE_GAP = 1f;
	private static final float SCREEN_PIXEL = (float) (1.0 / GUI_SCALE);

	/** The text drawn by a plain label standing on (x, y) with its left edge at x, as the renderer places a label beside its beam. */
	private static float[] text(float left, float y, float width, float size) {
		float[] ink = new float[4];
		WaypointLook.drawnBox(WaypointLook.INK_PLAIN, width, 1f, true, ink);
		float top = y - PLAIN_HEIGHT * size;
		return new float[] {left + ink[0] * size, top + ink[1] * size, left + ink[2] * size, top + ink[3] * size};
	}

	/** The same, with the warp hint's line under it, centered under the label. */
	private static float[] withNote(float left, float y, float width, float noteWidth, float size) {
		float[] label = text(left, y, width, size);
		float noteLeft = left + (width - noteWidth) * size / 2f;
		float[] note = text(noteLeft, y + (PLAIN_HEIGHT + NOTE_GAP) * size, noteWidth, size);
		return new float[] {Math.min(label[0], note[0]), label[1], Math.max(label[2], note[2]), note[3]};
	}

	private static LabelRoom.Fit place(LabelRoom room, Object key, boolean always, float[] box) {
		return room.place(key, always, box[0], box[1], box[2], box[3]);
	}

	@Test
	void theTwoGuessesOfTheReportBothKeepTheirText() {
		// the 193 m guess, the warp target, its label beside the beam from x 334.3; the 181 m guess lower and a little right: they stand apart
		float[] target = withNote(334.3f, 150f, GUESS_WIDTH, NOTE_WIDTH, TARGET_SIZE);
		float[] nearer = text(349.3f, 174.1f, GUESS_WIDTH, FAR_SIZE);
		// the old rule compared the boxes the labels are laid out in (14 label pixels a line, the note's line and its gap, the pads) plus 2 GUI
		// pixels: the target's ran down to 150 + 15 × 0.9 = 163.5, the nearer one's from 174.1 − 14 × 0.65 = 165.0, so 1.5 apart: no text
		float oldTargetBottom = 150f + (PLAIN_HEIGHT + NOTE_GAP) * TARGET_SIZE;
		float oldNearerTop = 174.1f - PLAIN_HEIGHT * FAR_SIZE;
		assertTrue(oldNearerTop - oldTargetBottom < 2f, "the old boxes came closer than the old gap");
		// drawn, the hint's glyphs end at 161.5 and the nearer text's start at 167.0: more than 16 screen pixels of open sky between them
		assertTrue((nearer[1] - target[3]) * GUI_SCALE > 16f, "the drawn texts are well apart");
		for (boolean targetFirst : new boolean[] {true, false}) {
			LabelRoom room = new LabelRoom(8);
			room.clear(GUI_SCALE);
			float[] first = targetFirst ? target : nearer;
			float[] second = targetFirst ? nearer : target;
			assertEquals(LabelRoom.Fit.WHOLE, place(room, "a", false, first));
			assertEquals(LabelRoom.Fit.WHOLE, place(room, "b", false, second), "both texts show, whichever is placed first");
		}
	}

	@Test
	void aSlightlyOtherViewKeepsTheTextToo() {
		// the same two, three screen pixels of looking further: they move on the screen together, the room between the texts stays
		LabelRoom room = new LabelRoom(8);
		Object target = new Object();
		Object nearer = new Object();
		for (int frame = 0; frame < 12; frame++) {
			float shift = frame * SCREEN_PIXEL;
			room.clear(GUI_SCALE);
			assertEquals(LabelRoom.Fit.WHOLE, place(room, target, true, withNote(334.3f + shift, 150f + shift, GUESS_WIDTH, NOTE_WIDTH, TARGET_SIZE)));
			assertEquals(LabelRoom.Fit.WHOLE, place(room, nearer, false, text(349.3f + shift, 174.1f + shift, GUESS_WIDTH, FAR_SIZE)), "frame " + frame);
		}
	}

	@Test
	void textsThatReallyMeetGiveWayToTheTarget() {
		// the nearer guess's label 10 GUI pixels higher: its text runs into the warp hint's line
		float[] target = withNote(334.3f, 150f, GUESS_WIDTH, NOTE_WIDTH, TARGET_SIZE);
		float[] nearer = text(349.3f, 164.1f, GUESS_WIDTH, FAR_SIZE);
		assertTrue(nearer[1] < target[3], "they overlap");
		LabelRoom room = new LabelRoom(8);
		room.clear(GUI_SCALE);
		assertEquals(LabelRoom.Fit.WHOLE, place(room, "target", true, target), "the target keeps its text and its hint");
		assertEquals(LabelRoom.Fit.NONE, place(room, "nearer", false, nearer), "the other gives way");
		// the target keeps its text even placed after another, whatever lies there
		room.clear(GUI_SCALE);
		place(room, "nearer", false, nearer);
		assertEquals(LabelRoom.Fit.WHOLE, place(room, "target", true, target));
	}

	@Test
	void textsCloserThanTheMarginGiveWay() {
		LabelRoom room = new LabelRoom(8);
		room.clear(GUI_SCALE);
		assertEquals(LabelRoom.Fit.WHOLE, room.place(null, false, 100, 50, 160, 60));
		// one screen pixel apart: touching
		assertEquals(LabelRoom.Fit.NONE, room.place(null, false, 160 + SCREEN_PIXEL, 50, 200, 60));
		// four screen pixels apart: clear of the 3-pixel margin
		assertEquals(LabelRoom.Fit.WHOLE, room.place(null, false, 160 + 4 * SCREEN_PIXEL, 50, 200, 60));
		// below the first, two screen pixels: touching; ten: clear
		assertEquals(LabelRoom.Fit.NONE, room.place(null, false, 100, 60 + 2 * SCREEN_PIXEL, 140, 70));
		assertEquals(LabelRoom.Fit.WHOLE, room.place(null, false, 100, 60 + 10 * SCREEN_PIXEL, 140, 70));
		room.clear(GUI_SCALE);
		assertEquals(LabelRoom.Fit.WHOLE, room.place(null, false, 160 + SCREEN_PIXEL, 50, 200, 60), "a new frame starts empty");
	}

	@Test
	void aLabelAtTheEdgeSettlesInsteadOfFlickering() {
		LabelRoom room = new LabelRoom(8);
		Object key = new Object();
		// frame by frame the second label comes closer and goes again: margin 3, settle 2 (screen pixels)
		float[] gaps = {6f, 4f, 2f, 1.5f, 0.5f, 2f, 4f, 4.5f, 5.5f, 4f};
		LabelRoom.Fit[] expected = {
			LabelRoom.Fit.WHOLE, LabelRoom.Fit.WHOLE, LabelRoom.Fit.WHOLE, LabelRoom.Fit.WHOLE,  // shown: stays down to 1 pixel
			LabelRoom.Fit.NONE,                                                                    // closer than 1: goes
			LabelRoom.Fit.NONE, LabelRoom.Fit.NONE, LabelRoom.Fit.NONE,                            // hidden: stays up to 5 pixels
			LabelRoom.Fit.WHOLE, LabelRoom.Fit.WHOLE                                               // clear by 5: back, and stays
		};
		for (int frame = 0; frame < gaps.length; frame++) {
			room.clear(GUI_SCALE);
			room.place("fixed", true, 100, 50, 160, 60);
			float left = 160 + gaps[frame] * SCREEN_PIXEL;
			assertEquals(expected[frame], room.place(key, false, left, 50, left + 40, 60), "frame " + frame + ", " + gaps[frame] + " px");
		}
		// a label without a key, or new on the screen, has the plain margin
		room.clear(GUI_SCALE);
		room.place("fixed", true, 100, 50, 160, 60);
		assertEquals(LabelRoom.Fit.WHOLE, room.place(new Object(), false, 160 + 3.5f * SCREEN_PIXEL, 50, 220, 60));
		assertEquals(LabelRoom.Fit.NONE, room.place(new Object(), false, 100, 60 + 2.5f * SCREEN_PIXEL, 160, 70));
	}

	@Test
	void aHeldBoxKeepsLaterLabelsOff() {
		LabelRoom room = new LabelRoom(8);
		room.clear();
		room.hold(100, 50, 160, 90);
		room.hold(110, 60, 170, 95);
		assertFalse(room.free(150, 40, 200, 55), "over a held box: not free");
		assertFalse(room.take(150, 40, 200, 55), "and not placed");
		assertTrue(room.free(100, 10, 160, 40), "above it: free");
		assertTrue(room.free(100, 10, 160, 40), "asking does not place it");
		assertTrue(room.take(100, 10, 160, 40));
	}

	@Test
	void theTargetFirstThenASeenThingBeforeAGuessThenTheNearer() {
		// the marker the line points to before all: a farther guess before a nearer seen burrow
		assertTrue(LabelRoom.order(true, true, 193, false, false, 5) < 0);
		assertTrue(LabelRoom.order(false, false, 5, true, true, 193) > 0);
		// "Mob · 30 m" (seen) before "Guess · 10 m", whatever the distance
		assertTrue(LabelRoom.order(false, false, 30, false, true, 10) < 0);
		assertTrue(LabelRoom.order(false, true, 10, false, false, 30) > 0);
		// two guesses: the nearer first
		assertTrue(LabelRoom.order(false, true, 181, false, true, 193) < 0);
		assertTrue(LabelRoom.order(false, true, 193, false, true, 181) > 0);
	}

	/** A shared rare mob's label (2026-12-02): placed before every other, the line's target too; of two shared ones, the nearer first. */
	@Test
	void aSharedOneFirstTheNearerOfTwoThenTheTarget() {
		// shared at 150 m before the target at 20 m and a seen burrow at 5 m
		assertTrue(LabelRoom.order(true, false, false, 150, false, true, true, 20) < 0);
		assertTrue(LabelRoom.order(false, true, true, 20, true, false, false, 150) > 0);
		assertTrue(LabelRoom.order(true, false, false, 150, false, false, false, 5) < 0);
		// two shared ones: the nearer first, whatever else they are
		assertTrue(LabelRoom.order(true, false, false, 40, true, true, false, 150) < 0);
		assertTrue(LabelRoom.order(true, true, false, 150, true, false, false, 40) > 0);
		// without one, the order as before: the target, then a seen thing, then the nearer
		assertTrue(LabelRoom.order(false, true, true, 193, false, false, false, 5) < 0);
		assertTrue(LabelRoom.order(false, false, false, 30, false, false, true, 10) < 0);
	}
}
