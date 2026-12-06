package dev.tim1337.lumio.api.experimental.util;

/**
 * Whether a line from the eyes reaches a point, block by block, and which points of a box to try: the plain logic under {@link Sight#partlyVisible},
 * tested without the game. Each block the line passes asks whether it stops the line there; the game answers by the block's real shape and
 * whether it is see-through, so ice, glass, leaves, bars and plants never stop it, and the open part of a fence, slab or stair lets it pass.
 */
public final class SightLine {
	/** Whether a block stops a line: the game's answer, or a test's small setup. */
	@FunctionalInterface
	public interface Blocks {
		/**
		 * @return whether the block at x, y, z stops the line from (fromX, fromY, fromZ) to (toX, toY, toZ), which passes through it
		 */
		boolean stops(int x, int y, int z, double fromX, double fromY, double fromZ, double toX, double toY, double toZ);
	}

	/** How far in from a box's edges the points lie, so a point on a face never sits in the block beside it. */
	static final double INSET = 0.04;
	/** The heights of the points on the middle line, as parts of the box's height: head, chest, hips, feet. */
	private static final double[] MIDDLE_HEIGHTS = {0.9, 0.7, 0.5, 0.1};
	/** The heights of the points on the four upright edges: near the top and in the middle. */
	private static final double[] EDGE_HEIGHTS = {0.85, 0.5};
	/** How many points a box gives: four on its middle line and two on each of its four upright edges. */
	public static final int POINTS = MIDDLE_HEIGHTS.length + 4 * EDGE_HEIGHTS.length;
	/** A line longer than this many blocks is never followed (far beyond anything that is checked). */
	private static final int MOST_BLOCKS = 512;

	private SightLine() {
	}

	/**
	 * Writes the points to try on a box into {@code into} (x, y, z after each other, {@link #POINTS} of them): its middle line at the head, chest,
	 * hips and feet, then its four upright edges near the top and in the middle.
	 */
	public static void points(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double[] into) {
		double middleX = (minX + maxX) / 2.0;
		double middleZ = (minZ + maxZ) / 2.0;
		double height = maxY - minY;
		int at = 0;
		for (double part : MIDDLE_HEIGHTS) {
			into[at++] = middleX;
			into[at++] = minY + height * part;
			into[at++] = middleZ;
		}
		double left = minX + INSET;
		double right = maxX - INSET;
		double front = minZ + INSET;
		double back = maxZ - INSET;
		for (double part : EDGE_HEIGHTS) {
			double y = minY + height * part;
			for (int corner = 0; corner < 4; corner++) {
				into[at++] = corner < 2 ? left : right;
				into[at++] = y;
				into[at++] = corner % 2 == 0 ? front : back;
			}
		}
	}

	/**
	 * @return whether nothing stops the line from the eyes to the point: each block it passes, the point's own block too (a corpse frozen into
	 *         ice is seen through the ice, one inside stone is not), is asked whether it stops the line
	 */
	public static boolean clear(Blocks blocks, double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
		int x = floor(fromX);
		int y = floor(fromY);
		int z = floor(fromZ);
		int endX = floor(toX);
		int endY = floor(toY);
		int endZ = floor(toZ);
		double dx = toX - fromX;
		double dy = toY - fromY;
		double dz = toZ - fromZ;
		int stepX = Double.compare(dx, 0.0);
		int stepY = Double.compare(dy, 0.0);
		int stepZ = Double.compare(dz, 0.0);
		// how far along the line (0 to 1) the next block border on each axis lies, and how far one block is
		double nextX = stepX == 0 ? Double.MAX_VALUE : ((stepX > 0 ? x + 1 : x) - fromX) / dx;
		double nextY = stepY == 0 ? Double.MAX_VALUE : ((stepY > 0 ? y + 1 : y) - fromY) / dy;
		double nextZ = stepZ == 0 ? Double.MAX_VALUE : ((stepZ > 0 ? z + 1 : z) - fromZ) / dz;
		double acrossX = stepX == 0 ? Double.MAX_VALUE : stepX / dx;
		double acrossY = stepY == 0 ? Double.MAX_VALUE : stepY / dy;
		double acrossZ = stepZ == 0 ? Double.MAX_VALUE : stepZ / dz;
		for (int passed = 0; passed < MOST_BLOCKS; passed++) {
			if (blocks.stops(x, y, z, fromX, fromY, fromZ, toX, toY, toZ)) {
				return false;
			}
			if (x == endX && y == endY && z == endZ) {
				return true;
			}
			if (nextX <= nextY && nextX <= nextZ) {
				if (nextX > 1.0) {
					return true;
				}
				x += stepX;
				nextX += acrossX;
			} else if (nextY <= nextZ) {
				if (nextY > 1.0) {
					return true;
				}
				y += stepY;
				nextY += acrossY;
			} else {
				if (nextZ > 1.0) {
					return true;
				}
				z += stepZ;
				nextZ += acrossZ;
			}
		}
		return false;
	}

	/**
	 * @return whether the line from (fromX, fromY, fromZ) to (toX, toY, toZ) passes through the box: for a test's setup (the game asks a block's
	 *         own shape)
	 */
	public static boolean crosses(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double fromX, double fromY, double fromZ,
		double toX, double toY, double toZ) {
		double enter = 0.0;
		double leave = 1.0;
		double[] from = {fromX, fromY, fromZ};
		double[] along = {toX - fromX, toY - fromY, toZ - fromZ};
		double[] low = {minX, minY, minZ};
		double[] high = {maxX, maxY, maxZ};
		for (int axis = 0; axis < 3; axis++) {
			if (Math.abs(along[axis]) < 1.0e-12) {
				if (from[axis] < low[axis] || from[axis] > high[axis]) {
					return false;
				}
				continue;
			}
			double a = (low[axis] - from[axis]) / along[axis];
			double b = (high[axis] - from[axis]) / along[axis];
			enter = Math.max(enter, Math.min(a, b));
			leave = Math.min(leave, Math.max(a, b));
			if (enter > leave) {
				return false;
			}
		}
		return true;
	}

	private static int floor(double value) {
		return (int) Math.floor(value);
	}
}
