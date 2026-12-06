package dev.tim1337.lumio.ui.controls;

import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.api.experimental.draw.TextScale;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.ui.Ui;

/**
 * The small "WIP" tag after the name of something still being tested where room is short: a page's tab, its entry in the sidebar, its tile.
 * One look for all of them; a feature row has its own, longer "Work in progress" tag where it fits.
 */
public final class WorkTag {
	/** The gap before the tag, its padding and its height. */
	public static final int GAP = 5;
	private static final int PAD = 4;
	private static final int HEIGHT = 11;
	private static final float TEXT_HALF_HEIGHT = 4f;
	private static final float FILL_OPACITY = 0.2f;

	private WorkTag() {
	}

	/** @return the room the tag takes after a name, its gap included */
	public static int room(Ui ui) {
		return GAP + width(ui);
	}

	private static int width(Ui ui) {
		return 2 * PAD + (int) Math.ceil(ui.widthScaled(Feature.WORK_IN_PROGRESS_SHORT, TextScale.SMALL));
	}

	/**
	 * Draws the tag after a name.
	 *
	 * @param nameRight where the name ends; the tag starts a gap after it
	 * @param middle    the name's middle line
	 */
	public static void drawAfter(Ui ui, float nameRight, float middle) {
		int x = Math.round(nameRight) + GAP;
		ui.rounded(x, Math.round(middle - HEIGHT / 2f), width(ui), HEIGHT, Radius.box(HEIGHT),
			Ui.withOpacity(FeatureListControl.WORK_COLOR, FILL_OPACITY));
		ui.textAtScaled(Feature.WORK_IN_PROGRESS_SHORT, x + PAD, middle - TEXT_HALF_HEIGHT * TextScale.SMALL, TextScale.SMALL,
			Ui.mix(ui.palette.text(), ui.palette.coloredText(FeatureListControl.WORK_COLOR), 0.55f));
	}
}
