package dev.tim1337.lumio.ui;

/**
 * How wide the buttons in a page's header are ({@link dev.tim1337.lumio.config.Feature#headerButtons}): each its text, with an icon before it where it
 * has one. Where they would meet the title, the ones with an icon drop their names together and show the icon alone; the others never shrink. In GUI
 * pixels. Plain logic, tested without the game.
 */
public final class HeaderButtons {
	static final int PAD = 8;
	static final int GAP = 6;
	static final int ICON = 10;
	static final int ICON_GAP = 4;
	/** The room on each side of the thin line between two buttons, instead of the usual gap. */
	static final int DIVIDER_GAP = 8;
	/** How much more room two buttons take with the line between them. */
	static final int DIVIDER_ROOM = 2 * DIVIDER_GAP + 1 - GAP;

	private HeaderButtons() {
	}

	/**
	 * @param texts the widths of the buttons' texts, from the left
	 * @param icons which of them have an icon
	 * @param room  how much there is for all of them, the gaps between them included
	 * @return each button's width
	 */
	public static int[] widths(float[] texts, boolean[] icons, int room) {
		int[] widths = new int[texts.length];
		for (int i = 0; i < texts.length; i++) {
			widths[i] = Math.round(texts[i]) + 2 * PAD + (icons[i] ? ICON + ICON_GAP : 0);
		}
		if (total(widths) > room) {
			for (int i = 0; i < texts.length; i++) {
				if (icons[i]) {
					widths[i] = iconOnly();
				}
			}
		}
		return widths;
	}

	/** @return how wide a button is that shows its icon alone */
	static int iconOnly() {
		return ICON + 2 * PAD;
	}

	/** @return how wide the buttons are together, with the gaps between them */
	public static int total(int[] widths) {
		int total = Math.max(0, widths.length - 1) * GAP;
		for (int width : widths) {
			total += width;
		}
		return total;
	}
}
