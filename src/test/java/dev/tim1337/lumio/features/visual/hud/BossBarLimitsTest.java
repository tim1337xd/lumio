package dev.tim1337.lumio.features.visual.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A boss bar's name and fill come from the server: the panel draws them within its bounds, whatever they are. */
class BossBarLimitsTest {
	@Test
	void theFillStaysBetweenEmptyAndFull() {
		assertEquals(0.5f, BossBarHudFeature.shownProgress(0.5f));
		assertEquals(0f, BossBarHudFeature.shownProgress(Float.NaN));
		assertEquals(0f, BossBarHudFeature.shownProgress(-3f));
		assertEquals(0f, BossBarHudFeature.shownProgress(Float.NEGATIVE_INFINITY));
		assertEquals(1f, BossBarHudFeature.shownProgress(Float.POSITIVE_INFINITY));
		assertEquals(1f, BossBarHudFeature.shownProgress(7f));
	}

	@Test
	void aFarLongerNameIsCut() {
		assertEquals("Some Boss", BossBarHudFeature.shownName("Some Boss"));
		assertEquals(BossBarHudFeature.MOST_NAME, BossBarHudFeature.shownName("x".repeat(30_000)).length());
	}
}
