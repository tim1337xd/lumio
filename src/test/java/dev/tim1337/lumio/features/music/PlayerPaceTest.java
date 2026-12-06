package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Where the player was, for the Cut-out "Auto" flow and the speed: a frame counts as moved when the player went further than a step, and the
 * first frame in a world, or after the lyrics were switched off and on, starts anew as in a fresh game, without the place or speed of before.
 */
class PlayerPaceTest {
	private static final float FRAME = 0.05f;
	private static final Object WORLD = new Object();

	@Test
	void theFirstFrameCountsAsMoved() {
		PlayerPace pace = new PlayerPace();
		assertTrue(pace.watch(WORLD, 0, 64, 0, FRAME));
		assertFalse(pace.watch(WORLD, 0, 64, 0, FRAME), "standing still");
		assertTrue(pace.watch(WORLD, 0.1, 64, 0, FRAME), "a step");
	}

	@Test
	void anotherWorldStartsAnew() {
		PlayerPace pace = new PlayerPace();
		runs(pace, WORLD);
		// the same spot in another world (the test worlds all start there): its first frame is as in a fresh game
		assertTrue(pace.watch(new Object(), 0, 64, 0, FRAME), "the first frame in another world counts as moved");
		assertEquals(0.0, pace.speed(), "no speed carried over from the world before");
	}

	@Test
	void switchedOffAndOnStartsAnew() {
		PlayerPace pace = new PlayerPace();
		runs(pace, WORLD);
		pace.forget();
		assertTrue(pace.watch(WORLD, 0, 64, 0, FRAME), "the first frame after switching on counts as moved");
		assertEquals(0.0, pace.speed(), "no speed carried over from before");
		assertEquals(0.0, pace.goX(), "no way carried over from before");
		// and the speed is measured anew from here
		for (int i = 1; i <= 8; i++) {
			pace.watch(WORLD, 0, 64, i * 0.25, FRAME);
		}
		assertEquals(5.0, pace.speed(), 1e-3);
		assertEquals(1.0, pace.goZ(), 1e-9);
	}

	/** The player runs along x at 5 blocks a second for a second and ends at 0, 64, 0. */
	private static void runs(PlayerPace pace, Object world) {
		for (int i = -20; i <= 0; i++) {
			pace.watch(world, i * 0.25, 64, 0, FRAME);
		}
		assertTrue(pace.speed() > 4.0, "running");
	}
}
