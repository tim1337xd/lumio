package dev.tim1337.lumio.render;

/**
 * Which HUD panes a window over them hides completely, so their glass and glow need not be drawn: a pane is hidden only when no pixel of it, its
 * shadow or its glow can be seen. A window hides a pane when, in one piece and drawn after it, it is solid all over the pane: its inside, away from
 * its rounded corners and its soft edge, fully there (not fading), and made only of what is behind the frame's split and its own colors, never of
 * what was drawn before it. Glass is solid that way too: it shows the picture taken at the split, not what lies under it, so a HUD pane drawn
 * after the split is never seen through it. A HUD pane drawn before the split is part of that picture, so no window hides it. A partly covered
 * pane, one behind a window that fades, or behind two windows that only cover it together, is drawn as before. Plain numbers, so it is unit tested.
 * <p>
 * All values are in framebuffer pixels from the bottom left of the screen. Render thread only; filled while a frame is put together, asked while
 * it is drawn.
 */
final class PaneCover {
	/** The number of a pane that is never hidden. */
	static final int NONE = -1;
	/** How many HUD panes and windows a frame keeps; more are drawn as before. */
	static final int MOST_PANES = 64;
	static final int MOST_WINDOWS = 16;
	/** How far in from a window's edge it is solid: the shader smooths its edge over the pixel at it. */
	static final float SOFT_EDGE = 1.5f;

	private final float[] panes = new float[MOST_PANES * 4];
	private int paneCount;
	/** Left, bottom, right, top and corner radius of each window, and how many panes were there before it (those it can hide). */
	private final float[] windows = new float[MOST_WINDOWS * 5];
	private final int[] panesBefore = new int[MOST_WINDOWS];
	private int windowCount;
	private float screenWidth;
	private float screenHeight;

	/** Starts a frame on a screen of this size. */
	void clear(float width, float height) {
		paneCount = 0;
		windowCount = 0;
		screenWidth = width;
		screenHeight = height;
	}

	/** @return how many HUD panes the frame has noted so far */
	int panes() {
		return paneCount;
	}

	/** Forgets the HUD panes noted after the first {@code panes}, as long as no window came yet: the HUD is run again in this frame. */
	void rewind(int panes) {
		if (windowCount == 0) {
			paneCount = Math.min(paneCount, panes);
		}
	}

	/**
	 * Notes a HUD pane.
	 *
	 * @param afterSplit whether it is drawn after the frame's split, so that no glass samples it
	 * @return its number for {@link #hidden}, or {@link #NONE} when nothing can hide it
	 */
	int pane(float left, float bottom, float right, float top, boolean afterSplit) {
		if (!afterSplit || paneCount >= MOST_PANES) {
			return NONE;
		}
		int at = paneCount * 4;
		// what lies beyond the screen is never seen
		panes[at] = Math.max(left, 0f);
		panes[at + 1] = Math.max(bottom, 0f);
		panes[at + 2] = Math.min(right, screenWidth);
		panes[at + 3] = Math.min(top, screenHeight);
		return paneCount++;
	}

	/**
	 * Notes a window that may hide the HUD panes noted before it.
	 *
	 * @param fade   how much of it there is: only a window that is fully there hides anything
	 * @param radius its corner radius
	 */
	void window(float left, float bottom, float right, float top, float radius, float fade) {
		if (fade < 1f || windowCount >= MOST_WINDOWS || paneCount == 0) {
			return;
		}
		int at = windowCount * 5;
		// solid from a little inside its edge, but where the edge lies on or beyond the screen's, up to the screen's edge
		windows[at] = left <= 0f ? 0f : left + SOFT_EDGE;
		windows[at + 1] = bottom <= 0f ? 0f : bottom + SOFT_EDGE;
		windows[at + 2] = right >= screenWidth ? screenWidth : right - SOFT_EDGE;
		windows[at + 3] = top >= screenHeight ? screenHeight : top - SOFT_EDGE;
		windows[at + 4] = Math.max(radius, 0f);
		panesBefore[windowCount++] = paneCount;
	}

	/** @return whether one window drawn after the pane is solid all over it */
	boolean hidden(int pane) {
		if (pane < 0 || pane >= paneCount) {
			return false;
		}
		int p = pane * 4;
		float left = panes[p];
		float bottom = panes[p + 1];
		float right = panes[p + 2];
		float top = panes[p + 3];
		if (right <= left || top <= bottom) {
			return true; // nothing of it is on the screen
		}
		for (int w = 0; w < windowCount; w++) {
			if (pane < panesBefore[w] && solidOver(w * 5, left, bottom, right, top)) {
				return true;
			}
		}
		return false;
	}

	/** Whether the window is solid over the whole rectangle: inside its solid part, and clear of the four rounded corners. */
	private boolean solidOver(int at, float left, float bottom, float right, float top) {
		float wl = windows[at];
		float wb = windows[at + 1];
		float wr = windows[at + 2];
		float wt = windows[at + 3];
		if (left < wl || bottom < wb || right > wr || top > wt) {
			return false;
		}
		// a rounded corner leaves its square open, as far as the soft edge reaches into it
		float corner = windows[at + 4] + SOFT_EDGE;
		if (corner <= SOFT_EDGE) {
			return true;
		}
		boolean nearLeft = left < wl + corner;
		boolean nearRight = right > wr - corner;
		boolean nearBottom = bottom < wb + corner;
		boolean nearTop = top > wt - corner;
		return !(nearLeft && nearBottom || nearLeft && nearTop || nearRight && nearBottom || nearRight && nearTop);
	}
}
