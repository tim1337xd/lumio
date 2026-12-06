package dev.tim1337.lumio.features.waypoints;

/**
 * The height the waypoints measure their distance from (2026-12-05: "labels shift when I jump"): the player's feet on the ground, held through a jump.
 * A label's size, and its metres, follow its distance; measured from the rising and falling eye they changed in every jump, and the size, built
 * into the font at each step, changed the drawn width of the text by up to a tenth. Off the ground for longer, or farther than a jump (falling off
 * an edge, flying), the feet count as they are. Plain logic, tested without the game.
 */
final class SteadyHeight {
	/** How high a jump goes, in blocks: the game's rises 1.25 blocks. */
	static final double JUMP_BLOCKS = 1.3;
	/** Below the ground it stands on by this much, the player has stepped down. */
	private static final double DOWN_BLOCKS = 0.01;

	/** The ground the player last stood on, or NaN once he left it for more than a jump. */
	private double ground = Double.NaN;
	private boolean inJump;

	/**
	 * @param feet     the height of the player's feet now
	 * @param onGround whether he stands on something
	 * @return the height to measure from: the ground left for a jump, else the feet
	 */
	double of(double feet, boolean onGround) {
		if (onGround) {
			ground = feet;
		} else if (!Double.isNaN(ground) && (feet < ground - DOWN_BLOCKS || feet > ground + JUMP_BLOCKS)) {
			ground = Double.NaN;
		}
		inJump = !onGround && !Double.isNaN(ground);
		return Double.isNaN(ground) ? feet : ground;
	}

	/** @return whether the player is up in a jump now: off the ground he left, no farther than a jump */
	boolean inJump() {
		return inJump;
	}
}
