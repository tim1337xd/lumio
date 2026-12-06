package dev.tim1337.lumio.features.waypoints;

/**
 * Where the label of a whole-block marker stands, the same near and far, and only there (2026-12-05: it never moves aside for another label): centered
 * over the marker's top edge; with a beam, which would run through it there, right of the marker, level with its middle. All in GUI pixels of the
 * screen. Plain logic, tested without the game.
 */
final class MarkLabelPlace {
	/** Between a marker and its label. */
	static final float GAP = 3f;

	private MarkLabelPlace() {
	}

	/**
	 * @param mark the marker's edges on the screen: left, top, right, bottom
	 * @param lean how far a centered text stands right of the marker's middle (an eased width), in GUI pixels
	 * @return the left end of a text this wide
	 */
	static float left(boolean beam, float[] mark, float width, float lean) {
		return beam ? mark[2] + GAP : (mark[0] + mark[2] - width) / 2f + lean;
	}

	/** @return the top of a text this high */
	static float top(boolean beam, float[] mark, float height) {
		return beam ? (mark[1] + mark[3] - height) / 2f : mark[1] - GAP - height;
	}
}
