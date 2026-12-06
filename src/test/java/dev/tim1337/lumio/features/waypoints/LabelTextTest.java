package dev.tim1337.lumio.features.waypoints;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An add-on's point whose distance is left out (the Diana markers within 50 blocks) shows its name alone. */
class LabelTextTest {
	@Test
	void anAddonsPointCanLeaveItsDistanceOut() {
		assertTrue(LabelText.showsDistance(true, true, false), "a flat marker names its distance");
		assertFalse(LabelText.showsDistance(true, true, true), "unless its add-on left it out");
		assertFalse(LabelText.showsDistance(true, false, false), "or the waypoints' look shows no distances");
		assertFalse(LabelText.showsDistance(false, true, false), "a group whose label is its name alone");
	}

	@Test
	void aLabelEasesToItsNewMiddleWhenItsMetresGo() {
		assertEquals(64f, LabelText.eased(-1f, 64f, 0.2f), "a new label starts at its own width");
		float width = 64f;
		float before = width;
		int frames = 0;
		while (width != 30f) {
			width = LabelText.eased(width, 30f, 0.2f);
			assertTrue(width < before && width >= 30f, "it narrows step by step, never past its new width: " + width);
			before = width;
			frames++;
		}
		assertTrue(frames > 5 && frames < 60, "eased over some frames, then there: " + frames);
	}

	/** A shared rare mob's label: "Sphinx" in its color, "Friend · 84 m" beside it at the distance's size. */
	@Test
	void aPostedLabelSplitsItsHeadlineFromTheRest() {
		assertEquals("Sphinx", LabelText.postedHead("Sphinx · Friend ·", " · "));
		assertEquals("Friend · 84 m", LabelText.postedRest("Sphinx · Friend ·", " · ", "84 m"));
		assertEquals("Friend", LabelText.postedRest("Sphinx · Friend ·", " · ", ""), "within 50 blocks: no metres");
		assertEquals("King Minos", LabelText.postedHead("King Minos", " · "), "a name without a sender");
		assertEquals("84 m", LabelText.postedRest("King Minos", " · ", "84 m"));
	}
}
