package dev.tim1337.lumio.features.music;

/**
 * Where the rows of one sung line go in a Cut-out column's stack. A line sung again stands in the earlier copy's place (the copy itself is sung again)
 * instead of under it, but only while that copy stands in this same stack, still wholly in the room, and each new row fits where its
 * old row stood; otherwise it is stacked as a new line, under the lines before. So no row (and no word) ever lands where the room no longer
 * shows: it was the cause of words missing in a small room, where the earlier copy had already scrolled out over the top and the repeat was put
 * there. Nor does one ever take its place from another stack: where a column starts anew with the repeated line, the copy's tops are those of the
 * column before, or were never set, which put every row of the line on the top one, over each other, and the next line over them.
 * Plain logic, tested without the game.
 */
final class CutoutRowStack {
	private CutoutRowStack() {
	}

	/**
	 * Places the rows {@code from} to {@code last} of a line.
	 *
	 * @param tops      every row's top in the stack; this line's are set
	 * @param heights   every row's height with the room under it
	 * @param fits      every row's own height
	 * @param repeatOf  per row, the row of the earlier copy it may stand in, or -1; this line's are cleared where it can not
	 * @param first     the first row that stands in this stack: a copy before it belongs to another one
	 * @param bottom    where the stack ends before this line
	 * @param roomTop   where the room's top lies in the stack as this line starts: what stands above it has left
	 * @return where the stack ends after this line
	 */
	static float placeLine(float[] tops, float[] heights, float[] fits, int[] repeatOf, int first, int from, int last, float bottom, float roomTop) {
		if (from <= last && repeatOf[from] >= 0 && !fitsInPlace(tops, fits, repeatOf, first, from, last, roomTop)) {
			for (int r = from; r <= last; r++) {
				repeatOf[r] = -1;
			}
		}
		float end = bottom;
		for (int r = from; r <= last; r++) {
			if (repeatOf[r] >= 0) {
				// sung again, where it stood: the stack does not move for it
				tops[r] = tops[repeatOf[r]];
				continue;
			}
			tops[r] = end;
			end += heights[r];
		}
		return end;
	}

	/** @return whether a repeat can stand in its earlier copy's place: that copy in this stack, still wholly in the room, and every new row no taller than its old one */
	static boolean fitsInPlace(float[] tops, float[] fits, int[] repeatOf, int first, int from, int last, float roomTop) {
		for (int r = from; r <= last; r++) {
			int old = repeatOf[r];
			if (old < first || fits[r] > fits[old] + 0.5f || tops[old] < roomTop - 0.5f) {
				return false;
			}
		}
		return true;
	}
}
