package dev.tim1337.lumio.features.music;

/**
 * Fits a block of lyrics to the place on the screen it was given. A block is turned to the eye, so off the middle of a wide view it is seen larger than its
 * angles say, skewed, and off its middle: its size and where it is aimed at are found step by step, until what is drawn lies where it was chosen, as large
 * as it was chosen at most. The steps go half of the way each, as a block near the edge of a wide view grows much faster on the screen than in the world.
 * Plain numbers, so it is unit tested.
 */
final class LyricFit {
	private static final int PASSES = 12;
	/** One step changes the size by this at most, either way. */
	private static final double LEAST_STEP = 0.5;
	private static final double MOST_STEP = 1.5;
	/** Near enough: this share off the size, and this much of the screen's half off the middle. */
	private static final double SIZE_OFF = 0.02;
	private static final double PLACE_OFF = 0.01;
	/** What is still too large after the last step is made smaller once more, by this little more than it has to be. */
	private static final double LAST_MARGIN = 0.98;

	/** Right over or under the eye a wide block lies askew in the view, and the box around it is no measure: it is never made smaller than this share for it. */
	private static final double LEAST_SHARE = 0.25;

	/** The direction from the eye to the block's middle, of length one. */
	final double[] direction = new double[3];
	/** The block's size, in blocks per text unit and block of distance, and the turn and lean that face the eye. */
	double size;
	float facing;
	float tilt;
	/** Where the block is seen: {left, right, bottom, top} of the box around it. */
	final double[] seen = new double[4];
	private final double[] place = new double[2];

	/**
	 * @param x          where the block's middle belongs on the screen, from -1 to 1, and ({@code y}) up
	 * @param halfWidth  half its width on the screen, as a share of the screen's half width, and ({@code halfHeight}) of its half height
	 * @param perBlock   the size that gives it those in the middle of the view
	 * @param width      its width, and ({@code height}) height, in text units
	 */
	void fit(double x, double y, double halfWidth, double halfHeight, double perBlock, double width, double height, double yaw, double pitch, double halfFovY, double aspect) {
		double tan = Math.tan(Math.toRadians(halfFovY));
		// seen at an angle a block is larger by about the square of how much farther its place on the screen's plane is than the middle of it
		size = perBlock / (1.0 + x * x * tan * tan * aspect * aspect + y * y * tan * tan);
		double least = size * LEAST_SHARE;
		double aimX = x;
		double aimY = y;
		for (int pass = 0; pass < PASSES; pass++) {
			if (!see(aimX, aimY, width, height, yaw, pitch, halfFovY, aspect)) {
				size *= LEAST_STEP;
				aimX = x;
				aimY = y;
				continue;
			}
			double share = share(halfWidth, halfHeight);
			double offX = x - (seen[0] + seen[1]) / 2.0;
			double offY = y - (seen[2] + seen[3]) / 2.0;
			if (Math.abs(share - 1.0) < SIZE_OFF && Math.abs(offX) < PLACE_OFF && Math.abs(offY) < PLACE_OFF) {
				return;
			}
			size = Math.max(least, size * Math.sqrt(Math.clamp(share, LEAST_STEP * LEAST_STEP, MOST_STEP * MOST_STEP)));
			aimX += offX * 0.7;
			aimY += offY * 0.7;
		}
		if (!see(aimX, aimY, width, height, yaw, pitch, halfFovY, aspect)) {
			aimX = x;
			aimY = y;
			size *= LEAST_STEP;
			see(aimX, aimY, width, height, yaw, pitch, halfFovY, aspect);
		}
		double share = share(halfWidth, halfHeight);
		if (share < 1.0) {
			size = Math.max(least, size * share * LAST_MARGIN);
			see(aimX, aimY, width, height, yaw, pitch, halfFovY, aspect);
		}
	}

	/** @return how much larger than it is seen the block may be, to have its size on the screen */
	private double share(double halfWidth, double halfHeight) {
		return Math.min(2.0 * halfWidth / Math.max(1e-6, seen[1] - seen[0]), 2.0 * halfHeight / Math.max(1e-6, seen[3] - seen[2]));
	}

	/** Turns the block aimed at a place on the screen to the eye and writes where it is seen. @return whether all of it is in front of the eye */
	private boolean see(double aimX, double aimY, double width, double height, double yaw, double pitch, double halfFovY, double aspect) {
		WorldLyricView.direction(aimX, aimY, yaw, pitch, halfFovY, aspect, direction);
		float[] toEye = LyricReadable.facingEye(-direction[0], -direction[1], -direction[2]);
		facing = toEye[0];
		tilt = toEye[1];
		double[] axes = LyricUpright.axes(facing, tilt);
		seen[0] = Double.MAX_VALUE;
		seen[1] = -Double.MAX_VALUE;
		seen[2] = Double.MAX_VALUE;
		seen[3] = -Double.MAX_VALUE;
		for (int side = -1; side <= 1; side += 2) {
			for (int rise = -1; rise <= 1; rise += 2) {
				double across = side * width / 2.0 * size;
				double up = rise * height / 2.0 * size;
				if (!WorldLyricView.project(direction[0] + across * axes[3] + up * axes[0], direction[1] + across * axes[4] + up * axes[1],
					direction[2] + across * axes[5] + up * axes[2], yaw, pitch, halfFovY, aspect, place)) {
					return false;
				}
				seen[0] = Math.min(seen[0], place[0]);
				seen[1] = Math.max(seen[1], place[0]);
				seen[2] = Math.min(seen[2], place[1]);
				seen[3] = Math.max(seen[3], place[1]);
			}
		}
		return true;
	}
}
