package dev.tim1337.lumio.features.visual.screen.chat;

import dev.tim1337.lumio.api.experimental.util.ChatClicks;

/**
 * A click in the open chat that nothing took (no line, link, button, tab, scroll bar, suggestion or the input): if it lies in the open chat's box as
 * drawn, the add-ons hear it ({@link ChatClicks}). The box is the panel of the chat look, or the game's own chat lines while the look is off. What
 * none of them takes, wherever it lies, the add-ons' listeners for the whole screen hear last.
 */
public final class ChatEmptyClick {
	/** The game's chat lines end this far above the screen's bottom (its input band lies below them). */
	static final int GAME_LINES_ABOVE_BOTTOM = 40;
	/** The game draws its lines' background this far past the text on each side, in the chat's own pixels. */
	static final int GAME_PADDING = 4;
	/** The game's input band: this far from the screen's sides and bottom, and this tall. */
	static final int GAME_INPUT_EDGE = 2;
	static final int GAME_INPUT_HEIGHT = 12;

	private ChatEmptyClick() {
	}

	/**
	 * @param taken whether the chat already used the click (a link, a line's button, a tab, the input): then no add-on hears it
	 * @param box   the open chat's box (x, y, width, height in GUI pixels), or null when there is none
	 * @return whether an add-on took the click; only asked for a click nothing took, inside the box
	 */
	public static boolean offer(boolean taken, int[] box, double x, double y, int button) {
		return !taken && box != null && inBox(box, x, y) && ChatClicks.emptyClick(x, y, button);
	}

	/**
	 * The last one asked, for a click anywhere on the screen.
	 *
	 * @param used whether the click did something: the chat, or a listener of the chat's box took it, it was on the input or the suggestions as drawn,
	 *             or it closed something of the chat's
	 * @return whether an add-on took the click; only asked for one that did nothing else
	 */
	public static boolean offerAnywhere(boolean used, double x, double y, int button) {
		return !used && ChatClicks.anywhereClick(x, y, button);
	}

	/** @return whether a point lies in a box (x, y, width, height) */
	public static boolean inBox(int[] box, double x, double y) {
		return x >= box[0] && x < box[0] + box[2] && y >= box[1] && y < box[1] + box[3];
	}

	/**
	 * @param width  the chat's width and height in its own pixels, before its scale
	 * @return the game's own open chat lines on the screen (x, y, width, height), from the screen's left
	 */
	public static int[] gameBox(int screenHeight, int width, int height, double scale) {
		int bottom = screenHeight - GAME_LINES_ABOVE_BOTTOM;
		int tall = (int) Math.ceil(height * scale);
		return new int[]{0, bottom - tall, (int) Math.ceil((width + 2 * GAME_PADDING) * scale), tall};
	}

	/** @return the band the game draws its input on (x, y, width, height) */
	public static int[] gameInput(int screenWidth, int screenHeight) {
		return new int[]{GAME_INPUT_EDGE, screenHeight - GAME_INPUT_EDGE - GAME_INPUT_HEIGHT, screenWidth - 2 * GAME_INPUT_EDGE, GAME_INPUT_HEIGHT};
	}
}
