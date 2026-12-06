package dev.tim1337.lumio.ui.controls;

/**
 * The labels of the status tiles on the home page, each with a shorter form for a tile too narrow for the whole one, as with settings open beside
 * the page in the wide Minecraft font: shortened, never over the tile's edge.
 */
enum HomeTileLabel {
	FEATURES("Features on", "Features"),
	CONFIG("Config in use", "Config"),
	THEME("Theme", "Theme"),
	FRAME_RATE("Frame rate", "FPS");

	/** Where a label starts in its tile, and the room it keeps to the tile's right edge: half of it, so a label stays whole as long as it can. */
	static final int LEFT = 10;
	static final int RIGHT = 5;

	final String whole;
	final String shorter;

	HomeTileLabel(String whole, String shorter) {
		this.whole = whole;
		this.shorter = shorter;
	}

	/** @return the room a label has in a tile */
	static int room(int tileWidth) {
		return tileWidth - LEFT - RIGHT;
	}

	/** @return the whole label where it fits its tile, else the shorter one */
	String shown(float wholeWidth, int tileWidth) {
		return wholeWidth <= room(tileWidth) ? whole : shorter;
	}
}
