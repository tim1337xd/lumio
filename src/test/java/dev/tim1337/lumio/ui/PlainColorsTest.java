package dev.tim1337.lumio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.api.experimental.draw.SystemColors;

import org.junit.jupiter.api.Test;

/** Every text color of a Plain panel reads at 4.5:1 at least on mid grey with the outline on, and keeps its hue; light colors stay as they are. */
class PlainColorsTest {
	/** The game's sixteen chat colors, which server texts (rarities, names, the scoreboard) are made of. */
	private static final int[] GAME = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55,
		0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
	/** The accents and status colors panels use, and the muted text of the themes. */
	private static final int[] OWN = {SystemColors.BLUE_RGB, SystemColors.GREEN_RGB, SystemColors.RED_RGB, SystemColors.ORANGE_RGB, SystemColors.YELLOW_RGB,
		SystemColors.PURPLE_RGB, SystemColors.PINK_RGB, SystemColors.INDIGO_RGB, SystemColors.TEAL_RGB, SystemColors.GRAY_RGB, SystemColors.RED_TEXT_RGB,
		0x0A84FF, 0x4BE07A, 0xFF6257, 0xFFC93C, 0x64D2FF, MacTheme.GLASS.palette().hudSecondary() & 0xFFFFFF, MacTheme.DARK.palette().hudSecondary() & 0xFFFFFF};

	@Test
	void everyColorReadsOnMidGreyWithTheOutline() {
		int backdrop = PlainColors.backdrop() & 0xFFFFFF;
		for (int[] set : new int[][]{GAME, OWN}) {
			for (int rgb : set) {
				int lifted = PlainColors.readable(0xFF000000 | rgb) & 0xFFFFFF;
				double contrast = PlainColors.contrast(lifted, backdrop);
				assertTrue(contrast >= PlainColors.LEAST_CONTRAST, String.format("%06X lifted to %06X reads at %.2f:1", rgb, lifted, contrast));
			}
		}
	}

	@Test
	void midGreyAloneAllowsNoLightTextThatContrastSoTheOutlineCounts() {
		assertTrue(PlainColors.contrast(0xFFFFFF, PlainColors.MID_GREY & 0xFFFFFF) < PlainColors.LEAST_CONTRAST);
	}

	@Test
	void lightColorsStayAndLiftedOnesKeepTheirHue() {
		assertEquals(0xFFFFFFFF, PlainColors.readable(0xFFFFFFFF));
		assertEquals(0xFFFFFF55, PlainColors.readable(0xFFFFFF55));
		assertEquals(0x80FF5555, PlainColors.readable(0x80FF5555), "the opacity is kept");
		int blue = PlainColors.readable(0xFF0000AA);
		assertTrue((blue & 0xFF) > (blue >> 16 & 0xFF) && (blue & 0xFF) > (blue >> 8 & 0xFF), "dark blue stays blue: " + Integer.toHexString(blue));
		int glassMuted = MacTheme.GLASS.palette().hudSecondary() & 0xFFFFFF;
		assertTrue(PlainColors.luminance(PlainColors.palette().hudSecondary() & 0xFFFFFF) > PlainColors.luminance(glassMuted), "muted text is lighter than on glass");
		assertTrue(PlainColors.luminance(PlainColors.readable(0xFF555555) & 0xFFFFFF) >= 0.42, "dark grey server text is lifted to a light grey");
		int red = PlainColors.readable(0xFFAA0000);
		assertTrue((red >> 16 & 0xFF) > (red >> 8 & 0xFF), "dark red stays red: " + Integer.toHexString(red));
	}
}
