package dev.tim1337.lumio.api.experimental.draw;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A label has a fixed size in the world, as a name tag does, and fades out where its text cannot be read. */
class WorldLabelTest {
	private static final int GUI_2_HEIGHT = 540;
	private static final int GUI_4_HEIGHT = 270;
	private static final double FOV = 70.0;
	private static final float CLOSE = 0.0001f;

	@Test
	void itGetsSmallerInProportionToTheDistance() {
		assertEquals(WorldLabel.size(4.0, GUI_2_HEIGHT, FOV) / 2f, WorldLabel.size(8.0, GUI_2_HEIGHT, FOV), CLOSE);
		assertEquals(WorldLabel.size(5.0, GUI_2_HEIGHT, FOV) / 6f, WorldLabel.size(30.0, GUI_2_HEIGHT, FOV), CLOSE);
	}

	@Test
	void itHasNoLeastSizeFarAway() {
		assertTrue(WorldLabel.size(100.0, GUI_2_HEIGHT, FOV) < 0.2f);
	}

	@Test
	void itStopsGrowingWhenStandingInTheMob() {
		assertEquals(WorldLabel.size(2.0, GUI_2_HEIGHT, FOV), WorldLabel.size(0.5, GUI_2_HEIGHT, FOV), CLOSE);
	}

	@Test
	void itIsTheSameOnTheScreenAtEveryGuiScale() {
		assertEquals(WorldLabel.size(6.0, GUI_2_HEIGHT, FOV) * 2f, WorldLabel.size(6.0, GUI_4_HEIGHT, FOV) * 4f, CLOSE);
	}

	@Test
	void itIsFullyShownAtAFightingDistance() {
		for (double blocks = 3.0; blocks <= 8.0; blocks += 0.5) {
			assertEquals(1f, WorldLabel.fade(WorldLabel.size(blocks, GUI_2_HEIGHT, FOV), 2.0), CLOSE, "at " + blocks);
			assertEquals(1f, WorldLabel.fade(WorldLabel.size(blocks, GUI_4_HEIGHT, FOV), 4.0), CLOSE, "at " + blocks);
		}
	}

	@Test
	void itIsGoneWhereTheTextCouldNotBeRead() {
		assertEquals(0f, WorldLabel.fade(WorldLabel.size(30.0, GUI_2_HEIGHT, FOV), 2.0), CLOSE);
	}

	@Test
	void itFadesSoftlyAndComesBackTheSameWay() {
		float last = 1f;
		boolean between = false;
		for (double blocks = 8.0; blocks <= 30.0; blocks += 0.25) {
			float fade = WorldLabel.fade(WorldLabel.size(blocks, GUI_2_HEIGHT, FOV), 2.0);
			assertTrue(fade <= last + CLOSE, "at " + blocks);
			assertTrue(last - fade < 0.2f, "a soft step at " + blocks);
			between |= fade > 0.1f && fade < 0.9f;
			last = fade;
		}
		assertTrue(between);
	}

	@Test
	void inThePixelFontItStepsToWholeScreenPixelsPerLabelPixel() {
		// GUI 3: a Diana label shrinks from 1 to 0.65 with the distance, 3 to 1.95 screen pixels per label pixel: 3, then 2, never between
		assertEquals(1f, WorldLabel.wholeStep(1f, 3.0), CLOSE);
		assertEquals(1f, WorldLabel.wholeStep(0.9f, 3.0), CLOSE);
		assertEquals(2f / 3f, WorldLabel.wholeStep(0.8f, 3.0), CLOSE);
		assertEquals(2f / 3f, WorldLabel.wholeStep(0.65f, 3.0), CLOSE);
		// GUI 2: 2, then 1
		assertEquals(0.5f, WorldLabel.wholeStep(0.7f, 2.0), CLOSE);
		assertEquals(1f, WorldLabel.wholeStep(0.8f, 2.0), CLOSE);
	}

	@Test
	void inThePixelFontItIsNeverBelowOneScreenPixelPerLabelPixel() {
		assertEquals(1f / 3f, WorldLabel.wholeStep(0.05f, 3.0), CLOSE);
		assertEquals(0.5f, WorldLabel.wholeStep(0.1f, 2.0), CLOSE);
	}

	@Test
	void onlyThePixelFontSteps() {
		try {
			Draw.setPixelFont(false);
			assertEquals(0.8f, WorldLabel.fontSize(0.8f, 3.0), CLOSE);
			Draw.setPixelFont(true);
			assertEquals(2f / 3f, WorldLabel.fontSize(0.8f, 3.0), CLOSE);
			// a size already stepped stays as it is, so a label stepped before it is drawn is drawn at that size
			assertEquals(2f / 3f, WorldLabel.fontSize(WorldLabel.fontSize(0.8f, 3.0), 3.0), CLOSE);
		} finally {
			Draw.setPixelFont(false);
		}
	}

	@Test
	void aPlaceMovesToTheNearestWholeScreenPixel() {
		assertEquals(100f, WorldLabel.wholePixel(100.1f, 3.0), CLOSE);
		assertEquals(100f + 1f / 3f, WorldLabel.wholePixel(100.3f, 3.0), CLOSE);
		assertEquals(50.5f, WorldLabel.wholePixel(50.4f, 2.0), CLOSE);
	}

	@Test
	void textIsMeasuredAtTheLabelsSizeAndTheZoomComesBack() {
		Draw.setZoom(1f);
		float[] place = new float[WorldLabel.PLACE_VALUES];
		place[WorldLabel.SIZE] = 0.65f;
		float before = WorldLabel.measuring(place);
		assertEquals(0.65f, Draw.zoom(), CLOSE);
		WorldLabel.measured(before);
		assertEquals(1f, Draw.zoom(), CLOSE);
	}

	@Test
	void thePixelFontDrawsSmallTextAtAWholeSize() {
		// regular text at the nearest whole size, small text one size smaller where that is not much smaller, else full
		assertEquals(3f, Draw.wholePixelScale(1f, 3f) * 3f, CLOSE);
		assertEquals(2f, Draw.wholePixelScale(0.85f, 3f) * 3f, CLOSE);
		assertEquals(2f, Draw.wholePixelScale(0.85f, 2f) * 2f, CLOSE);
		assertEquals(1f, Draw.wholePixelScale(1f, 1f), CLOSE);
	}

	@Test
	void everyChangeOfTheFontsMakesANewGeneration() {
		int before = TextMeasures.generation();
		TextMeasures.changed();
		assertTrue(TextMeasures.generation() != before);
	}
}
