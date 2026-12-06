package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where a block goes in places as they are: an open field, under a roof, in a tunnel, before a wall; looking ahead and up, at a field of view of 70 and
 * 110. In the sky only while looking up into it, and always in free air where all of it is seen.
 */
class LyricSightTest {
	private static final int COLUMNS = WorldLyricOpenSky.COLUMNS;
	private static final int ROWS = WorldLyricOpenSky.ROWS;
	private static final double ASPECT = 16.0 / 9.0;
	private static final double FAR = 128.0;
	private static final double EYE = 1.62;
	private static final double[] HALF_FOVS = {35.0, 55.0};
	/** A block of three rows with room for ad-libs, as a share of the screen's half width and height. */
	private static final double HALF_WIDTH = 0.42;
	private static final double ROW_HEIGHT = 0.19;

	/** A place: solid boxes around the eye at 0, EYE, 0 (the ground's top at 0), each x1 y1 z1 x2 y2 z2; the player looks along z. */
	private record Place(double[]... boxes) {
		double along(double dx, double dy, double dz, double wanted) {
			double nearest = wanted;
			for (double[] box : boxes) {
				double from = 0.0;
				double to = wanted;
				double[] eye = {0.0, EYE, 0.0};
				double[] way = {dx, dy, dz};
				for (int axis = 0; axis < 3; axis++) {
					if (Math.abs(way[axis]) < 1e-9) {
						if (eye[axis] < box[axis] || eye[axis] > box[axis + 3]) {
							to = -1.0;
						}
						continue;
					}
					double a = (box[axis] - eye[axis]) / way[axis];
					double b = (box[axis + 3] - eye[axis]) / way[axis];
					from = Math.max(from, Math.min(a, b));
					to = Math.min(to, Math.max(a, b));
				}
				nearest = from <= to ? Math.min(nearest, from) : nearest;
			}
			return nearest;
		}

		/** @return how many of the boxes a point lies in */
		long inside(double x, double y, double z) {
			return Arrays.stream(boxes).filter(box -> x > box[0] && x < box[3] && y > box[1] && y < box[4] && z > box[2] && z < box[5]).count();
		}
	}

	private static final double[] GROUND = {-400, -10, -400, 400, 0, 400};
	private static final Place FIELD = new Place(GROUND);
	private static final Place ROOF = new Place(GROUND, new double[] {-30, 5, -30, 30, 6, 30});
	private static final Place TUNNEL = new Place(GROUND, new double[] {-10, 0, -50, -1.5, 10, 200}, new double[] {1.5, 0, -50, 10, 10, 200}, new double[] {-10, 3, -50, 10, 10, 200});
	private static final Place WALL = new Place(GROUND, new double[] {-30, 0, 5, 30, 20, 6});
	/** A field with trees all along ahead, 12 blocks high, 14 away. */
	private static final Place TREES = new Place(GROUND, new double[] {-200, 0, 14, 200, 12, 20});

	/** A slope that rises half a block with every block ahead; and a hole one block wide, three deep, with the player at its bottom. */
	private static final Place SLOPE = new Place(slope());
	private static final Place HOLE = new Place(GROUND, new double[] {-9, 0, -9, -0.5, 3, 9}, new double[] {0.5, 0, -9, 9, 3, 9}, new double[] {-9, 0, 0.5, 9, 3, 9},
		new double[] {-9, 0, -9, 9, 3, -0.5});

	private static double[][] slope() {
		double[][] boxes = new double[41][];
		boxes[0] = GROUND;
		for (int i = 1; i < boxes.length; i++) {
			boxes[i] = new double[] {-100, 0, i, 100, i * 0.5, i + 1};
		}
		return boxes;
	}

	private static LyricSpots.Ask ask(Place place, LyricSpots.Mode mode, double halfFov, double up) {
		LyricSpots.Ask ask = new LyricSpots.Ask();
		ask.mode = mode;
		ask.columns = COLUMNS;
		ask.rows = ROWS;
		ask.depth = new float[COLUMNS * ROWS];
		ask.sky = new boolean[COLUMNS * ROWS];
		ask.light = new float[COLUMNS * ROWS];
		Arrays.fill(ask.light, 0.3f);
		ask.tan = Math.tan(Math.toRadians(halfFov));
		double[] direction = new double[3];
		for (int r = 0; r < ROWS; r++) {
			for (int c = 0; c < COLUMNS; c++) {
				WorldLyricView.direction(WorldLyricOpenSky.screenX(c), WorldLyricOpenSky.screenY(r), 0.0, -up, halfFov, ASPECT, direction);
				double reached = place.along(direction[0], direction[1], direction[2], FAR);
				ask.depth[r * COLUMNS + c] = (float) reached;
				ask.sky[r * COLUMNS + c] = reached >= FAR;
			}
		}
		ask.horizonY = -Math.tan(Math.toRadians(up)) / ask.tan;
		ask.halfWidth = HALF_WIDTH;
		ask.rowHeight = ROW_HEIGHT;
		ask.wantedRows = 3;
		return ask;
	}

	/** The spot chosen as the drawing stands it: its middle from the eye and half its size, in blocks. */
	private static double[] stand(LyricSpots.Ask ask, LyricSpots.Spot spot, double halfFov, double up) {
		double[] direction = new double[3];
		WorldLyricView.direction(spot.x, spot.y, 0.0, -up, halfFov, ASPECT, direction);
		double halfWidth = ask.halfWidth * spot.scale;
		double halfHeight = spot.rows * ask.rowHeight * spot.scale / 2.0;
		return new double[] {direction[0] * spot.distance, direction[1] * spot.distance, direction[2] * spot.distance,
			spot.distance * halfSeen(spot.x - halfWidth, spot.y, spot.x + halfWidth, spot.y, halfFov, up),
			spot.distance * halfSeen(spot.x, spot.y - halfHeight, spot.x, spot.y + halfHeight, halfFov, up)};
	}

	/** @return half the size something has at a distance of 1 that reaches from one place of the picture to another */
	private static double halfSeen(double x1, double y1, double x2, double y2, double halfFov, double up) {
		double[] one = new double[3];
		double[] two = new double[3];
		WorldLyricView.direction(x1, y1, 0.0, -up, halfFov, ASPECT, one);
		WorldLyricView.direction(x2, y2, 0.0, -up, halfFov, ASPECT, two);
		return Math.tan(Math.acos(Math.min(1.0, one[0] * two[0] + one[1] * two[1] + one[2] * two[2])) / 2.0);
	}

	private static double share(Place place, double[] at, double atLeast) {
		return LyricSight.share(at[0], at[1], at[2], at[3], at[4], atLeast, place::along, (dx, dy, dz, reached) -> {
		});
	}

	/** Chooses as the lyrics do: a spot in the sky is looked at once more, and what the rays meet is noted for the next choice. */
	private static boolean chooseChecked(Place place, LyricSpots.Ask ask, LyricSpots.Spot spot, double halfFov, double up) {
		double[] at = new double[2];
		for (int tried = 0; LyricSpots.choose(ask, spot); tried++) {
			if (spot.kind != LyricSpots.Kind.SKY) {
				return true;
			}
			double[] block = stand(ask, spot, halfFov, up);
			double share = LyricSight.share(block[0], block[1], block[2], block[3], block[4], FAR, place::along, (dx, dy, dz, reached) -> {
				WorldLyricView.project(dx, dy, dz, 0.0, -up, halfFov, ASPECT, at);
				int column = WorldLyricOpenSky.column(at[0]);
				int row = WorldLyricOpenSky.row(at[1]);
				if (column >= 0 && row >= 0) {
					ask.sky[row * COLUMNS + column] = false;
				}
			});
			if (share >= 1.0) {
				return true;
			}
			ask.noSky |= tried > 0;
		}
		return false;
	}

	@Test
	void anOpenFieldLookingUpIsTheSky() {
		LyricSpots.Spot spot = new LyricSpots.Spot();
		for (double halfFov : HALF_FOVS) {
			for (LyricSpots.Mode mode : new LyricSpots.Mode[] {LyricSpots.Mode.AUTO, LyricSpots.Mode.SKY}) {
				for (double up = 30.0; up <= 80.0; up += 5.0) {
					LyricSpots.Ask ask = ask(FIELD, mode, halfFov, up);
					assertTrue(chooseChecked(FIELD, ask, spot, halfFov, up));
					assertEquals(LyricSpots.Kind.SKY, spot.kind, "looking " + up + " degrees up at " + halfFov * 2);
					assertTrue(spot.y - spot.rows * ROW_HEIGHT * spot.scale / 2.0 >= ask.horizonY, "all of it above the horizon");
					assertTrue(share(FIELD, stand(ask, spot, halfFov, up), FAR) >= 1.0, "nothing before or behind it");
				}
			}
		}
		LyricSpots.choose(ask(FIELD, LyricSpots.Mode.AROUND, 35.0, 45.0), spot);
		assertNotEquals(LyricSpots.Kind.SKY, spot.kind, "Around never takes the sky");
	}

	@Test
	void anOpenFieldLookingAheadOrDownIsNeverTheSky() {
		LyricSpots.Spot spot = new LyricSpots.Spot();
		for (double halfFov : HALF_FOVS) {
			// the last look still counted as ahead: 11 degrees up at 70, 23 at 110
			double most = Math.toDegrees(Math.atan(LyricSpots.LOOK_UP * Math.tan(Math.toRadians(halfFov)))) - 0.1;
			assertEquals(halfFov < 40 ? 12.0 : 23.0, most, 0.6);
			for (LyricSpots.Mode mode : LyricSpots.Mode.values()) {
				for (double up : new double[] {-25.0, -10.0, 0.0, 5.0, most}) {
					LyricSpots.Ask ask = ask(FIELD, mode, halfFov, up);
					String where = mode + " looking " + up + " up at " + halfFov * 2;
					assertTrue(LyricSpots.choose(ask, spot), where + ": in the world instead");
					assertNotEquals(LyricSpots.Kind.SKY, spot.kind, where);
					double[] at = stand(ask, spot, halfFov, up);
					assertTrue(at[1] <= LyricSpots.MOST_RISE_BLOCKS + 1e-6, where + ": in front of the player, not up in the sky: " + at[1] + " blocks up at " + spot.distance);
					assertTrue(spot.distance <= 48.0 + 1e-6, where + ": " + spot.distance + " blocks away");
				}
			}
		}
	}

	@Test
	void underARoofAndBeforeTreesTheSkyIsCovered() {
		LyricSpots.Spot spot = new LyricSpots.Spot();
		for (double halfFov : HALF_FOVS) {
			for (double up = 0.0; up <= 80.0; up += 10.0) {
				LyricSpots.Ask ask = ask(ROOF, LyricSpots.Mode.AUTO, halfFov, up);
				assertTrue(LyricSpots.choose(ask, spot));
				assertNotEquals(LyricSpots.Kind.SKY, spot.kind, "under a roof looking " + up + " up");
			}
			for (double up = 0.0; up <= 80.0; up += 5.0) {
				LyricSpots.Ask ask = ask(TREES, LyricSpots.Mode.AUTO, halfFov, up);
				assertTrue(chooseChecked(TREES, ask, spot, halfFov, up));
				assertTrue(spot.kind != LyricSpots.Kind.SKY || share(TREES, stand(ask, spot, halfFov, up), FAR) >= 1.0, "never over the trees, looking " + up + " up");
			}
			assertTrue(LyricSpots.choose(ask(TREES, LyricSpots.Mode.AUTO, halfFov, 70.0), spot));
			assertEquals(LyricSpots.Kind.SKY, spot.kind, "above the trees, looking well up");
		}
	}

	/**
	 * Looking down at flat ground, at a slope, in a hole, under a roof and anywhere else: where it has a place, many more rays than it was placed with find
	 * nothing before any part of it, and it hangs free above the ground.
	 */
	@Test
	void itStandsInFreeAirNeverInABlockAndNeverOnTheGround() {
		LyricSpots.Spot spot = new LyricSpots.Spot();
		int placed = 0;
		for (Place place : List.of(FIELD, SLOPE, HOLE, ROOF, TUNNEL, WALL, TREES)) {
			for (double halfFov : HALF_FOVS) {
				for (double up = -90.0; up <= 60.0; up += 5.0) {
					LyricSpots.Ask ask = ask(place, LyricSpots.Mode.AUTO, halfFov, up);
					double[] near = placed(place, ask, spot, halfFov, up);
					if (near == null) {
						continue;
					}
					placed++;
					float[] facing = LyricReadable.facingEye(-near[0], -near[1], -near[2]);
					double[] axes = LyricUpright.axes(facing[0], facing[1]);
					for (double side = -1.0; side <= 1.0; side += 0.05) {
						for (double rise = -1.0; rise <= 1.0; rise += 0.1) {
							double x = near[0] + side * near[3] * axes[3] + rise * near[4] * axes[0];
							double y = near[1] + side * near[3] * axes[4] + rise * near[4] * axes[1];
							double z = near[2] + side * near[3] * axes[5] + rise * near[4] * axes[2];
							double length = Math.sqrt(x * x + y * y + z * z);
							assertTrue(place.along(x / length, y / length, z / length, length) >= length - 1e-6, "something before it, looking " + up + " up");
							assertTrue(place.inside(x, y + EYE, z) == 0, "in a block");
							assertTrue(y + EYE >= 0.15, "on the ground, looking " + up + " up: " + (y + EYE));
						}
					}
				}
			}
		}
		assertTrue(placed > 200, "nearly always a place: " + placed);
	}

	/** @return the block as it stands (its middle from the eye, half its width and height), moved nearer by what the rays met; null where it has no place */
	private static double[] placed(Place place, LyricSpots.Ask ask, LyricSpots.Spot spot, double halfFov, double up) {
		if (!chooseChecked(place, ask, spot, halfFov, up)) {
			return null;
		}
		double[] at = stand(ask, spot, halfFov, up);
		double share = Math.min(1.0, share(place, at, 0.0));
		if (spot.distance * share < LyricSpots.LEAST_BLOCKS) {
			return null;
		}
		for (int i = 0; i < at.length; i++) {
			at[i] *= share;
		}
		return at;
	}

	@Test
	void lookingStraightDownOrInAHoleTheScreenShowsIt() {
		LyricSpots.Spot spot = new LyricSpots.Spot();
		for (double halfFov : HALF_FOVS) {
			assertNull(placed(HOLE, ask(HOLE, LyricSpots.Mode.AUTO, halfFov, 0.0), spot, halfFov, 0.0), "a hole one block wide");
			assertNull(placed(HOLE, ask(HOLE, LyricSpots.Mode.AUTO, halfFov, -60.0), spot, halfFov, -60.0), "looking down in it");
			assertNull(placed(FIELD, ask(FIELD, LyricSpots.Mode.AUTO, halfFov, -90.0), spot, halfFov, -90.0), "the ground at the feet is nearer than a block may stand");
		}
		// a shaft one block wide: nothing of that size is seen whole two blocks away
		Place shaft = new Place(GROUND, new double[] {-10, 0, -50, -0.5, 10, 200}, new double[] {0.5, 0, -50, 10, 10, 200}, new double[] {-10, 2, -50, 10, 10, 200});
		for (double halfFov : HALF_FOVS) {
			assertNull(placed(shaft, ask(shaft, LyricSpots.Mode.AUTO, halfFov, 0.0), spot, halfFov, 0.0));
		}
	}

	@Test
	void beforeAWallItStandsBeforeIt() {
		LyricSpots.Spot spot = new LyricSpots.Spot();
		double[] at = placed(WALL, ask(WALL, LyricSpots.Mode.AUTO, 35.0, 0.0), spot, 35.0, 0.0);
		assertEquals(LyricSpots.Kind.WALL, spot.kind);
		assertTrue(at[2] < 5.0 && Math.hypot(at[0], at[2]) >= 1.5, "before the wall: " + Arrays.toString(at));
	}

	@Test
	void aTurnedViewKeepsWhatMustBeSeenInside() {
		LyricSpots.Spot spot = new LyricSpots.Spot();
		List<Double> crosses = new ArrayList<>(List.of(-0.8, -0.4, 0.0, 0.4, 0.8));
		for (double cross : crosses) {
			LyricSpots.Ask ask = ask(FIELD, LyricSpots.Mode.AUTO, 35.0, 0.0);
			ask.crossX = cross;
			if (LyricSpots.choose(ask, spot)) {
				double half = HALF_WIDTH * spot.scale;
				assertTrue(spot.x - half >= cross - 1.0 && spot.x + half <= cross + 1.0, "in the view of now, " + cross + " off");
			}
		}
	}
}
