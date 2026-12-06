package dev.tim1337.lumio.ui.tooltip;

/**
 * How far a long tooltip is scrolled: within its limits, until it is told that another item's starts. Plain numbers, so it is unit tested.
 */
public final class TooltipScroll {
	/** How far one notch of the wheel goes, in tooltip pixels, and how much further with Shift. */
	static final int STEP = 12;
	static final int SHIFT_FACTOR = 4;

	/**
	 * Where the player scrolled to, with the parts of a pixel that the small turns of a touchpad add up from. It stays when the tooltip gets shorter, so a line
	 * that is gone for a moment does not move what is read: only {@link #offset} is kept within the limits.
	 */
	private double wanted;
	private int most;

	/** Tells it how much of the tooltip there is and how much of that fits, as it is drawn now. */
	public void show(int contentHeight, int visibleHeight) {
		most = Math.max(0, contentHeight - visibleHeight);
	}

	/** Another item's tooltip: it starts at the top. */
	public void clear() {
		wanted = 0;
		most = 0;
	}

	/** Moves by notches of the wheel, or parts of one; up is positive, as the game has them. */
	public void wheel(double notches, boolean fast) {
		double from = Math.min(wanted, most);
		wanted = Math.clamp(from - notches * STEP * (fast ? SHIFT_FACTOR : 1), 0.0, most);
	}

	public int offset() {
		return (int) Math.min(Math.round(wanted), most);
	}

	/** @return whether there is anything to scroll */
	public boolean canScroll() {
		return most > 0;
	}

	/** @return whether more lies below what is shown */
	public boolean moreBelow() {
		return offset() < most;
	}

	/** @return how far it is scrolled, from 0 to 1 */
	public float share() {
		return most == 0 ? 0f : (float) offset() / most;
	}
}
