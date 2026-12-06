package dev.tim1337.lumio.ui.controls;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The labels of Home's status tiles stay inside their tile. The widths are those measured in the game at 1920x1080, GUI scale 2. */
class HomeTileLabelTest {
	/** A tile with settings open beside Home. */
	private static final int NARROW_TILE = 73;
	/** "Config in use" in the Minecraft font and in Lumio's own. */
	private static final float WIDE_FONT = 65f;
	private static final float OWN_FONT = 53f;

	@Test
	void aLabelTooWideForItsTileIsShortened() {
		assertTrue(HomeTileLabel.LEFT + WIDE_FONT > NARROW_TILE, "the whole label reaches over the tile's edge");
		assertEquals("Config", HomeTileLabel.CONFIG.shown(WIDE_FONT, NARROW_TILE));
	}

	@Test
	void aLabelThatFitsStaysWhole() {
		assertEquals("Config in use", HomeTileLabel.CONFIG.shown(OWN_FONT, NARROW_TILE));
		assertEquals("Config in use", HomeTileLabel.CONFIG.shown(HomeTileLabel.room(NARROW_TILE), NARROW_TILE));
	}

	@Test
	void everyShorterFormIsNoLonger() {
		for (HomeTileLabel label : HomeTileLabel.values()) {
			assertTrue(label.shorter.length() <= label.whole.length(), label.whole);
		}
	}
}
