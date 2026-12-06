package dev.tim1337.lumio.hud;

/**
 * How much room a screen has for the HUD, by its size in GUI pixels: the same monitor is large at GUI scale 2 and small at 4. Default places are made
 * for 960x540, 640x360 and 480x270, which is Full HD at GUI scale 2, 3 and 4.
 */
public enum ScreenRoom {
	LARGE, MEDIUM, SMALL;

	private static final int MEDIUM_WIDTH = 740;
	private static final int MEDIUM_HEIGHT = 420;
	private static final int SMALL_WIDTH = 540;
	private static final int SMALL_HEIGHT = 300;

	/** @return the room of a screen of a size in GUI pixels */
	public static ScreenRoom of(int width, int height) {
		if (width <= SMALL_WIDTH || height <= SMALL_HEIGHT) {
			return SMALL;
		}
		return width <= MEDIUM_WIDTH || height <= MEDIUM_HEIGHT ? MEDIUM : LARGE;
	}
}
