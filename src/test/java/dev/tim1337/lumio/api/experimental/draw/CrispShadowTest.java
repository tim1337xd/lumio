package dev.tim1337.lumio.api.experimental.draw;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A world label's drop shadow (2026-12-02): whole screen pixels at any size, at least one, so it stays crisp far away, where three quarters of a
 * label pixel used to fall between screen pixels and smear.
 */
class CrispShadowTest {
	private static final float DROP = 0.75f;
	private static final float TOLERANCE = 1e-5f;

	@Test
	void aDropIsWholeScreenPixelsAndNeverLessThanOne() {
		// a near label at GUI scale 2: one and a half screen pixels become two, one label pixel
		assertEquals(1f, Draw.wholeScreenPixels(DROP, 2f), TOLERANCE);
		// far away (0.65 of its size at GUI scale 2, 1.3 screen pixels per label pixel): exactly one screen pixel
		assertEquals(1f, Draw.wholeScreenPixels(DROP, 1.3f) * 1.3f, TOLERANCE);
		// so small that it would round to nothing: still one screen pixel
		assertEquals(1f, Draw.wholeScreenPixels(DROP, 0.5f) * 0.5f, TOLERANCE);
		// at GUI scale 4: three screen pixels
		assertEquals(3f, Draw.wholeScreenPixels(DROP, 4f) * 4f, TOLERANCE);
	}
}
