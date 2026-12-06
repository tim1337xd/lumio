package dev.tim1337.lumio.render;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.ScreenArea;

import java.util.ArrayList;
import java.util.List;

/**
 * A list of the game's GUI render state (one layer's elements, items, texts or pictures) that also keeps the bounds of what is added to it in a
 * flat array, so the game's search for the layer a new element goes on asks "does anything here overlap these bounds?" without walking the list
 * and asking every element for its bounds. A Plain HUD adds many elements on many layers each frame (every outlined text and icon), and that
 * search was a third of the render thread's time.
 * <p>
 * A layer with several areas also marks the coarse cells of the screen they touch, so a question about a place where nothing of the layer lies is
 * answered without looking at the areas at all.
 * <p>
 * The answer is always the one the game's own loop gives: only bounds noted by {@link #add} are kept, and any other change of the list (a sort,
 * a removal, a replaced element, a view) makes {@link #exact()} false, after which the game's own loop answers.
 */
public final class AreaList<E> extends ArrayList<E> {
	private static final int FIRST_AREAS = 4;
	/** Per area with bounds: left, top, right and bottom. */
	private static final int INTS = 4;
	/** The cells: 64 columns (the bits of a long) by 64 rows of 16 GUI pixels; what lies outside counts to the cells at the edge. */
	private static final int CELL_SHIFT = 4;
	private static final int CELLS = 64;
	/** From this many areas a layer marks its cells: below, looking at the areas is as quick. */
	private static final int CELLS_FROM = 6;

	/** When this list was made, as {@link AreaPool} counts the frames; its arrays are borrowed from there and given back at the next reset. */
	private final int stamp = AreaPool.lend(this);
	/** Null until the first area. */
	private int[] areas;
	private int count;
	/** Everything noted lies inside this; an area outside it overlaps nothing here. */
	private int left = Integer.MAX_VALUE;
	private int top = Integer.MAX_VALUE;
	private int right = Integer.MIN_VALUE;
	private int bottom = Integer.MIN_VALUE;
	/** Per row of cells, a bit per column that some area touches; null until {@link #CELLS_FROM} areas. */
	private long[] cells;
	/** An area with a negative width or height: its cells cannot be told, so they are not used. */
	private boolean reversed;
	/** The list's change count after the last add noted; any other change moves the count past it. */
	private int notedChanges;
	private boolean changedElsewhere;

	@Override
	public boolean add(E element) {
		boolean noted = exact();
		boolean added = super.add(element);
		if (noted) {
			if (element instanceof ScreenArea area) {
				note(area.bounds());
			} else {
				changedElsewhere = true;
			}
			notedChanges = modCount;
		}
		return added;
	}

	@Override
	public E set(int index, E element) {
		E before = super.set(index, element);
		if (before != element) {
			changedElsewhere = true;
		}
		return before;
	}

	@Override
	public List<E> subList(int fromIndex, int toIndex) {
		// a view writes into the list without passing through it
		changedElsewhere = true;
		return super.subList(fromIndex, toIndex);
	}

	/** @return whether the bounds kept are exactly those of the list's elements, so {@link #intersects} may answer for it */
	public boolean exact() {
		return !changedElsewhere && modCount == notedChanges && AreaPool.current(stamp);
	}

	/**
	 * The same question as the game's {@code GuiRenderState.hasIntersection} asks of every element: {@code element.bounds().intersects(bounds)}.
	 *
	 * @return whether an element's bounds overlap the given ones; only while {@link #exact()}
	 */
	public boolean intersects(ScreenRectangle bounds) {
		int otherLeft = bounds.left();
		int otherTop = bounds.top();
		int otherRight = bounds.right();
		int otherBottom = bounds.bottom();
		if (count == 0 || left >= otherRight || right <= otherLeft || top >= otherBottom || bottom <= otherTop) {
			return false;
		}
		if (cells != null && !reversed && otherLeft <= otherRight && otherTop <= otherBottom && !touchesMarkedCell(otherLeft, otherTop, otherRight, otherBottom)) {
			return false;
		}
		int[] kept = areas;
		for (int i = 0, end = count * INTS; i < end; i += INTS) {
			if (kept[i] < otherRight && kept[i + 2] > otherLeft && kept[i + 1] < otherBottom && kept[i + 3] > otherTop) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Two areas that overlap as the game counts it (left before the other's right and right past the other's left, the same down) share a point of
	 * their closed bounds, when neither is reversed; that point's cell is marked by one and looked at by the other.
	 */
	private boolean touchesMarkedCell(int areaLeft, int areaTop, int areaRight, int areaBottom) {
		long columns = columns(areaLeft, areaRight);
		for (int row = cell(areaTop), last = cell(areaBottom); row <= last; row++) {
			if ((cells[row] & columns) != 0L) {
				return true;
			}
		}
		return false;
	}

	private void note(ScreenRectangle bounds) {
		// the game's loop skips an element without bounds
		if (bounds == null) {
			return;
		}
		if (areas == null) {
			areas = AreaPool.areas(stamp, FIRST_AREAS * INTS);
		} else if (count * INTS == areas.length) {
			int[] grown = AreaPool.areas(stamp, areas.length * 2);
			System.arraycopy(areas, 0, grown, 0, areas.length);
			AreaPool.giveBack(stamp, areas);
			areas = grown;
		}
		int at = count++ * INTS;
		int areaLeft = bounds.left();
		int areaTop = bounds.top();
		int areaRight = bounds.right();
		int areaBottom = bounds.bottom();
		areas[at] = areaLeft;
		areas[at + 1] = areaTop;
		areas[at + 2] = areaRight;
		areas[at + 3] = areaBottom;
		left = Math.min(left, areaLeft);
		top = Math.min(top, areaTop);
		right = Math.max(right, areaRight);
		bottom = Math.max(bottom, areaBottom);
		if (areaRight < areaLeft || areaBottom < areaTop) {
			reversed = true;
		} else if (reversed) {
			return;
		} else if (cells != null) {
			mark(at);
		} else if (count == CELLS_FROM) {
			cells = AreaPool.cells(stamp, CELLS);
			for (int i = 0; i < count * INTS; i += INTS) {
				mark(i);
			}
		}
	}

	/** @return the area array this list borrowed, for {@link AreaPool#recycle} */
	int[] lentAreas() {
		return areas;
	}

	/** @return the cells this list borrowed, for {@link AreaPool#recycle} */
	long[] lentCells() {
		return cells;
	}

	private void mark(int at) {
		long columns = columns(areas[at], areas[at + 2]);
		for (int row = cell(areas[at + 1]), last = cell(areas[at + 3]); row <= last; row++) {
			cells[row] |= columns;
		}
	}

	/** @return the bits of the columns from the one holding {@code from} to the one holding {@code to}, both included */
	private static long columns(int from, int to) {
		int first = cell(from);
		int last = cell(to);
		long upToLast = last == CELLS - 1 ? -1L : (1L << (last + 1)) - 1L;
		return upToLast & -(1L << first);
	}

	/** @return the cell a coordinate lies in, those outside counted to the nearest edge */
	private static int cell(int coordinate) {
		return Math.clamp(Math.floorDiv(coordinate, 1 << CELL_SHIFT), 0, CELLS - 1);
	}
}
