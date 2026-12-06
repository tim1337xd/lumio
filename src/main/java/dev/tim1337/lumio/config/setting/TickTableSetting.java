package dev.tim1337.lumio.config.setting;

import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.controls.TickTableControl;

import com.google.gson.JsonElement;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Several multi-select lists of the same things as one table: the things down, a list per column, a tick where they meet. The columns are settings of
 * their own, with their own keys, search results and resets; they have no rows of their own, and the table saves nothing.
 */
public class TickTableSetting extends Setting<Void> {
	private final List<MultiSelectSetting> columns;
	private final int[] rowColors;

	/**
	 * @param label     the quiet text over the rows' names
	 * @param rowColors the names' colors (0xRRGGBB), one per row, or empty for the text's
	 * @param columns   lists with the same number of options in the same order; the first one's names are the rows'
	 */
	public TickTableSetting(String key, Component label, int[] rowColors, List<MultiSelectSetting> columns) {
		super(key, label, null);
		for (MultiSelectSetting column : columns) {
			if (column.options().size() != columns.getFirst().options().size()) {
				throw new IllegalArgumentException("The columns of " + key + " have different rows");
			}
			column.inTable();
		}
		this.rowColors = rowColors.clone();
		this.columns = List.copyOf(columns);
		// its columns are the results
		hideFromSearch();
	}

	public List<MultiSelectSetting> columns() {
		return columns;
	}

	public int rows() {
		return columns.getFirst().options().size();
	}

	public String rowName(int row) {
		return columns.getFirst().options().get(row).labelText();
	}

	/** @return a name's color (0xFFRRGGBB), or 0 for the text's */
	public int rowColor(int row) {
		return row < rowColors.length ? 0xFF000000 | rowColors[row] : 0;
	}

	public BooleanSetting cell(int column, int row) {
		return columns.get(column).options().get(row);
	}

	/** @return how many things of a column are ticked */
	public int ticked(int column) {
		int count = 0;
		for (BooleanSetting option : columns.get(column).options()) {
			count += option.get() ? 1 : 0;
		}
		return count;
	}

	/** @return what the line under the table says of a column: "all", "3 of 4", or "off" with nothing ticked */
	public String summary(int column) {
		int count = ticked(column);
		return count == 0 ? "off" : count == rows() ? "all" : count + " of " + rows();
	}

	/** Ticks a whole column, or clears it where everything was ticked. @return whether it is ticked now */
	public boolean switchColumn(int column) {
		boolean on = ticked(column) < rows();
		for (BooleanSetting option : columns.get(column).options()) {
			if (option.get() != on) {
				option.set(on);
			}
		}
		return on;
	}

	@Override
	public void reset() {
		// the columns are reset themselves
	}

	@Override
	public boolean isDefault() {
		return true;
	}

	@Override
	public JsonElement save() {
		return null;
	}

	@Override
	public void load(JsonElement json) {
	}

	@Override
	public Control createControl(Runnable onChanged) {
		return new TickTableControl(this, onChanged);
	}
}
