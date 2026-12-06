package dev.tim1337.lumio.features.visual.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The shown frame rate (2026-12-04: with the limit at 240 the bar read 237 all the time): the limit while it runs at it, else what was measured, calmly. */
class FpsReadingTest {
	@Test
	void atTheLimitTheLimitIsShown() {
		for (int measured = 236; measured <= 240; measured++) {
			assertEquals(240, new FpsReading().read(measured, 240), "measured " + measured);
		}
		assertEquals(240, new FpsReading().read(241, 240), "a frame over it too");
		assertEquals(230, new FpsReading().read(230, 240));
		assertEquals(235, new FpsReading().read(235, 240), "just under the band");
		assertEquals(60, new FpsReading().read(59, 60));
		assertEquals(58, new FpsReading().read(58, 60));
	}

	@Test
	void reachingAndLeavingTheLimitShowAtOnce() {
		FpsReading fps = new FpsReading();
		assertEquals(233, fps.read(233, 240));
		assertEquals(233, fps.read(235, 240), "held against flicker");
		assertEquals(240, fps.read(237, 240), "4 frames more, and at the limit");
		assertEquals(240, fps.read(236, 240));
		assertEquals(235, fps.read(235, 240), "out of the band by one frame");
		assertEquals(235, fps.read(232, 240), "from there the calm rule again");
		assertEquals(200, fps.read(200, 240));
	}

	@Test
	void aNewLimitCountsFromTheNextMeasurement() {
		FpsReading fps = new FpsReading();
		assertEquals(240, fps.read(238, 240));
		assertEquals(120, fps.read(119, 120), "in a menu");
		assertEquals(240, fps.read(237, 240));
		assertEquals(237, fps.read(237, FpsReading.UNLIMITED), "the limit taken away: nothing holds the old one");
	}

	@Test
	void withoutALimitNothingSnaps() {
		for (int measured : new int[] {59, 143, 237, 259, 260, 412}) {
			assertEquals(measured, new FpsReading().read(measured, FpsReading.limit(260, 0f)), "measured " + measured);
		}
		FpsReading fps = new FpsReading();
		fps.read(400, FpsReading.UNLIMITED);
		assertEquals(400, fps.read(410, FpsReading.UNLIMITED), "under a twentieth");
		assertEquals(420, fps.read(420, FpsReading.UNLIMITED));
	}

	@Test
	void withVSyncTheDisplaysRateIsTheLimit() {
		assertEquals(144, FpsReading.limit(260, 144f));
		assertEquals(144, FpsReading.limit(240, 143.98f));
		assertEquals(60, FpsReading.limit(60, 144f), "the game's own where it is lower");
		assertEquals(240, FpsReading.limit(240, 0f), "VSync off, or a display that tells no rate");
		assertEquals(FpsReading.UNLIMITED, FpsReading.limit(260, 0f));
		assertEquals(144, new FpsReading().read(142, FpsReading.limit(260, 144f)));
		assertEquals(140, new FpsReading().read(140, FpsReading.limit(260, 144f)));
	}
}
