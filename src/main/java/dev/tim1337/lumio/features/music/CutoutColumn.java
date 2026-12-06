package dev.tim1337.lumio.features.music;

import dev.tim1337.lumio.features.music.MusicService.LyricLine;

import java.util.Arrays;
import java.util.List;

/**
 * The stack of rows a Cut-out column is made of: every row of the song measured ahead, and, for the column that stands now, where each row stands in its
 * stack, how the stack moves through the column's room, and when the rows of a line come and go. A row has a place of its own in its stack, under the
 * rows before it; the one exception is a line sung again, also with others between, which has the place of its earlier copy while that still stands in the same
 * stack ({@link CutoutRowStack}): that copy is then sung again where it stands ({@link #inPlace}), and no second one is shown. So no two words that show at the same time ever share a place, however small the room is: a room too small for a line
 * shows its rows one after the other, it never puts them together. Plain logic, tested without the game.
 */
final class CutoutColumn {
	/** The room under the last row of a sung line, in text units: the lines of a page stand a little apart. */
	static final float LINE_SPACE = 12f;
	/** A stack knows the rows of this many lines ahead, so its motion never changes once it is under way. */
	static final int STACK_AHEAD = 3;
	/** A line is looked for among so many lines before it: more than a room ever shows. */
	private static final int REPEAT_REACH = 8;

	/** Measures a line of the song: how tall its rows are and when each starts. */
	interface Measurer {
		CutoutLyrics.Measure measure(LyricLine line, long endMs);
	}

	/**
	 * The rows of the song (each a main word with its small words), measured ahead: per line its first row, per row its height (with the room under a
	 * line's last row), its measured height, when it starts and its line; then its top in the column's stack, which pages and scrolling both move.
	 */
	private List<LyricLine> song;
	private int[] firstRow = new int[0];
	private int rows;
	private float[] rowHeight = new float[0];
	private float[] rowFit = new float[0];
	private long[] rowStart = new long[0];
	private int[] rowLine = new int[0];
	/**
	 * Per row: the row of an earlier line with the same words that it stands in place of, the latest there is, else -1. Such a row takes no room of its own.
	 */
	private int[] rowRepeat = new int[0];
	private float[] stackTop = new float[0];
	/** What the column that stands moves by, or null without one; its room, its first row, and whether it moves once per sung line (Pages) or by row. */
	private CutoutScroll stack;
	private float room;
	private int stackFrom;
	private boolean byLine;
	/** The last line the stack has its rows for, whether it ends there (a long pause), and where its next row goes. */
	private int stackedTo = -1;
	private boolean closed;
	private float bottom;
	/** The tops of the latest lines of a scrolling stack, which bound how many sung lines it keeps. */
	private final CutoutScroll.Kept kept = new CutoutScroll.Kept();

	/** Measures the rows of every line of the song, once per lyrics; a column then starts its stack anew. */
	void plan(List<LyricLine> all, Measurer measurer) {
		if (all == song) {
			return;
		}
		song = all;
		CutoutLyrics.Measure[] measures = new CutoutLyrics.Measure[all.size()];
		int count = 0;
		for (int i = 0; i < all.size(); i++) {
			LyricLine line = all.get(i);
			if (LyricTimes.main(line) && !LyricBreaks.is(line) && !line.adlibOnly()) {
				measures[i] = measurer.measure(line, LyricTimes.lineEnd(all, i));
				count += measures[i].heights().length;
			}
		}
		firstRow = new int[all.size()];
		Arrays.fill(firstRow, -1);
		rows = count;
		rowHeight = new float[count];
		rowFit = new float[count];
		rowStart = new long[count];
		rowLine = new int[count];
		rowRepeat = new int[count];
		stackTop = new float[count];
		int r = 0;
		for (int i = 0; i < all.size(); i++) {
			if (measures[i] == null || measures[i].heights().length == 0) {
				continue;
			}
			firstRow[i] = r;
			float[] heights = measures[i].heights();
			// a line of a moment ago sung again (case, marks and ad-libs aside) has that line's place, unless its own ad-libs need more room under it than
			// was kept there
			int before = -1;
			for (int j = i - 1; j >= 0 && j >= i - REPEAT_REACH && before < 0; j--) {
				boolean same = measures[j] != null && measures[j].heights().length == heights.length && measures[j].words() == measures[i].words()
					&& LyricChorus.sameLine(all.get(i).text(), all.get(j).text());
				before = same && measures[i].under() <= measures[j].under() ? j : -1;
			}
			for (int g = 0; g < heights.length; g++) {
				rowFit[r] = Math.max(1f, heights[g]);
				rowHeight[r] = rowFit[r] + (g == heights.length - 1 ? Math.max(LINE_SPACE, measures[i].under()) : 0f);
				long start = measures[i].starts()[g];
				rowStart[r] = start == Long.MAX_VALUE ? all.get(i).timeMs() : start;
				rowLine[r] = i;
				rowRepeat[r] = before >= 0 ? firstRow[before] + g : -1;
				r++;
			}
		}
		end();
	}

	/** The column that stood has ended: the next line starts a stack of its own. */
	void end() {
		stack = null;
	}

	/** @return what the column moves by, or null without one */
	CutoutScroll stack() {
		return stack;
	}

	/** @return the first row of a line, or -1 */
	int firstRow(int line) {
		return line >= 0 && line < firstRow.length ? firstRow[line] : -1;
	}

	/** @return the row of a line being sung at a time: the last that has started, or its first; or -1 */
	int rowAt(int line, long at) {
		int row = firstRow(line);
		if (row < 0) {
			return -1;
		}
		while (row + 1 < rows && rowLine[row + 1] == line && rowStart[row + 1] <= at) {
			row++;
		}
		return row;
	}

	/** @return how tall a line stands, in text units; 0 for one without rows */
	float tall(int line) {
		float tall = 0f;
		for (int r = firstRow(line); r >= 0 && r < rows && rowLine[r] == line; r++) {
			tall += rowFit[r];
		}
		return tall;
	}

	/**
	 * A column starts with a line.
	 *
	 * @param free    what it moves by: no longer used by lines still going
	 * @param fromRow the first row that shows; the rows before never do
	 * @param room    how tall its room is, in text units
	 * @param byLine  whether it moves once per sung line, as far as that needs (the Pages flow), or row by row (Scroll)
	 */
	void start(CutoutScroll free, int line, int fromRow, float room, boolean byLine) {
		free.clear();
		kept.clear();
		stack = free;
		this.room = room;
		this.byLine = byLine;
		stackedTo = line - 1;
		closed = false;
		bottom = 0f;
		stackFrom = fromRow;
		ahead(line);
	}

	/** @return whether a line goes on in the stack another one stands in: the one that stands now, not ended (at a long pause) before it */
	boolean goesOn(CutoutScroll standing, int line) {
		return standing != null && standing == stack && !(closed && line > stackedTo);
	}

	/** Gives the rows of the line and of a few after it their places in the stack, up to a long pause or the end of the song. */
	void ahead(int index) {
		if (stack == null) {
			return;
		}
		int ends = Math.min(firstRow.length - 1, index + STACK_AHEAD);
		while (!closed && stackedTo < ends) {
			int line = ++stackedTo;
			int first = firstRow[line];
			if (first < 0) {
				continue;
			}
			int from = Math.max(first, stackFrom);
			float lineTop = bottom;
			int end = from;
			while (end + 1 < rows && rowLine[end + 1] == line) {
				end++;
			}
			// a line sung again stands where it stood only while that is in this stack and still in the room (CutoutRowStack)
			bottom = CutoutRowStack.placeLine(stackTop, rowHeight, rowFit, rowRepeat, stackFrom, from, end, bottom, stack.last());
			int last = -1;
			for (int r = from; r <= end; r++) {
				last = rowRepeat[r] >= 0 ? last : r;
			}
			if (last >= 0) {
				// scrolling keeps a few sung lines above the one being sung, however tall its room: the older ones leave over the top
				float least = byLine ? Float.NEGATIVE_INFINITY : kept.add(stackTop[from]);
				boolean byRow = !byLine || stackTop[last] + rowFit[last] - lineTop > room;
				// pages move once per line, as far as it needs; scrolling, and a line taller than the room, row by row
				for (int r = from; byRow && r <= last; r++) {
					if (rowRepeat[r] >= 0) {
						continue;
					}
					if (byLine) {
						stack.addStep(rowStart[r], CutoutScroll.pagePlace(stackTop[r] + rowFit[r], room));
					} else {
						stack.addPlace(rowStart[r], Math.max(stackTop[r] + rowFit[r] - room, least));
					}
				}
				if (!byRow) {
					stack.addStep(rowStart[from], CutoutScroll.pagePlace(stackTop[last] + rowFit[last], room));
				}
			}
			if (LyricTimes.beforeLongGap(song, line, LyricTimes.lineEnd(song, line))) {
				// the column ends at the pause: no line after it is in this stack
				closed = true;
			}
		}
	}

	/**
	 * @param fromRow the first row its column shows: the rows before never do
	 * @param scrolls whether its rows are there as they reach the room (Scroll), or the line comes in whole as it starts, under the lines before (Pages)
	 * @return where a line's rows stand and when they come and go, or null for a line without rows
	 */
	CutoutLyrics.Part part(int line, int fromRow, boolean scrolls) {
		int first = firstRow(line);
		if (first < 0) {
			return null;
		}
		int count = 0;
		while (first + count < rows && rowLine[first + count] == line) {
			count++;
		}
		float[] tops = new float[count];
		float[] fit = new float[count];
		long[] appear = new long[count];
		long[] goneFrom = new long[count];
		long[] goneFor = new long[count];
		for (int g = 0; g < count; g++) {
			int r = first + g;
			fit[g] = rowFit[r];
			goneFor[g] = CutoutStack.OUT_MS;
			goneFrom[g] = Long.MAX_VALUE;
			if (r < fromRow) {
				appear[g] = Long.MAX_VALUE;
			} else {
				tops[g] = stackTop[r];
				appear[g] = scrolls ? Long.MIN_VALUE : rowStart[first] - CutoutStack.IN_MS;
			}
		}
		return new CutoutLyrics.Part(tops, fit, appear, goneFrom, goneFor);
	}

	/**
	 * @return the line that stands in place of this one: the latest with the same words, still in the room as this one starts; -1 where this line has a place
	 *         of its own. Known once the stack has its rows ({@link #ahead})
	 */
	int inPlace(int line) {
		int first = firstRow(line);
		return first >= 0 && rowRepeat[first] >= 0 ? rowLine[rowRepeat[first]] : -1;
	}
}
