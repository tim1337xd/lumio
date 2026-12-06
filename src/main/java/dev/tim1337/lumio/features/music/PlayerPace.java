package dev.tim1337.lumio.features.music;

import java.lang.ref.WeakReference;

/**
 * Where the player was and how fast they go, for the lyrics in the world: whether they moved since the last frame (the Cut-out "Auto" flow
 * turns pages while they move) and their speed and way over a fifth of a second (a block placed ahead while moving fast). Plain numbers, so it is
 * unit tested.
 */
final class PlayerPace {
	/** The player moves when they go this far between two frames, in blocks. */
	static final double MOVED_BLOCKS = 0.03;
	/** The speed is measured over this long, in seconds. */
	static final float SPEED_SECONDS = 0.2f;

	private double lastX = Double.NaN;
	private double lastY;
	private double lastZ;
	/** The speed in blocks per second and the way the player goes, and where they were when it was last measured. */
	private double speed;
	private double goX;
	private double goY;
	private double goZ;
	private double speedX = Double.NaN;
	private double speedY;
	private double speedZ;
	private float sinceSpeed;
	/** The world the last frame was in, held weakly so a world left is not kept in memory. */
	private WeakReference<Object> level = new WeakReference<>(null);

	/**
	 * A frame: the player stands here.
	 *
	 * @param level the world the player is in (any object that is another one in another world)
	 * @param dt    the seconds since the last frame
	 * @return whether the player moved since the last frame (the first frame counts as moved)
	 */
	boolean watch(Object level, double x, double y, double z, float dt) {
		if (level != this.level.get()) {
			// another world: where the player was in the one before means nothing here
			forget();
			this.level = new WeakReference<>(level);
		}
		boolean moved = Double.isNaN(lastX) || Math.abs(x - lastX) + Math.abs(y - lastY) + Math.abs(z - lastZ) > MOVED_BLOCKS;
		sinceSpeed += dt;
		if (Double.isNaN(speedX)) {
			speedX = x;
			speedY = y;
			speedZ = z;
			sinceSpeed = 0f;
		} else if (sinceSpeed >= SPEED_SECONDS) {
			double way = Math.sqrt((x - speedX) * (x - speedX) + (y - speedY) * (y - speedY) + (z - speedZ) * (z - speedZ));
			speed = way / sinceSpeed;
			if (way > 1e-3) {
				goX = (x - speedX) / way;
				goY = (y - speedY) / way;
				goZ = (z - speedZ) / way;
			}
			speedX = x;
			speedY = y;
			speedZ = z;
			sinceSpeed = 0f;
		}
		lastX = x;
		lastY = y;
		lastZ = z;
		return moved;
	}

	/** The lyrics were switched off (or the world changed): where the player was, their speed and way are forgotten, as in a fresh game. */
	void forget() {
		lastX = Double.NaN;
		speedX = Double.NaN;
		speed = 0.0;
		goX = 0.0;
		goY = 0.0;
		goZ = 0.0;
		sinceSpeed = 0f;
	}

	/** @return the speed in blocks per second */
	double speed() {
		return speed;
	}

	double goX() {
		return goX;
	}

	double goY() {
		return goY;
	}

	double goZ() {
		return goZ;
	}
}
