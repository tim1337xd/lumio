package dev.tim1337.lumio.features.waypoints;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The waypoints measure from the ground through a jump, and from the feet when the player leaves the ground for longer. */
class SteadyHeightTest {
	/** The feet over the ground in the game's jump, tick by tick (speed 0.42, gravity 0.08, drag 0.98), until it lands. */
	private static double[] jump() {
		double[] heights = new double[12];
		double height = 0;
		double speed = 0.42;
		for (int i = 0; i < heights.length; i++) {
			height += speed;
			speed = (speed - 0.08) * 0.98;
			heights[i] = Math.max(0, height);
		}
		return heights;
	}

	@Test
	void aJumpKeepsTheGround() {
		SteadyHeight steady = new SteadyHeight();
		assertEquals(64.0, steady.of(64.0, true));
		for (double up : jump()) {
			assertEquals(64.0, steady.of(64.0 + up, up == 0), "at " + up);
			assertEquals(up > 0, steady.inJump(), "in the jump at " + up);
		}
	}

	@Test
	void aJumpOntoABlockMeasuresFromItOnceLanded() {
		SteadyHeight steady = new SteadyHeight();
		steady.of(64.0, true);
		assertEquals(64.0, steady.of(65.2, false));
		assertEquals(65.0, steady.of(65.0, true));
	}

	@Test
	void fallingOrFlyingCountsTheFeet() {
		SteadyHeight steady = new SteadyHeight();
		steady.of(64.0, true);
		assertEquals(63.5, steady.of(63.5, false), "off an edge");
		assertEquals(64.5, steady.of(64.5, false), "and up again in the air: still the feet, the ground is forgotten");
		steady.of(64.0, true);
		assertEquals(66.0, steady.of(66.0, false), "higher than a jump");
		assertEquals(false, steady.inJump(), "flying is no jump");
	}

	@Test
	void withoutGroundTheFeet() {
		assertEquals(80.0, new SteadyHeight().of(80.0, false));
	}
}
