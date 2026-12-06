package dev.tim1337.lumio.ui.controls;

import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.api.experimental.draw.TextScale;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.MultiSelectSetting;
import dev.tim1337.lumio.config.setting.TickTableSetting;
import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.Ui;
import dev.tim1337.lumio.ui.UiSounds;

import com.mojang.blaze3d.platform.InputConstants;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;

/**
 * A {@link TickTableSetting}: the names down in their colors, a box per column, over them the columns' names, which tick or clear a whole column, and under
 * them how many are ticked. With the keyboard: Tab goes into it, the arrows move, Space or Enter ticks, Escape or Tab leaves.
 */
public final class TickTableControl extends Control {
	private static final int HEADER = 20;
	private static final int ROW = 22;
	private static final int FOOTER = 18;
	private static final int BOX = 14;
	/** The room beside a column's name, and how much of the table its columns may take. */
	private static final int COLUMN_PAD = 12;
	private static final float COLUMNS_SHARE = 0.72f;
	private static final float LINE_OPACITY = 0.1f;
	/** Half the height of small text, to center it on a line. */
	private static final float SMALL_HALF = 3.5f;
	private static final float BODY_HALF = 4f;
	/** How much wider a bold name is at most, and how far its color goes to white on glass. */
	private static final float BOLD_WIDER = 1.1f;
	private static final float GLASS_LIGHTER = 0.45f;
	/** The cursor's row for the columns' names. */
	static final int NAMES = -1;

	private final TickTableSetting setting;
	private final Runnable onChanged;
	private final BooleanConsumer sound;
	private int columnWidth;
	/** Where the keyboard is; shown only while it is in the table. */
	private boolean keys;
	private int cursorRow;
	private int cursorColumn;

	public TickTableControl(TickTableSetting setting, Runnable onChanged) {
		this(setting, onChanged, UiSounds::toggle);
	}

	/** @param sound plays the sound of a tick set or cleared; the tests have none */
	public TickTableControl(TickTableSetting setting, Runnable onChanged, BooleanConsumer sound) {
		this.setting = setting;
		this.onChanged = onChanged;
		this.sound = sound;
	}

	@Override
	public boolean isBlock() {
		return true;
	}

	@Override
	public boolean hasLabel() {
		return false;
	}

	@Override
	protected int measure(Ui ui, int width) {
		float widest = 0f;
		for (MultiSelectSetting column : setting.columns()) {
			widest = Math.max(widest, ui.widthScaled(column.labelText(), TextScale.SMALL));
		}
		columnWidth = Math.min(Math.round(widest) + COLUMN_PAD, Math.round(width * COLUMNS_SHARE / setting.columns().size()));
		return HEADER + setting.rows() * ROW + FOOTER;
	}

	private int columnX(int column) {
		return x + width - (setting.columns().size() - column) * columnWidth;
	}

	private int rowY(int row) {
		return y + HEADER + row * ROW;
	}

	@Override
	public void render(Ui ui, int mouseX, int mouseY) {
		int namesRoom = columnX(0) - x - COLUMN_PAD / 2;
		int quiet = ui.palette.textSecondary();
		ui.textAtScaled(ui.fitScaled(setting.labelText(), namesRoom, TextScale.SMALL), x, y + HEADER / 2f - 1f - SMALL_HALF, TextScale.SMALL, quiet);
		for (int column = 0; column < setting.columns().size(); column++) {
			MultiSelectSetting list = setting.columns().get(column);
			int cx = columnX(column);
			boolean over = over(mouseX, mouseY, cx, y, HEADER);
			float h = hover(ui, column, over || keysAt(NAMES, column));
			if (h > 0f) {
				ui.rounded(cx + 1, y + 1, columnWidth - 2, HEADER - 4, Radius.XS, Ui.withOpacity(ui.palette.hover(), h));
			}
			if (keysAt(NAMES, column)) {
				ui.ring(cx + 1, y + 1, columnWidth - 2, HEADER - 4, Radius.XS, 1, ui.accent);
			}
			String name = ui.fitScaled(list.labelText(), columnWidth - 4, TextScale.SMALL);
			centered(ui, name, cx, y + HEADER / 2f - 1f, Ui.mix(quiet, ui.palette.text(), h));
			if (over && list.description() != null) {
				showFullText(list.description());
			}
			centered(ui, setting.summary(column), cx, rowY(setting.rows()) + FOOTER / 2f + 1f, quiet);
		}
		for (int row = 0; row < setting.rows(); row++) {
			int top = rowY(row);
			line(ui, top);
			int own = setting.rowColor(row);
			// on glass a color lies over whatever the window shows behind it: lighter there
			int color = own == 0 ? ui.palette.text() : ui.palette.glass() ? Ui.mix(own, 0xFFFFFFFF, GLASS_LIGHTER) : ui.palette.coloredText(own);
			ui.textAtScaledBold(ui.fitScaled(setting.rowName(row), namesRoom / BOLD_WIDER, TextScale.BODY), x, top + ROW / 2f - BODY_HALF, TextScale.BODY, color);
			for (int column = 0; column < setting.columns().size(); column++) {
				int boxX = columnX(column) + (columnWidth - BOX) / 2;
				int boxY = top + (ROW - BOX) / 2;
				boolean on = setting.cell(column, row).get();
				CheckboxControl.draw(ui, boxX, boxY, on, false);
				float h = hover(ui, setting.columns().size() * (row + 1) + column, over(mouseX, mouseY, columnX(column), top, ROW) || keysAt(row, column));
				if (h > 0f) {
					ui.ring(boxX - 1, boxY - 1, BOX + 2, BOX + 2, Radius.XS + 1, 1, Ui.withOpacity(ui.accent, 0.7f * h));
				}
				if (keysAt(row, column)) {
					ui.ring(boxX - 3, boxY - 3, BOX + 6, BOX + 6, Radius.XS + 2, 1, ui.palette.text());
				}
			}
		}
		line(ui, rowY(setting.rows()));
	}

	private void line(Ui ui, int lineY) {
		ui.fill(x, lineY, width, 1, Ui.withOpacity(ui.palette.text(), LINE_OPACITY));
	}

	private void centered(Ui ui, String text, int left, float middleY, int color) {
		ui.textAtScaled(text, left + (columnWidth - ui.widthScaled(text, TextScale.SMALL)) / 2f, middleY - SMALL_HALF, TextScale.SMALL, color);
	}

	private boolean over(double mouseX, double mouseY, int left, int top, int tall) {
		return mouseX >= left && mouseX < left + columnWidth && mouseY >= top && mouseY < top + tall;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != 0 || !contains(mouseX, mouseY)) {
			return false;
		}
		for (int column = 0; column < setting.columns().size(); column++) {
			for (int row = NAMES; row < setting.rows(); row++) {
				if (over(mouseX, mouseY, columnX(column), row == NAMES ? y : rowY(row), row == NAMES ? HEADER : ROW)) {
					press(row, column);
				}
			}
		}
		return true;
	}

	/** Ticks or clears a box, or with {@link #NAMES} its whole column. */
	private void press(int row, int column) {
		boolean on;
		if (row == NAMES) {
			on = setting.switchColumn(column);
		} else {
			BooleanSetting cell = setting.cell(column, row);
			on = !cell.get();
			cell.set(on);
		}
		sound.accept(on);
		onChanged.run();
	}

	// ------------------------------------------------------------------------------------------------------- keyboard

	@Override
	public boolean tabStop() {
		return true;
	}

	@Override
	public void takeKeys() {
		keys = true;
		cursorRow = 0;
		cursorColumn = 0;
	}

	private boolean keysAt(int row, int column) {
		return keys && cursorRow == row && cursorColumn == column;
	}

	@Override
	public boolean wantsKeyboard() {
		return keys;
	}

	@Override
	public boolean takesText() {
		return false;
	}

	@Override
	public void loseFocus() {
		keys = false;
	}

	@Override
	public boolean keyPressed(int key, int modifiers) {
		if (!keys) {
			return false;
		}
		switch (key) {
			case InputConstants.KEY_UP -> cursorRow = Math.max(NAMES, cursorRow - 1);
			case InputConstants.KEY_DOWN -> cursorRow = Math.min(setting.rows() - 1, cursorRow + 1);
			case InputConstants.KEY_LEFT -> cursorColumn = Math.max(0, cursorColumn - 1);
			case InputConstants.KEY_RIGHT -> cursorColumn = Math.min(setting.columns().size() - 1, cursorColumn + 1);
			case InputConstants.KEY_SPACE, InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> press(cursorRow, cursorColumn);
			case InputConstants.KEY_ESCAPE -> keys = false;
			default -> {
				return false;
			}
		}
		return true;
	}
}
