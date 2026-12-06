package dev.tim1337.lumio.ui.controls;

/**
 * The column a slider keeps for its value, right of the track (rule of 2026-12-01): as wide as the widest value the slider can show in the menu's
 * font, plus a gap, so the track with the knob at its end never runs under the value and keeps its length while the value changes. Plain logic,
 * tested without the game.
 */
public final class SliderValueColumn {
	/** The least room the value gets, as before the column followed the values: a slider with short values keeps its track. */
	public static final int LEAST_WIDTH = 34;
	/** The room between the knob at the track's end and the widest value. */
	public static final int GAP = 8;

	private SliderValueColumn() {
	}

	/** @return the width of the value's column, for the widest text the slider can show, in GUI pixels */
	public static int width(int widestText) {
		return Math.max(LEAST_WIDTH, widestText + GAP);
	}

	/**
	 * @return the text with every digit replaced by one digit: with the widest digit of a font, as wide as any value of the same shape can be there
	 *         ("344 ms" is wider than "500 ms" where 4 is wider than 5 and 0)
	 */
	public static String withDigit(String text, char digit) {
		char[] chars = text.toCharArray();
		for (int i = 0; i < chars.length; i++) {
			if (chars[i] >= '0' && chars[i] <= '9') {
				chars[i] = digit;
			}
		}
		return new String(chars);
	}

	/**
	 * @return the track's length in a slider of this width: what is left of the value's column and of the knob's radius at both ends (the knob is
	 *         centered on the track's ends), never below 0
	 */
	public static int trackLength(int sliderWidth, int column, int knobRadius) {
		return Math.max(0, sliderWidth - column - knobRadius * 2);
	}
}
