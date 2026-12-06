package dev.tim1337.lumio.features.waypoints;

/**
 * Where two waypoint labels overlap on the screen (rule of 2026-12-05): both keep their place by their own marker and their whole text, and the one
 * whose marker is farther away fades out until they are apart again. Nothing moves aside or gets shorter. The fade has a dead band, so it does not
 * blink while the player jumps (the labels of a near and a far marker slide over each other as the eye rises and falls):
 * <ul>
 * <li>across: it starts only where the texts overlap by more than {@link #START_OVERLAP_PIXELS} and ends only once they are
 * {@link #END_APART_PIXELS} apart (a touch, a shadow or one row of pixels in common is no overlap);</li>
 * <li>in a jump: while the player is up in one ({@link SteadyHeight#inJump}) no label starts to go or to come back; the labels of a near and a far
 * marker can meet or part for the whole 0.6 s in the air, longer than any short delay;</li>
 * <li>in time: the overlap must last {@link #OUT_AFTER_MILLIS} before the label goes, and the room {@link #BACK_AFTER_MILLIS} before it comes back,
 * so a label at the edge of another, wobbling by a pixel as the player walks or turns, holds still;</li>
 * <li>an easing: out in {@link #OUT_MILLIS}, back in {@link #IN_MILLIS}, smooth at both ends.</li>
 * </ul>
 * Plain logic, tested without the game; the renderer keeps one {@link State} per label.
 */
final class LabelFade {
	/** How deep two texts must overlap, in screen pixels, before the farther label starts to go. */
	static final float START_OVERLAP_PIXELS = 2f;
	/** How far apart they must be, in screen pixels, before it comes back. */
	static final float END_APART_PIXELS = 3f;
	/** How long the overlap must last before the label goes, and the room before it comes back. */
	static final long OUT_AFTER_MILLIS = 250;
	static final long BACK_AFTER_MILLIS = 300;
	/** How long the label takes to go, and to come back. */
	static final float OUT_MILLIS = 150f;
	static final float IN_MILLIS = 200f;
	/** A frame longer than this counts as this long, so a stall does not finish a fade at once. */
	private static final long MOST_FRAME_MILLIS = 100;

	private LabelFade() {
	}

	/** One label's fade across frames. */
	static final class State {
		/** Whether the label is meant to be gone: it overlaps a nearer one, past the dead band. */
		boolean hidden;
		/** How long the room has been on the other side of the dead band, in milliseconds. */
		long pending;
		/** How much of the label shows, 0 to 1, before the easing's curve. */
		float shown = 1f;

		/** A label new on the screen shows at once, where it is free. */
		void reset() {
			hidden = false;
			pending = 0;
			shown = 1f;
		}
	}

	/**
	 * Moves a label's fade on by one frame.
	 *
	 * @param room        the room between its text and the nearest text of a nearer label that shows, in screen pixels: below 0 where they
	 *                    overlap (by the lesser of the overlaps across and down), {@link Float#MAX_VALUE} with none
	 * @param frameMillis how long the frame took
	 * @param held        whether the player is up in a jump: nothing starts to go or to come back, what is on its way goes on
	 * @return whether the label is meant to show now, so it keeps later labels off
	 */
	static boolean step(State state, float room, long frameMillis, boolean held) {
		long frame = Math.clamp(frameMillis, 0L, MOST_FRAME_MILLIS);
		boolean past = !held && (state.hidden ? room >= END_APART_PIXELS : room < -START_OVERLAP_PIXELS);
		state.pending = past ? state.pending + frame : 0;
		if (state.pending >= (state.hidden ? BACK_AFTER_MILLIS : OUT_AFTER_MILLIS)) {
			state.hidden = !state.hidden;
			state.pending = 0;
		}
		state.shown = state.hidden ? Math.max(0f, state.shown - frame / OUT_MILLIS) : Math.min(1f, state.shown + frame / IN_MILLIS);
		return !state.hidden;
	}

	/** @return the label's opacity for how much of it shows: smooth at both ends */
	static float opacity(State state) {
		float shown = state.shown;
		return shown * shown * (3f - 2f * shown);
	}
}
