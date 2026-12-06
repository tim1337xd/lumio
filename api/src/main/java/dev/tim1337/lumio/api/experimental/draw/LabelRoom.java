package dev.tim1337.lumio.api.experimental.draw;

import java.util.Arrays;

/**
 * Keeps the texts of world labels from lying over each other on the screen. The labels are placed in order, the one that matters most first (the
 * marker the line points to, then a thing seen before a guess, then the nearer before the farther, see {@link #order}); a text whose drawn
 * rectangle would really touch one placed before (closer than {@link #MARGIN_PIXELS} screen pixels) shows nothing until they are apart. The
 * rectangles are the ones really drawn: the glyphs at the label's size on the screen, its second line included, not the padded box a label is
 * laid out in. A label given a key keeps its state across frames: once hidden it comes back only when clear by {@link #SETTLE_PIXELS} more than
 * the margin, and once shown it goes only when closer by as much less, so a label at the edge never flickers. Plain logic, tested without the
 * game. Add-ons that draw labels of their own (the dungeon waypoints) place theirs with it; Lumio's waypoints use its {@link #order},
 * {@link #room} and {@link #hold}, and fade a farther label where it overlaps a nearer one instead (2026-12-05).
 */
public final class LabelRoom {
	/** How close two texts may come before the later one gives way, in screen pixels. */
	public static final float MARGIN_PIXELS = 3f;
	/** The band around the margin that keeps a label's state: it changes only when the room is this much past the margin, in screen pixels. */
	public static final float SETTLE_PIXELS = 2f;

	/** How much of a label shows. */
	public enum Fit {
		/** All of its text. */
		WHOLE,
		/** None of its text: it would touch another. */
		NONE
	}

	private final float[] boxes;
	private int count;
	/** One screen pixel in the units of the boxes (GUI pixels): 1 / the GUI scale. */
	private float pixel = 1f;
	/** The keyed labels' fits of the frame before and of this one, swapped at {@link #clear}. */
	private Object[] lastKeys;
	private Fit[] lastFits;
	private int lastCount;
	private Object[] keys;
	private Fit[] fits;
	private int keyCount;

	public LabelRoom(int most) {
		boxes = new float[most * 4];
		lastKeys = new Object[most];
		lastFits = new Fit[most];
		keys = new Object[most];
		fits = new Fit[most];
	}

	/** Starts a new frame with boxes in screen pixels: no label is placed. */
	public void clear() {
		clear(1.0);
	}

	/**
	 * Starts a new frame: no label is placed, and what each keyed label showed in the frame before is kept for its settling.
	 *
	 * @param guiScale screen pixels per unit of the boxes (the game's GUI scale for boxes in GUI pixels), so the margins are screen pixels
	 */
	public void clear(double guiScale) {
		count = 0;
		pixel = (float) (1.0 / Math.max(0.25, guiScale));
		Object[] swapKeys = lastKeys;
		Fit[] swapFits = lastFits;
		lastKeys = keys;
		lastFits = fits;
		lastCount = keyCount;
		keys = swapKeys;
		fits = swapFits;
		Arrays.fill(keys, 0, keyCount, null);
		keyCount = 0;
	}

	/**
	 * Places a label's text if it is free (the rule without a key: no settling across frames).
	 *
	 * @return whether it was free and is placed now; false when it would touch a label placed before
	 */
	public boolean take(float left, float top, float right, float bottom) {
		return place(null, false, left, top, right, bottom) == Fit.WHOLE;
	}

	/** @return whether a box is free: it would not come closer than the margin to any box placed or held before */
	public boolean free(float left, float top, float right, float bottom) {
		return room(left, top, right, bottom) >= MARGIN_PIXELS * pixel;
	}

	/**
	 * Places a label's text, all of it or none.
	 *
	 * @param key    what the label belongs to, the same object every frame (its point), for its settling; null for none
	 * @param always whether it keeps its text whatever lies there (the marker the line points to, placed first)
	 * @param left   the drawn text's rectangle on the screen, in the units of {@link #clear(double)}, and top, right and bottom likewise
	 * @return {@link Fit#WHOLE} when placed, else {@link Fit#NONE}
	 */
	public Fit place(Object key, boolean always, float left, float top, float right, float bottom) {
		Fit before = before(key);
		Fit fit;
		if (always || room(left, top, right, bottom) >= needed(before)) {
			fit = Fit.WHOLE;
			hold(left, top, right, bottom);
		} else {
			fit = Fit.NONE;
		}
		remember(key, fit);
		return fit;
	}

	/**
	 * @param before what the label showed in the frame before, null for none (no key, or new on the screen)
	 * @return how much room the text needs to show, in the units of the boxes: the margin for a label without history; a little less where it
	 *     showed (it stays until the texts come really close), a little more where it did not (it comes back only when clear)
	 */
	private float needed(Fit before) {
		if (before == null) {
			return MARGIN_PIXELS * pixel;
		}
		return (MARGIN_PIXELS + (before == Fit.WHOLE ? -SETTLE_PIXELS : SETTLE_PIXELS)) * pixel;
	}

	/** @return what a keyed label showed in the frame before, or null for none */
	private Fit before(Object key) {
		if (key == null) {
			return null;
		}
		for (int i = 0; i < lastCount; i++) {
			if (lastKeys[i] == key) {
				return lastFits[i];
			}
		}
		return null;
	}

	private void remember(Object key, Fit fit) {
		if (key != null && keyCount < keys.length) {
			keys[keyCount] = key;
			fits[keyCount++] = fit;
		}
	}

	/**
	 * @return the room between a box and the nearest one placed or held before, in the units of the boxes: the larger of the gaps across and
	 *     down, below zero where they overlap; {@link Float#MAX_VALUE} with none placed
	 */
	public float room(float left, float top, float right, float bottom) {
		float least = Float.MAX_VALUE;
		for (int i = 0; i < count; i++) {
			int at = i * 4;
			float across = Math.max(boxes[at] - right, left - boxes[at + 2]);
			float down = Math.max(boxes[at + 1] - bottom, top - boxes[at + 3]);
			least = Math.min(least, Math.max(across, down));
		}
		return least;
	}

	/**
	 * Holds a part of the screen whether or not it is free, such as a nearer marker's own box: a label placed after it that would come too close
	 * shows less. Nothing is held once the room is full.
	 */
	public void hold(float left, float top, float right, float bottom) {
		if (count * 4 < boxes.length) {
			int at = count++ * 4;
			boxes[at] = left;
			boxes[at + 1] = top;
			boxes[at + 2] = right;
			boxes[at + 3] = bottom;
		}
	}

	/**
	 * @return the order labels are placed in: below zero when the first comes first. The marker the line points to first (a route's next point, an
	 *     add-on's current target), then a thing seen (a solid marker: a found burrow, a seen corpse) before a lesser one (a guess: flat, dim or
	 *     faint), then the nearer one
	 */
	public static int order(boolean firstA, boolean lesserA, double distanceA, boolean firstB, boolean lesserB, double distanceB) {
		return order(false, firstA, lesserA, distanceA, false, firstB, lesserB, distanceB);
	}

	/**
	 * @return the order as {@link #order(boolean, boolean, double, boolean, boolean, double)}, with a label above all others first: a place another
	 *     player posted (a shared rare mob, 2026-12-02), before the marker the line points to; of two such, the nearer
	 */
	public static int order(boolean aboveA, boolean firstA, boolean lesserA, double distanceA, boolean aboveB, boolean firstB, boolean lesserB,
		double distanceB) {
		if (aboveA != aboveB) {
			return aboveA ? -1 : 1;
		}
		if (aboveA) {
			return Double.compare(distanceA, distanceB);
		}
		if (firstA != firstB) {
			return firstA ? -1 : 1;
		}
		if (lesserA != lesserB) {
			return lesserA ? 1 : -1;
		}
		return Double.compare(distanceA, distanceB);
	}
}
