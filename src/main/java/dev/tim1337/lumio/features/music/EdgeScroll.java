package dev.tim1337.lumio.features.music;

/**
 * How a text longer than its room moves in the info bar's song segment (2026-11-29): in one direction only. It rests with its start at the left edge,
 * glides left at a calm, constant speed, and after its end, past a gap, its next copy comes in from the right; when that copy's start reaches the left
 * edge it rests again, so each round begins with the name standing still and readable from its first letter. It never jumps: the copy that comes in
 * stands exactly where the first one stood. Where text is hidden at an edge it fades out softly there. Time based, in fractions of a pixel, so it is
 * equally smooth at any frame rate. Plain logic, tested without the game.
 */
public final class EdgeScroll {
	/** How long the text rests at the start of each round, in seconds. */
	public static final float REST_SECONDS = 2f;
	/** How fast it glides, in GUI pixels per second. */
	public static final float SPEED = 20f;
	/** The gap between the text's end and its next copy, in GUI pixels. */
	public static final float GAP = 24f;
	/** How wide the soft fade at an edge is, in GUI pixels. */
	public static final float FADE = 12f;

	private EdgeScroll() {
	}

	/** @return how far one copy of the text and the gap after it reach: where the next copy starts */
	public static float loop(float width) {
		return width + GAP;
	}

	/**
	 * @param width   the text's width, in GUI pixels
	 * @param room    the room's width
	 * @param seconds how long the text has been scrolling
	 * @return how far the first copy is moved to the left now, from 0 (resting at the start) up to almost {@link #loop}; 0 for a text that fits
	 */
	public static float offset(float width, float room, double seconds) {
		if (width <= room || seconds <= 0) {
			return 0f;
		}
		double round = REST_SECONDS + loop(width) / SPEED;
		double at = seconds % round;
		return at < REST_SECONDS ? 0f : (float) ((at - REST_SECONDS) * SPEED);
	}

	/**
	 * @param left        a glyph's left edge
	 * @param right       its right edge
	 * @param roomLeft    the room's left edge
	 * @param roomRight   its right edge
	 * @param hiddenLeft  whether text is hidden past the room's left edge now (only while it moves): only then does that edge fade
	 * @param hiddenRight whether text is still coming past its right edge
	 * @return how visible the glyph is, from 0 to 1: fully away from a fading edge, less the nearer its middle is to it
	 */
	public static float visibility(float left, float right, float roomLeft, float roomRight, boolean hiddenLeft, boolean hiddenRight) {
		float middle = (left + right) / 2f;
		float shown = 1f;
		if (hiddenLeft) {
			shown = Math.min(shown, (middle - roomLeft) / FADE);
		}
		if (hiddenRight) {
			shown = Math.min(shown, (roomRight - middle) / FADE);
		}
		return Math.max(0f, Math.min(1f, shown));
	}
}
