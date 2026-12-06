package dev.tim1337.lumio.ui;

/**
 * Notices what makes text measure differently without the fonts being loaded anew: the Font setting (Lumio's font or the game's) and the GUI
 * scale. The first look counts as a change, so nothing measured before it is kept. Plain logic, tested without the game.
 */
final class MeasureWatch {
	private boolean seen;
	private boolean gameFont;
	private double guiScale;

	/** @return whether the font setting or the GUI scale differ from the last look; remembers them */
	boolean changed(boolean gameFontNow, double guiScaleNow) {
		if (seen && gameFontNow == gameFont && guiScaleNow == guiScale) {
			return false;
		}
		seen = true;
		gameFont = gameFontNow;
		guiScale = guiScaleNow;
		return true;
	}
}
