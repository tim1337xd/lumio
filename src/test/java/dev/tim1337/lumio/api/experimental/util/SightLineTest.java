package dev.tim1337.lumio.api.experimental.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Whether a corpse is seen, in small block setups: the player's eyes at x 0.5, the corpse (an armor stand's box, half a block wide and almost two
 * high) standing in the block at x 5, and what lies between at x 3.
 */
class SightLineTest {
	private static final double EYE_X = 0.5;
	private static final double EYE_Y = 1.62;
	private static final double EYE_Z = 0.5;

	/** A small world: per block its shape's boxes (as parts of the block), or none for air; see-through blocks never stop a line. */
	private static final class Setup implements SightLine.Blocks {
		private final Map<String, List<double[]>> shapes = new HashMap<>();
		private final Map<String, Boolean> seeThrough = new HashMap<>();

		Setup block(int x, int y, int z, boolean through, double[]... boxes) {
			shapes.put(x + "," + y + "," + z, new ArrayList<>(List.of(boxes)));
			seeThrough.put(x + "," + y + "," + z, through);
			return this;
		}

		Setup stone(int x, int y, int z) {
			return block(x, y, z, false, new double[] {0, 0, 0, 1, 1, 1});
		}

		Setup ice(int x, int y, int z) {
			return block(x, y, z, true, new double[] {0, 0, 0, 1, 1, 1});
		}

		@Override
		public boolean stops(int x, int y, int z, double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
			String key = x + "," + y + "," + z;
			if (!shapes.containsKey(key) || seeThrough.get(key)) {
				return false;
			}
			for (double[] box : shapes.get(key)) {
				if (SightLine.crosses(x + box[0], y + box[1], z + box[2], x + box[3], y + box[4], z + box[5], fromX, fromY, fromZ, toX, toY, toZ)) {
					return true;
				}
			}
			return false;
		}
	}

	/** @return whether any point of the corpse standing in the block at x 5 is seen from the eyes */
	private static boolean corpseSeen(Setup setup) {
		double[] points = new double[SightLine.POINTS * 3];
		SightLine.points(5.25, 0.0, 0.25, 5.75, 1.975, 0.75, points);
		for (int i = 0; i < SightLine.POINTS; i++) {
			if (SightLine.clear(setup, EYE_X, EYE_Y, EYE_Z, points[i * 3], points[i * 3 + 1], points[i * 3 + 2])) {
				return true;
			}
		}
		return false;
	}

	@Test
	void inTheOpen() {
		assertTrue(corpseSeen(new Setup()));
	}

	@Test
	void behindIce() {
		assertTrue(corpseSeen(new Setup().ice(3, 0, 0).ice(3, 1, 0).ice(3, 2, 0)), "ice is see-through");
	}

	@Test
	void behindAFence() {
		// a fence's post in the middle of its block: the middle line of the corpse is hidden, its edges show beside the post
		Setup fence = new Setup().block(3, 0, 0, false, new double[] {0.375, 0, 0.375, 0.625, 1, 0.625})
			.block(3, 1, 0, false, new double[] {0.375, 0, 0.375, 0.625, 1, 0.625});
		assertTrue(corpseSeen(fence));
	}

	@Test
	void behindAWallWithOnlyTheHeadShowing() {
		// stone below and a bottom slab on it: the line to the chest is stopped, the one to the head passes over the slab
		Setup wall = new Setup().stone(3, 0, 0).block(3, 1, 0, false, new double[] {0, 0, 0, 1, 0.5, 1});
		assertFalse(SightLine.clear(wall, EYE_X, EYE_Y, EYE_Z, 5.5, 1.38, 0.5), "the chest is hidden");
		assertTrue(corpseSeen(wall), "the head shows");
	}

	@Test
	void fullyHiddenBehindStone() {
		assertFalse(corpseSeen(new Setup().stone(3, 0, 0).stone(3, 1, 0).stone(3, 2, 0)));
	}

	@Test
	void frozenIntoIceIsSeenInsideStoneIsNot() {
		assertTrue(corpseSeen(new Setup().ice(5, 0, 0).ice(5, 1, 0)), "frozen into ice");
		assertFalse(corpseSeen(new Setup().stone(5, 0, 0).stone(5, 1, 0)), "inside stone");
	}
}
