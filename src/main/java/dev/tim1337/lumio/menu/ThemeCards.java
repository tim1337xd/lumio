package dev.tim1337.lumio.menu;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.config.setting.EnumSetting;
import dev.tim1337.lumio.ui.MacTheme;

import java.util.Map;

/** The cards of the menu's themes on the Menu settings page: each a small window in the theme's look, its icon and one line. */
final class ThemeCards {
	// the small window on a theme card: an accent bar and two lines of text
	private static final int THEME_PICTURE_INSET = 8;
	private static final int THEME_BAR_HEIGHT = 5;
	private static final int THEME_LINE_HEIGHT = 4;
	private static final int THEME_LINE_GAP = 4;

	/** The card of each theme: a small window in its look, and nothing to report as a state. */
	private static final Map<MacTheme, EnumSetting.OptionCard> THEME_CARDS = Map.of(
		MacTheme.GLASS, new EnumSetting.OptionCard("drop", SystemColors.TEAL_RGB, "Translucent glass over the game, with blur and shine.", null,
			themePicture(0xFF5A64A8, 0xFF2B3058, 0x40FFFFFF, 0x59FFFFFF)),
		MacTheme.DARK, new EnumSetting.OptionCard("moon", 0x636366, "Solid dark windows and panels.", null,
			themePicture(0xFF242428, 0xFF1C1C1F, 0x1FFFFFFF, 0x38FFFFFF)),
		MacTheme.LIGHT, new EnumSetting.OptionCard("sun", SystemColors.ORANGE_RGB, "Solid light windows and panels.", null,
			themePicture(0xFFF7F7FA, 0xFFEDEDF2, 0x24000000, 0x2E000000)),
		MacTheme.COLORED, new EnumSetting.OptionCard("drop", SystemColors.PINK_RGB, "Your colors flow slowly behind the glass.", null,
			coloredPicture()));

	/** @return a picture of a theme: a small window in its colors with an accent bar and two lines of text, as in the mockups */
	private static EnumSetting.OptionPicture themePicture(int top, int bottom, int border, int lines) {
		return (ui, x, y, width, height) -> {
			ui.roundedGradient(x, y, width, height, Radius.SM, top, bottom);
			ui.ring(x, y, width, height, Radius.SM, 1, border);
			int left = x + THEME_PICTURE_INSET;
			int inner = width - 2 * THEME_PICTURE_INSET;
			int barY = y + THEME_PICTURE_INSET;
			int lineY = barY + THEME_BAR_HEIGHT + THEME_LINE_GAP;
			ui.rounded(left, barY, Math.round(inner * 0.4f), THEME_BAR_HEIGHT, Radius.pill(THEME_BAR_HEIGHT), ui.accent);
			ui.rounded(left, lineY, Math.round(inner * 0.8f), THEME_LINE_HEIGHT, Radius.pill(THEME_LINE_HEIGHT), lines);
			// a short picture, as in one row of four, has room for one line
			int secondY = lineY + THEME_LINE_HEIGHT + THEME_LINE_GAP;
			if (secondY + THEME_LINE_HEIGHT + THEME_PICTURE_INSET <= y + height) {
				ui.rounded(left, secondY, Math.round(inner * 0.6f), THEME_LINE_HEIGHT, Radius.pill(THEME_LINE_HEIGHT), lines);
			}
		};
	}

	/** @return the picture of the Colored theme: the small window over the colors there are now */
	private static EnumSetting.OptionPicture coloredPicture() {
		EnumSetting.OptionPicture window = themePicture(0, 0, 0x40FFFFFF, 0x59FFFFFF);
		return (ui, x, y, width, height) -> {
			int[] colors = ModFeatures.MENU.coloredColors();
			ui.roundedGradient(x, y, width, height, Radius.SM, 0xFF000000 | colors[0], 0xFF000000 | colors[colors.length - 1]);
			window.draw(ui, x, y, width, height);
		};
	}

	/** @return the card of a theme */
	static EnumSetting.OptionCard card(MacTheme theme) {
		return THEME_CARDS.get(theme);
	}

	private ThemeCards() {
	}
}
