package dev.tim1337.lumio.features.music;

import com.google.gson.JsonObject;

/**
 * Where a block of the lyrics in the world goes: the view decides, not what the player is doing. From the coarse grid of rays across the screen
 * ({@link WorldLyricOpenSky}: how far the view reaches in each cell, and where the sky is) a spot is chosen in this order of preference:
 * <ol>
 * <li>open sky, far away, but only while the player looks up into it ({@link #looksUp}) and nothing covers that piece of it;</li>
 * <li>an open spot in front of the player (a field, a clearing, a hall, along a tunnel), at the depth that is free there and never high above the player;</li>
 * <li>before the blocks in front (a wall, a cave, a room): off to the side or above, by default in the upper left or right of the view.</li>
 * </ol>
 * The block never stands in the quiet zone around the crosshair, which is small in an open view and grows as the surface the player looks at comes
 * near, nor over a line still standing. From the HUD (its panels, the hand and the held item) it only prefers to keep away: the lyrics are drawn behind it.
 * It always stands in free air where all of it is seen, never in, behind or under a block and never on the ground; where there is no such spot far enough away
 * the line shows on the screen instead.
 * So a block is tried in this order: whole at its size where the HUD leaves room; whole at its size reaching under the HUD, as little as it can; whole
 * but smaller, down to {@link #LEAST_SCALE}; and only then with fewer rows, which its lines then pass one after the other. Screen places run from -1 to
 * 1 across and up the picture (0 is the crosshair); the quiet zone is a share of the screen's height. Plain logic, tested without the game.
 */
final class LyricSpots {
	/** The player's choice: the sky while looking up into it and around otherwise, always around, or the sky first (around too for want of it). */
	enum Mode {
		AUTO, AROUND, SKY
	}

	/** Where a block stands, best first. */
	enum Kind {
		SKY, OPEN, WALL, NONE
	}

	private static final Kind[] KINDS = {Kind.SKY, Kind.OPEN, Kind.WALL};
	/** In the sky a block stands this far away, whatever the render distance. */
	static final double SKY_BLOCKS = LyricReach.SKY_BLOCKS;
	/** An open spot: the block stands at this share of the depth that is free there, between these distances. */
	static final double OPEN_SHARE = 0.85;
	static final double OPEN_LEAST_BLOCKS = 8.0;
	static final double OPEN_MOST_BLOCKS = 48.0;
	/** Before a wall, the ground or a ceiling: this far in front of the surface, in free air. */
	static final double WALL_GAP_BLOCKS = 1.0;
	/**
	 * The player looks up into the sky when the horizon lies at least this far below the crosshair, as a share of half the screen's height. A block of
	 * three rows reaches so far up and down from its middle, so beside the crosshair it has nothing but sky behind it. That is 12 degrees up at a field
	 * of view of 70, 23 at 110: looking straight ahead or down over an open field never counts, however much sky the picture shows.
	 */
	static final double LOOK_UP = 0.3;
	/** In the sky a block ends this far above the horizon, as a share of half the screen's height: its edges never dip into the ground far off. */
	private static final double ABOVE_HORIZON = 0.05;
	/** Away from the sky a block stands at most this far above the eye where there is sky behind it: in front of the player, not up in the sky, only nearer. */
	static final double MOST_RISE_BLOCKS = 6.0;
	/**
	 * A block is never nearer than this: nearer, a step would carry the player past it. While moving, never nearer than the way made in this many seconds,
	 * up to the least distance of an open spot.
	 */
	static final double LEAST_BLOCKS = 2.0;
	static final double LEAST_WAY_SECONDS = 1.0;
	/**
	 * The quiet zone around the crosshair, as a share of the screen's height, measured to the block's nearest edge: this small with a surface at
	 * {@link #QUIET_FAR_BLOCKS} or more at the crosshair, this large with one at {@link #QUIET_NEAR_BLOCKS} or less, by the logarithm of the
	 * distance between.
	 */
	static final float QUIET_LEAST = 0.06f;
	static final float QUIET_MOST = 0.30f;
	static final double QUIET_NEAR_BLOCKS = 2.0;
	static final double QUIET_FAR_BLOCKS = 48.0;
	/** The cells that count as "at and around the crosshair": this far from it across and up. */
	private static final double CROSSHAIR_ACROSS = 0.25;
	private static final double CROSSHAIR_UP = 0.12;
	/** A block keeps this far from the screen's edges. */
	static final double EDGE = 0.04;
	/** A good block has room for at least this many rows (or all it wants, if fewer), and for the rows of the line it starts with. */
	static final int GOOD_ROWS = 3;
	/**
	 * The smallest a block gets, as a share of the size chosen, and the steps down to it: the smallest words' capitals are then still 2.2 % of the
	 * screen's height at the size Small (24 pixels of 1080, half as much again as {@link LyricReach#SMALL_LEAST_PIXELS_AT_1080}). Under that nothing is shown.
	 */
	static final float LEAST_SCALE = 0.75f;
	private static final float SCALE_STEP = 0.05f;
	/** Before a wall a block aims at the upper left or right of the view: here, across and up. */
	static final double CORNER_ACROSS = 0.55;
	static final double CORNER_UP = 0.5;
	/** How much each wish counts among the spots that are allowed. */
	private static final double DEPTH_WEIGHT = 1.0;
	private static final double CALM_WEIGHT = 1.5;
	private static final double NEAR_ZONE_WEIGHT = 2.0;
	private static final double HORIZON_WEIGHT = 0.4;
	private static final double HORIZON_REACH = 0.3;
	private static final double SIDE_WEIGHT = 0.5;
	private static final double AHEAD_WEIGHT = 1.5;
	private static final double CORNER_WEIGHT = 2.0;
	/** Reaching under the HUD: how much the share of the block that lies there counts, more than the other wishes. */
	private static final double UNDER_WEIGHT = 8.0;
	/** The shares of a block that may lie under the HUD, tried one after the other over all kinds of spots: so it is rather before a wall than mostly covered. */
	private static final double[] UNDER_STEPS = {0.0, 0.25, 0.5, Double.MAX_VALUE};
	/** No spot scores more than this before what lies under the HUD is taken off. */
	private static final double MOST_SCORE = DEPTH_WEIGHT + 1.0 + HORIZON_WEIGHT + SIDE_WEIGHT;
	private static final String PLACEMENT_KEY = "world_placement";
	private static final String PLACE_KEY = "world_place";

	private LyricSpots() {
	}

	/** What is asked for: the view, the block and what it must keep clear of. One, reused. */
	static final class Ask {
		Mode mode = Mode.AUTO;
		/** The grid: per cell how far the view reaches, whether it shows sky, and how bright what it shows is; row by row from the top. */
		float[] depth;
		boolean[] sky;
		float[] light;
		int columns;
		int rows;
		/** The screen's width over its height. */
		double aspect = 16.0 / 9.0;
		/** Where the crosshair lies in the grid's picture: off the middle when the view has turned since the grid was looked at. */
		double crossX;
		double crossY;
		/** Where the horizon lies up the picture. */
		double horizonY;
		/** Half the block's width, the height of one of its rows, and the rows it wants and needs at least. */
		double halfWidth;
		double rowHeight;
		int wantedRows = 1;
		int leastRows = 1;
		/** The rows the line being placed takes itself: a room with fewer shows it row by row. */
		int lineRows = 1;
		/** The sizes tried, largest first, as shares of the size asked for: one for a size the player chose, several for Auto. */
		float[] scales = {1f};
		/** The tangent of half the vertical field of view. */
		double tan = Math.tan(Math.toRadians(35.0));
		/** The nearest a block may stand now, in blocks ({@link #LEAST_BLOCKS}). */
		double leastBlocks = LEAST_BLOCKS;
		/** Whether only the sky is asked about ({@link #chooseSky}). */
		boolean skyOnly;
		/** Whether the sky is out of the question: what it showed turned out to be covered. */
		boolean noSky;
		/** What it never stands over (the lines still standing): left, right, bottom, top each. */
		final double[][] taken = new double[32][4];
		int takenCount;
		/** What it keeps clear of where it can (the HUD's panels, the hand): else it reaches under them. */
		final double[][] covering = new double[64][4];
		int coveringCount;
		/** The side of the last placement: -1 left, 1 right, 0 none yet. */
		int lastSide;
		/**
		 * Moving: where the way ahead lies in the picture, and how far away a block near the player has to stand so that the way made while its line
		 * is sung changes its size on the screen by less than the drift allowed, in blocks.
		 */
		boolean moving;
		double aheadX;
		double aheadY;
		double aheadBlocks;

		void take(double left, double right, double bottom, double top) {
			takenCount = add(taken, takenCount, left, right, bottom, top);
		}

		void cover(double left, double right, double bottom, double top) {
			coveringCount = add(covering, coveringCount, left, right, bottom, top);
		}

		private static int add(double[][] rects, int count, double left, double right, double bottom, double top) {
			if (count == rects.length) {
				return count;
			}
			double[] rect = rects[count];
			rect[0] = left;
			rect[1] = right;
			rect[2] = bottom;
			rect[3] = top;
			return count + 1;
		}
	}

	/** The spot chosen. One, reused. */
	static final class Spot {
		Kind kind = Kind.NONE;
		/** Its middle in the grid's picture, how far away it stands, its rows, and how much smaller it is set. */
		double x;
		double y;
		double distance;
		int rows;
		float scale = 1f;
		/** The quiet zone it was chosen with. */
		float quiet;
		/** The share of it that lies under the HUD: 0 where there was free room for it. */
		float under;
		/** The nearest surface in its area, in blocks. */
		double surface;

		void set(Spot other) {
			kind = other.kind;
			x = other.x;
			y = other.y;
			distance = other.distance;
			rows = other.rows;
			scale = other.scale;
			quiet = other.quiet;
			under = other.under;
			surface = other.surface;
		}
	}

	/** @return the quiet zone for a surface this far away at the crosshair, as a share of the screen's height */
	static float quietZone(double crosshairDepth) {
		double t = Math.log(Math.max(crosshairDepth, 1e-3) / QUIET_NEAR_BLOCKS) / Math.log(QUIET_FAR_BLOCKS / QUIET_NEAR_BLOCKS);
		return (float) (QUIET_MOST - (QUIET_MOST - QUIET_LEAST) * Math.clamp(t, 0.0, 1.0));
	}

	/** @return how near the nearest surface at and around the crosshair is, in blocks */
	static double crosshairDepth(float[] depth, int columns, int rows, double crossX, double crossY) {
		double nearest = Double.MAX_VALUE;
		for (int r = 0; r < rows; r++) {
			double y = 1.0 - (r + 0.5) * 2.0 / rows;
			if (Math.abs(y - crossY) > CROSSHAIR_UP) {
				continue;
			}
			for (int c = 0; c < columns; c++) {
				double x = -1.0 + (c + 0.5) * 2.0 / columns;
				if (Math.abs(x - crossX) <= CROSSHAIR_ACROSS) {
					nearest = Math.min(nearest, depth[r * columns + c]);
				}
			}
		}
		// off the grid (the view turned far since the look): the middle of what was seen
		return nearest == Double.MAX_VALUE ? depth[rows / 2 * columns + columns / 2] : nearest;
	}

	/** @return how far a block's nearest edge is from the crosshair, as a share of the screen's height */
	static double fromCrosshair(double x, double y, double halfWidth, double halfHeight, double crossX, double crossY, double aspect) {
		double across = Math.max(0.0, Math.abs(x - crossX) - halfWidth) * aspect / 2.0;
		double up = Math.max(0.0, Math.abs(y - crossY) - halfHeight) / 2.0;
		return Math.sqrt(across * across + up * up);
	}

	/** @return whether the player looks up far enough for the lyrics to stand in the sky: the horizon well below the crosshair ({@link #LOOK_UP}) */
	static boolean looksUp(Ask ask) {
		return looksUp(ask.crossY, ask.horizonY);
	}

	static boolean looksUp(double crossY, double horizonY) {
		return crossY - horizonY >= LOOK_UP;
	}

	/** @return how far away a block at a place of the picture may stand and still be no more than {@link #MOST_RISE_BLOCKS} above the eye */
	private static double lowEnough(Ask ask, double x, double y) {
		double pitch = -Math.atan(ask.horizonY * ask.tan);
		double up = Math.sin(pitch) + y * ask.tan * Math.cos(pitch);
		double across = x * ask.tan * ask.aspect;
		return up <= 1e-6 ? Double.MAX_VALUE : MOST_RISE_BLOCKS * Math.sqrt(1.0 + y * y * ask.tan * ask.tan + across * across) / up;
	}

	/** @return whether there is a spot in the sky now, whatever the mode; only the sky is looked at */
	static boolean chooseSky(Ask ask, Spot out) {
		out.kind = Kind.NONE;
		if (!looksUp(ask)) {
			return false;
		}
		Mode mode = ask.mode;
		ask.mode = Mode.SKY;
		ask.skyOnly = true;
		try {
			return choose(ask, out);
		} finally {
			ask.mode = mode;
			ask.skyOnly = false;
		}
	}

	/**
	 * Chooses the block's spot.
	 *
	 * @return whether there is one; else nothing is drawn in the world (not even one row fits at the smallest size). Sky without sky in view falls back
	 *         as Auto does, to an open spot, then before a wall at the side (the user, 2026-11-28: lyrics are always shown somewhere); the next line
	 *         start tries the sky first again.
	 */
	static boolean choose(Ask ask, Spot out) {
		out.kind = Kind.NONE;
		out.scale = 1f;
		out.quiet = quietZone(crosshairDepth(ask.depth, ask.columns, ask.rows, ask.crossX, ask.crossY));
		// what the look wants: the line whole in its rows, and room for a few rows of the lines after it
		int good = Math.max(ask.leastRows, Math.min(ask.wantedRows, Math.max(GOOD_ROWS, ask.lineRows)));
		// fewer rows only where the good block does not fit at any size: a room smaller than a line shows its rows one after the other
		if (anySize(ask, Math.max(good, ask.wantedRows), good, out)) {
			return true;
		}
		for (int rows = good - 1; rows >= ask.leastRows; rows--) {
			if (anySize(ask, rows, rows, out)) {
				return true;
			}
		}
		if (ask.mode == Mode.SKY && !ask.skyOnly) {
			ask.mode = Mode.AROUND;
			try {
				return choose(ask, out);
			} finally {
				ask.mode = Mode.SKY;
			}
		}
		return false;
	}

	/** @return whether there is a spot for so many rows: at the sizes the player's choice allows, largest first, else smaller, down to the least that reads well */
	private static boolean anySize(Ask ask, int most, int least, Spot out) {
		for (float scale : ask.scales) {
			if (anyKind(ask, most, least, scale, out)) {
				return true;
			}
		}
		for (float scale = ask.scales[ask.scales.length - 1] - SCALE_STEP; scale >= LEAST_SCALE - 1e-4f; scale -= SCALE_STEP) {
			if (anyKind(ask, most, least, scale, out)) {
				return true;
			}
		}
		return false;
	}

	/** @return whether there is a spot of this size for so many rows, the best kind first: clear of the HUD with up to {@code most} rows, else under it */
	private static boolean anyKind(Ask ask, int most, int least, float scale, Spot out) {
		for (double mostUnder : UNDER_STEPS) {
			for (Kind kind : KINDS) {
				if (!allowed(ask.mode, kind)) {
					continue;
				}
				for (int rows = mostUnder > 0.0 ? least : most; rows >= least; rows--) {
					if (best(ask, kind, rows, scale, mostUnder, out)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * @return whether a mode takes a kind of spot: Auto all, Around the open spot and the wall, Sky the sky alone (without sky in view {@link #choose}
	 *         falls back as Around; such a spot is not kept past the line, so the next line start tries the sky again)
	 */
	static boolean allowed(Mode mode, Kind kind) {
		return switch (mode) {
			case AUTO -> kind != Kind.NONE;
			case AROUND -> kind == Kind.OPEN || kind == Kind.WALL;
			case SKY -> kind == Kind.SKY;
		};
	}

	/**
	 * Finds the best spot of a kind for a block of so many rows, on a lattice of half cells.
	 *
	 * @param mostUnder the most of it that may lie under the HUD, as a share; what does counts against a spot, so it is as little as can be
	 */
	private static boolean best(Ask ask, Kind kind, int rows, float scale, double mostUnder, Spot out) {
		double halfWidth = ask.halfWidth * scale;
		double halfHeight = rows * ask.rowHeight * scale / 2.0;
		double stepX = 1.0 / ask.columns;
		double stepY = 1.0 / ask.rows;
		double bestScore = -Double.MAX_VALUE;
		boolean found = false;
		int side = ask.lastSide != 0 ? ask.lastSide : deeperSide(ask);
		// the view may have turned since the grid was looked at: a block keeps to what both show
		double leftEdge = Math.max(-1.0, ask.crossX - 1.0);
		double rightEdge = Math.min(1.0, ask.crossX + 1.0);
		double topEdge = Math.min(1.0, ask.crossY + 1.0);
		double bottomEdge = Math.max(-1.0, ask.crossY - 1.0);
		for (double y = topEdge - EDGE - halfHeight; y >= bottomEdge + EDGE + halfHeight - 1e-9; y -= stepY) {
			for (double x = leftEdge + EDGE + halfWidth; x <= rightEdge - EDGE - halfWidth + 1e-9; x += stepX) {
				double away = fromCrosshair(x, y, halfWidth, halfHeight, ask.crossX, ask.crossY, ask.aspect);
				if (away < out.quiet || over(ask.taken, ask.takenCount, x, y, halfWidth, halfHeight)) {
					continue;
				}
				double under = under(ask, x, y, halfWidth, halfHeight);
				if (under > mostUnder || MOST_SCORE - UNDER_WEIGHT * under <= bestScore) {
					continue;
				}
				double score = -UNDER_WEIGHT * under + score(ask, kind, x, y, halfWidth, halfHeight, away - out.quiet, side);
				if (!Double.isNaN(score) && score > bestScore) {
					bestScore = score;
					found = true;
					out.kind = kind;
					out.x = x;
					out.y = y;
					out.rows = rows;
					out.scale = scale;
					out.distance = measuredDistance;
					out.surface = measuredSurface;
					out.under = (float) Math.min(1.0, under);
				}
			}
		}
		return found;
	}

	/** What {@link #score} found for the spot it last judged: how far the block stands there and the nearest surface. */
	private static double measuredDistance;
	private static double measuredSurface;

	/** @return how good a spot of a kind is, or NaN where the kind is not to be had there */
	private static double score(Ask ask, Kind kind, double x, double y, double halfWidth, double halfHeight, double beyondZone, int side) {
		double nearest = Double.MAX_VALUE;
		double sum = 0.0;
		double squares = 0.0;
		int solid = 0;
		int sky = 0;
		int count = 0;
		double halfCellX = 1.0 / ask.columns;
		double halfCellY = 1.0 / ask.rows;
		for (int r = 0; r < ask.rows; r++) {
			double cellY = 1.0 - (r + 0.5) * 2.0 / ask.rows;
			if (cellY - halfCellY >= y + halfHeight || cellY + halfCellY <= y - halfHeight) {
				continue;
			}
			for (int c = 0; c < ask.columns; c++) {
				double cellX = -1.0 + (c + 0.5) * 2.0 / ask.columns;
				if (cellX + halfCellX <= x - halfWidth || cellX - halfCellX >= x + halfWidth) {
					continue;
				}
				int cell = r * ask.columns + c;
				count++;
				nearest = Math.min(nearest, ask.depth[cell]);
				if (ask.sky[cell]) {
					sky++;
				} else {
					sum += ask.light[cell];
					squares += ask.light[cell] * ask.light[cell];
					solid++;
				}
			}
		}
		if (count == 0) {
			return Double.NaN;
		}
		double distance;
		switch (kind) {
			case SKY -> {
				if (ask.noSky || !looksUp(ask) || sky < count || y - halfHeight < ask.horizonY + ABOVE_HORIZON) {
					return Double.NaN;
				}
				distance = SKY_BLOCKS;
			}
			case OPEN -> {
				// it stands in free air, before everything in its area
				// moving, it may stand farther than the usual most, as far as the sight is free: so it keeps its size while the line is sung
				double most = ask.moving ? Math.max(OPEN_MOST_BLOCKS, Math.min(SKY_BLOCKS, ask.aheadBlocks)) : OPEN_MOST_BLOCKS;
				distance = Math.min(Math.min(most, nearest * OPEN_SHARE), sky > 0 ? lowEnough(ask, x, y) : Double.MAX_VALUE);
				if (distance < OPEN_LEAST_BLOCKS) {
					return Double.NaN;
				}
			}
			default -> {
				distance = nearest - WALL_GAP_BLOCKS;
				if (sky > 0) {
					distance = Math.min(distance, Math.max(LEAST_BLOCKS, lowEnough(ask, x, y)));
				}
				if (distance < ask.leastBlocks) {
					return Double.NaN;
				}
			}
		}
		measuredDistance = distance;
		measuredSurface = nearest;
		double mean = solid == 0 ? 0.0 : sum / solid;
		double busy = solid < 2 ? 0.0 : Math.sqrt(Math.max(0.0, squares / solid - mean * mean));
		double score = DEPTH_WEIGHT * Math.min(1.0, distance / OPEN_MOST_BLOCKS) - CALM_WEIGHT * busy + (kind == Kind.SKY ? sky / (double) count : 0.0);
		score += HORIZON_WEIGHT * Math.clamp((y - ask.horizonY) / HORIZON_REACH, -1.0, 1.0);
		if (kind == Kind.WALL) {
			// off to the side and above: the upper corner on the side with more room
			double cornerX = (side == 0 ? (x >= ask.crossX ? 1 : -1) : side) * CORNER_ACROSS;
			score -= CORNER_WEIGHT * Math.hypot((x - cornerX) * ask.aspect / 2.0, (y - CORNER_UP) / 2.0);
		} else {
			// just outside the quiet zone, not far out at the screen's edge
			score -= NEAR_ZONE_WEIGHT * beyondZone;
		}
		if (ask.moving && kind != Kind.SKY) {
			// ahead in the direction of travel, and far enough to stay in view, at its size, for the whole line
			score -= AHEAD_WEIGHT * Math.hypot((x - ask.aheadX) * ask.aspect / 2.0, (y - ask.aheadY) / 2.0);
			if (distance < ask.aheadBlocks) {
				score -= AHEAD_WEIGHT * (1.0 - distance / ask.aheadBlocks);
			}
		} else if (side != 0 && (x - ask.crossX) * side > 0.0) {
			score += SIDE_WEIGHT;
		}
		return score;
	}

	/** @return the side of the view that reaches deeper on the whole: -1 left, 1 right */
	static int deeperSide(Ask ask) {
		double left = 0.0;
		double right = 0.0;
		for (int r = 0; r < ask.rows; r++) {
			for (int c = 0; c < ask.columns; c++) {
				double x = -1.0 + (c + 0.5) * 2.0 / ask.columns;
				double depth = Math.min(ask.depth[r * ask.columns + c], OPEN_MOST_BLOCKS);
				if (x < ask.crossX) {
					left += depth;
				} else {
					right += depth;
				}
			}
		}
		return right >= left ? 1 : -1;
	}

	private static boolean over(double[][] rects, int count, double x, double y, double halfWidth, double halfHeight) {
		for (int i = 0; i < count; i++) {
			double[] rect = rects[i];
			if (x - halfWidth < rect[1] && x + halfWidth > rect[0] && y - halfHeight < rect[3] && y + halfHeight > rect[2]) {
				return true;
			}
		}
		return false;
	}

	/** @return the share of a block that lies under the HUD; where two of its elements lie over each other, that part counts for both */
	private static double under(Ask ask, double x, double y, double halfWidth, double halfHeight) {
		double area = 0.0;
		for (int i = 0; i < ask.coveringCount; i++) {
			double[] rect = ask.covering[i];
			double across = Math.min(x + halfWidth, rect[1]) - Math.max(x - halfWidth, rect[0]);
			double up = Math.min(y + halfHeight, rect[3]) - Math.max(y - halfHeight, rect[2]);
			area += Math.max(0.0, across) * Math.max(0.0, up);
		}
		return area / (4.0 * halfWidth * halfHeight);
	}

	/**
	 * A config from before the three placements: its "Manual" becomes the place chosen with it ("Around you" is Around, "In the sky" is Sky);
	 * Auto stays Auto.
	 */
	static void keepOldPlacement(JsonObject json) {
		if (json.has(PLACEMENT_KEY) && json.get(PLACEMENT_KEY).isJsonPrimitive() && "MANUAL".equals(json.get(PLACEMENT_KEY).getAsString())) {
			boolean sky = json.has(PLACE_KEY) && json.get(PLACE_KEY).isJsonPrimitive() && "SKY".equals(json.get(PLACE_KEY).getAsString());
			json.addProperty(PLACEMENT_KEY, sky ? Mode.SKY.name() : Mode.AROUND.name());
		}
	}
}
