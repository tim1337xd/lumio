package dev.tim1337.lumio.render;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * The arrays of the {@link AreaList}s, kept from frame to frame: the game makes its layer lists anew every frame, and their bounds and cells would
 * otherwise be new garbage each time. The arrays of every list made since the game last reset its GUI render state go back here at the next reset
 * ({@link #recycle}), after which those lists are stale: they no longer read or write their arrays and leave every answer to the game's own loop.
 * So a list that outlives its frame (another render state, something holding on to it) is never wrong, only slower.
 * <p>
 * Only the thread that resets the render state (the render thread) borrows from here, from its first reset on; lists made before that or on any
 * other thread own their arrays, as do lists past {@link #MOST_LENT} in one frame, so nothing piles up if no reset comes.
 */
public final class AreaPool {
	/** The stamp of lists that own their arrays: never stale. */
	static final int OWN = -1;
	/** Area arrays come in sizes of 16 ints times a power of two; at most this many sizes, and this many arrays of each, are kept. */
	private static final int SIZES = 16;
	private static final int MOST_KEPT = 512;
	/** At most this many lists borrow between two resets. */
	private static final int MOST_LENT = 16384;

	private static Thread owner;
	private static int stamp;
	private static final ArrayList<AreaList<?>> LENT = new ArrayList<>();
	private static final int[][][] FREE_AREAS = new int[SIZES][][];
	private static final int[] FREE_AREA_COUNT = new int[SIZES];
	private static long[][] freeCells = new long[16][];
	private static int freeCellCount;

	private AreaPool() {
	}

	/** @return the stamp of a list made now: the current one on the render thread (and the list is noted for {@link #recycle}), else {@link #OWN} */
	static int lend(AreaList<?> list) {
		if (Thread.currentThread() != owner || LENT.size() >= MOST_LENT) {
			return OWN;
		}
		LENT.add(list);
		return stamp;
	}

	/** @return whether a list with this stamp may still use its arrays */
	static boolean current(int listStamp) {
		return listStamp == stamp || listStamp == OWN;
	}

	/** @return an array for at least {@code ints} areas' ints, a power of two times 16; its contents are left over and must be written before read */
	static int[] areas(int listStamp, int ints) {
		int size = sizeOf(ints);
		if (listStamp != OWN && size < SIZES && FREE_AREA_COUNT[size] > 0) {
			int[] found = FREE_AREAS[size][--FREE_AREA_COUNT[size]];
			FREE_AREAS[size][FREE_AREA_COUNT[size]] = null;
			return found;
		}
		return new int[16 << size];
	}

	/** Takes back an area array a list of the current frame no longer uses (it grew). */
	static void giveBack(int listStamp, int[] areas) {
		if (listStamp != OWN && listStamp == stamp) {
			keep(areas);
		}
	}

	/** @return an empty grid of cells */
	static long[] cells(int listStamp, int rows) {
		if (listStamp != OWN && freeCellCount > 0) {
			long[] found = freeCells[--freeCellCount];
			freeCells[freeCellCount] = null;
			Arrays.fill(found, 0L);
			return found;
		}
		return new long[rows];
	}

	/**
	 * The game reset its GUI render state: every list made since the last reset is stale, and its arrays are free again. The first reset names the render thread; a reset
	 * on another thread leaves everything as it is.
	 */
	public static void recycle() {
		Thread thread = Thread.currentThread();
		if (owner == null) {
			owner = thread;
		}
		if (thread != owner) {
			return;
		}
		stamp++;
		if (stamp == OWN) {
			stamp = 0;
		}
		for (int i = 0, n = LENT.size(); i < n; i++) {
			AreaList<?> list = LENT.get(i);
			int[] areas = list.lentAreas();
			if (areas != null) {
				keep(areas);
			}
			long[] cells = list.lentCells();
			if (cells != null && freeCellCount < MOST_KEPT) {
				if (freeCellCount == freeCells.length) {
					freeCells = Arrays.copyOf(freeCells, freeCells.length * 2);
				}
				freeCells[freeCellCount++] = cells;
			}
		}
		LENT.clear();
	}

	private static void keep(int[] areas) {
		int size = sizeOf(areas.length);
		if (size >= SIZES || (16 << size) != areas.length || FREE_AREA_COUNT[size] >= MOST_KEPT) {
			return;
		}
		int[][] free = FREE_AREAS[size];
		if (free == null) {
			free = FREE_AREAS[size] = new int[16][];
		} else if (FREE_AREA_COUNT[size] == free.length) {
			free = FREE_AREAS[size] = Arrays.copyOf(free, free.length * 2);
		}
		free[FREE_AREA_COUNT[size]++] = areas;
	}

	/** @return the size class holding at least this many ints: 0 for 16, 1 for 32, ... */
	private static int sizeOf(int ints) {
		return ints <= 16 ? 0 : 32 - Integer.numberOfLeadingZeros(ints - 1) - 4;
	}
}
