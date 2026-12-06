package dev.tim1337.lumio.ui.controls;

import dev.tim1337.lumio.api.experimental.draw.TextScale;
import dev.tim1337.lumio.api.experimental.ui.ResetNumbers;
import dev.tim1337.lumio.config.setting.ButtonSetting;
import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.Ui;

import java.util.List;
import java.util.function.Supplier;

/**
 * The three columns of a line in the window "Reset numbers": session, today and all time, each a button that shows its number and clears it on the
 * second click; or the columns' titles. The columns are as wide in every line, also while a button asks. Where they would not fit beside the names
 * (in the settings pane), all lines have narrower ones, with a shorter question.
 */
public final class ResetLineControl extends Control {
	private static final String[] TITLES = {"Session", "Today", "All time"};
	/** The padding of a column's text and the gap between two columns, and both in the narrow columns. */
	private static final int COLUMN_PAD = 7;
	private static final int COLUMN_GAP = 6;
	private static final int NARROW_PAD = 4;
	private static final int NARROW_GAP = 4;
	private static final int LEAST_PAD = 1;
	/** The room a row keeps between its name and its control. */
	private static final int NAME_GAP = 16;
	private static final String NARROW_QUESTION = "Sure?";
	/** The widest number a narrow column makes room for. */
	private static final String WIDEST_NUMBER = "888.88M";
	private static final int BUTTON_HEIGHT = 18;
	private static final int TITLE_HEIGHT = 12;
	private static final float TEXT_HALF_HEIGHT = 4f;

	/** The buttons of a tracker's line; none for the titles. */
	private final ButtonControl[] buttons;
	/** All trackers' lines, whose names the columns stand beside. */
	private final List<ResetNumbers.Tracker> lines = ResetNumbers.trackers();

	/** @param tracker the line's tracker, or null for the titles */
	public ResetLineControl(ResetNumbers.Tracker tracker, Runnable onChanged) {
		buttons = tracker == null ? new ButtonControl[0]
			: new ButtonControl[] {button(tracker.session(), onChanged), button(tracker.today(), onChanged), button(tracker.allTime(), onChanged)};
	}

	private static ButtonControl button(ResetNumbers.Number number, Runnable onChanged) {
		Shown shown = new Shown(number.shown());
		return new ButtonControl(shown, false, () -> {
			number.clear().run();
			shown.readAt = 0L;
			onChanged.run();
		}).confirm(ButtonSetting.CLICK_AGAIN).small().height(BUTTON_HEIGHT);
	}

	/** A number's text, read anew now and then instead of every frame: a profit is added up from all its items. */
	private static final class Shown implements Supplier<String> {
		private static final long READ_EVERY_NANOS = 400_000_000L;

		private final Supplier<String> source;
		private String text = "";
		private long readAt;

		Shown(Supplier<String> source) {
			this.source = source;
		}

		@Override
		public String get() {
			long now = System.nanoTime();
			if (readAt == 0L || now - readAt > READ_EVERY_NANOS) {
				readAt = now;
				text = source.get();
			}
			return text;
		}
	}

	private static int column(Ui ui, boolean narrow) {
		float widest = ui.widthScaled(narrow ? WIDEST_NUMBER : ButtonSetting.CLICK_AGAIN, TextScale.SMALL);
		for (String title : TITLES) {
			widest = Math.max(widest, ui.widthScaled(title, TextScale.SMALL));
		}
		return (int) Math.ceil(widest) + 2 * (narrow ? NARROW_PAD : COLUMN_PAD);
	}

	private static int columns(Ui ui, boolean narrow) {
		return TITLES.length * column(ui, narrow) + (TITLES.length - 1) * (narrow ? NARROW_GAP : COLUMN_GAP);
	}

	/** Whether this layout has the narrow columns; the same in every line, as the longest name decides. */
	private boolean narrow;

	@Override
	public int inlineWidth(Ui ui, int available) {
		int longest = 0;
		for (ResetNumbers.Tracker tracker : lines) {
			longest = Math.max(longest, ui.width(tracker.name()));
		}
		narrow = columns(ui, false) > available - longest - NAME_GAP;
		for (ButtonControl button : buttons) {
			button.confirm(narrow ? NARROW_QUESTION : ButtonSetting.CLICK_AGAIN);
		}
		if (!narrow) {
			return columns(ui, false);
		}
		// as wide as the longest name leaves them, in every line, while the numbers still fit
		int least = TITLES.length * (column(ui, true) - 2 * (NARROW_PAD - LEAST_PAD)) + (TITLES.length - 1) * NARROW_GAP;
		return Math.min(available, Math.clamp(available - longest - NAME_GAP, least, columns(ui, true)));
	}

	/** The three columns stay side by side and whole: where they do not fit beside the name, they go under it. */
	@Override
	public boolean keepsWidth() {
		return true;
	}

	private int gap() {
		return narrow ? NARROW_GAP : COLUMN_GAP;
	}

	private int columnWidth() {
		return (width - (TITLES.length - 1) * gap()) / TITLES.length;
	}

	private int columnX(int index) {
		return x + index * (columnWidth() + gap());
	}

	@Override
	protected int measure(Ui ui, int width) {
		for (int i = 0; i < buttons.length; i++) {
			buttons[i].place(ui, columnX(i), y, columnWidth());
		}
		return buttons.length == 0 ? TITLE_HEIGHT : BUTTON_HEIGHT;
	}

	@Override
	public void render(Ui ui, int mouseX, int mouseY) {
		if (buttons.length == 0) {
			for (int i = 0; i < TITLES.length; i++) {
				float left = columnX(i) + (columnWidth() - ui.widthScaled(TITLES[i], TextScale.SMALL)) / 2f;
				ui.textAtScaled(TITLES[i], left, y + height / 2f - TEXT_HALF_HEIGHT * TextScale.SMALL, TextScale.SMALL, ui.palette.textSecondary());
			}
			return;
		}
		for (ButtonControl button : buttons) {
			button.render(ui, mouseX, mouseY);
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		for (ButtonControl each : buttons) {
			if (each.mouseClicked(mouseX, mouseY, button)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void mouseReleased(double mouseX, double mouseY) {
		for (ButtonControl each : buttons) {
			each.mouseReleased(mouseX, mouseY);
		}
	}
}
