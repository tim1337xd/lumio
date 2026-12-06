package dev.tim1337.lumio.features.music;

/**
 * The line of sight to a block of the lyrics as it is placed: a few rays from the eye to points all over it, from edge to edge. What they meet says how
 * much nearer, along the same lines of sight, the block has to stand to be seen whole; it then keeps its place and size on the screen. Plain logic, tested
 * without the game.
 */
final class LyricSight {
	/** The rays: so many across and up the block. */
	static final int ACROSS = 7;
	static final int UP = 3;
	/** They go this much past the block, so it stands clear of what they meet: never in it and, looking down, never on the ground. */
	private static final double PAST = 1.15;

	/** How far the view reaches in a direction (unit length), at most as far as asked. */
	interface Reach {
		double along(double dx, double dy, double dz, double wanted);
	}

	/** What is told of a ray that met something: its direction (not of unit length) and how far it went. */
	interface Met {
		void at(double dx, double dy, double dz, double reached);
	}

	private LyricSight() {
	}

	/**
	 * @param dx         where the block's middle stands from the eye (x, y and z), in blocks
	 * @param halfWidth  half its width and ({@code halfHeight}) height, in blocks; it is turned to the eye
	 * @param atLeast    the rays go at least this far, in blocks: for a block in the sky, behind which nothing may stand either; 0 for any other
	 * @return the share of its distance it can stand at with nothing before it: 1 or more where nothing is
	 */
	static double share(double dx, double dy, double dz, double halfWidth, double halfHeight, double atLeast, Reach reach, Met met) {
		float[] facing = LyricReadable.facingEye(-dx, -dy, -dz);
		double[] axes = LyricUpright.axes(facing[0], facing[1]);
		double least = Double.MAX_VALUE;
		for (int i = 0; i < ACROSS; i++) {
			double side = (2.0 * i / (ACROSS - 1) - 1.0) * halfWidth;
			for (int k = 0; k < UP; k++) {
				double rise = (2.0 * k / (UP - 1) - 1.0) * halfHeight;
				double x = dx + side * axes[3] + rise * axes[0];
				double y = dy + side * axes[4] + rise * axes[1];
				double z = dz + side * axes[5] + rise * axes[2];
				double length = Math.sqrt(x * x + y * y + z * z);
				double wanted = Math.max(atLeast, length * PAST);
				double reached = reach.along(x / length, y / length, z / length, wanted);
				if (reached < wanted) {
					least = Math.min(least, reached / wanted);
					met.at(x, y, z, reached);
				}
			}
		}
		return least;
	}
}
