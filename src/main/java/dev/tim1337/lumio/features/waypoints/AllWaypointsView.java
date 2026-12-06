package dev.tim1337.lumio.features.waypoints;

import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.api.experimental.draw.TextScale;
import dev.tim1337.lumio.config.FeatureManager;
import dev.tim1337.lumio.config.setting.KeySetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * All waypoints on the Waypoints page, where a group's tabs are otherwise: what is the same for every waypoint, also those of add-ons. Look (label
 * size and background, strength, how far points show) and From chat on the left; the live preview and the five keys on the right (one under the
 * other where the page is narrow). The rows are the feature's own settings with the menu's controls, so search, shared configs and resets treat
 * them as any other; the search lights the row it led to.
 */
final class AllWaypointsView {
	private static final int ROW = 24;
	private static final int ROW_WITH_HINT = 30;
	private static final int PAD = 10;
	private static final int INDENT = 14;
	private static final int SECTION_LABEL = 16;
	private static final int SECTION_GAP = 8;
	private static final int COLUMN_GAP = 10;
	/** Below this width of a column, the right column goes under the left. */
	private static final int MIN_COLUMN = 190;
	private static final int PREVIEW_HEIGHT = 112;
	private static final int CAPTION_GAP = 4;
	private static final int CAPTION_LINE = 10;
	private static final String CAPTION = "Color, marker and label text come from each group.";

	/** A row: its setting and control, whether it is indented under the one before, and its place. */
	private static final class Row {
		final Setting<?> setting;
		final Control control;
		final int indent;
		int left;
		int width;
		int top;
		int height;

		Row(Setting<?> setting, Control control, int indent) {
			this.setting = setting;
			this.control = control;
			this.indent = indent;
		}
	}

	/** A card of rows under its label: left, top, width and height of its box. */
	private record Section(String title, List<Row> rows, int[] box) {
	}

	private final WaypointsFeature feature;
	private final List<Section> sections = new ArrayList<>();
	private final List<Row> rows = new ArrayList<>();
	private Control preview;
	private int previewX;
	private int previewY;
	private int previewWidth;
	private List<String> captionLines = List.of();
	private int x;
	private int y;
	private int width;
	private int height;

	AllWaypointsView(WaypointsFeature feature) {
		this.feature = feature;
	}

	/** Makes the rows once, from the feature's settings: the controls stay, so a slider being dragged keeps its hold between frames. */
	private void build() {
		if (!sections.isEmpty()) {
			return;
		}
		Runnable changed = FeatureManager::saveSoon;
		List<Row> look = new ArrayList<>();
		List<Row> chat = new ArrayList<>();
		List<Row> keys = new ArrayList<>();
		List<Setting<?>> lookSettings = feature.look().settings();
		for (Setting<?> setting : feature.general()) {
			if (setting == feature.look().preview()) {
				preview = setting.createControl(changed);
				continue;
			}
			Row row = new Row(setting, setting.createControl(changed), 0);
			if (setting instanceof KeySetting) {
				keys.add(row);
			} else if (lookSettings.contains(setting)) {
				look.add(row);
			} else {
				// "Stays for" belongs to the switch above it
				chat.add(chat.isEmpty() ? row : new Row(setting, row.control, INDENT));
			}
		}
		sections.add(new Section("LOOK", look, new int[4]));
		sections.add(new Section("FROM CHAT", chat, new int[4]));
		sections.add(new Section("KEYS", keys, new int[4]));
		rows.addAll(look);
		rows.addAll(chat);
		rows.addAll(keys);
	}

	/** @return the view's height for a width */
	int measure(Ui ui, int x, int y, int width) {
		build();
		this.x = x;
		this.y = y;
		this.width = width;
		boolean side = width >= 2 * MIN_COLUMN + COLUMN_GAP;
		int left = side ? (width - COLUMN_GAP) / 2 : width;
		int right = side ? width - left - COLUMN_GAP : width;
		int rightX = side ? x + left + COLUMN_GAP : x;
		int bottom = layOut(ui, sections.get(0), x, y, left);
		bottom = layOut(ui, sections.get(1), x, bottom + SECTION_GAP, left);
		previewX = rightX;
		previewY = (side ? y : bottom + SECTION_GAP) + SECTION_LABEL;
		previewWidth = right;
		if (preview != null) {
			preview.place(ui, previewX, previewY, previewWidth);
		}
		captionLines = ui.wrapScaled(CAPTION, right - 4, TextScale.SMALL, 2);
		int keysTop = previewY + PREVIEW_HEIGHT + CAPTION_GAP + captionLines.size() * CAPTION_LINE + SECTION_GAP;
		int keysBottom = layOut(ui, sections.get(2), rightX, keysTop, right);
		height = Math.max(bottom, keysBottom) - y;
		return height;
	}

	/** Lays out a card's rows; @return its bottom */
	private int layOut(Ui ui, Section section, int left, int top, int boxWidth) {
		int rowTop = top + SECTION_LABEL;
		for (Row row : section.rows()) {
			row.left = left;
			row.width = boxWidth;
			row.top = rowTop;
			row.height = hint(row) != null ? ROW_WITH_HINT : ROW;
			int right = left + boxWidth - PAD;
			// the hint under the name is never cut by the control: a slider takes what the longer of the two leaves
			String hint = hint(row);
			int textWidth = Math.max(ui.width(row.setting.labelText()), hint == null ? 0 : Math.round(ui.widthScaled(hint, TextScale.SMALL)));
			int nameWidth = textWidth + PAD + row.indent + 12;
			int room = Math.max(40, boxWidth - nameWidth - PAD);
			int wanted = Math.min(room, row.control.inlineWidth(ui, room));
			row.control.place(ui, right - wanted, row.top, wanted);
			row.control.place(ui, right - wanted, row.top + (row.height - row.control.height()) / 2, wanted);
			rowTop += row.height;
		}
		int[] box = section.box();
		box[0] = left;
		box[1] = top + SECTION_LABEL;
		box[2] = boxWidth;
		box[3] = rowTop - box[1];
		return rowTop;
	}

	/** @return the small line under a row's name: a key's conflict or what its waiting field does, else the setting's description, or null */
	private static String hint(Row row) {
		return row.setting.description();
	}

	void render(Ui ui, int mouseX, int mouseY) {
		for (Section section : sections) {
			int[] box = section.box();
			ui.sectionLabel(section.title(), box[0] + 4, box[1] - SECTION_LABEL + 4, ui.palette.textSecondary());
			String count = String.valueOf(section.rows().size());
			ui.textAtScaled(count, box[0] + box[2] - ui.widthScaled(count, TextScale.SMALL) - 4, box[1] - SECTION_LABEL + 4, TextScale.SMALL,
				ui.palette.textSecondary());
			ui.rounded(box[0], box[1], box[2], box[3], Radius.LG, ui.palette.card());
			ui.ring(box[0], box[1], box[2], box[3], Radius.LG, 1, ui.palette.cardBorder());
			for (int i = 0; i < section.rows().size(); i++) {
				Row row = section.rows().get(i);
				if (i > 0) {
					ui.fill(row.left + PAD, row.top, row.width - 2 * PAD, 1, ui.palette.cardBorder());
				}
				float lit = feature.revealed(row.setting);
				if (lit > 0f) {
					ui.rounded(row.left + 2, row.top + 1, row.width - 4, row.height - 2, Radius.MD, Ui.withOpacity(ui.accent, 0.22f * lit));
				}
				int nameX = row.left + PAD + row.indent;
				int middle = row.top + row.height / 2;
				int nameColor = row.indent > 0 ? Ui.mix(ui.palette.text(), ui.palette.textSecondary(), 0.25f) : ui.palette.text();
				String hint = hint(row);
				if (hint == null) {
					ui.textMiddle(row.setting.labelText(), nameX, middle, nameColor);
				} else {
					ui.textAtScaled(row.setting.labelText(), nameX, middle - 9, TextScale.BODY, nameColor);
					int hintRoom = row.control.left() - nameX - 6;
					ui.textAtScaled(ui.fitScaled(hint, hintRoom, TextScale.SMALL), nameX, middle + 2, TextScale.SMALL, hintColor(ui, row));
				}
				row.control.renderSafely(ui, mouseX, mouseY);
			}
		}
		ui.sectionLabel("HOW IT LOOKS", previewX + 4, previewY - SECTION_LABEL + 4, ui.palette.textSecondary());
		if (preview != null) {
			preview.renderSafely(ui, mouseX, mouseY);
		}
		int captionY = previewY + PREVIEW_HEIGHT + CAPTION_GAP;
		for (int i = 0; i < captionLines.size(); i++) {
			ui.textAtScaled(captionLines.get(i), previewX + 2, captionY + i * CAPTION_LINE, TextScale.SMALL, ui.palette.textSecondary());
		}
	}

	/** @return a key's conflict in red (its own mod) or orange, what the waiting field does quietly; any other hint quietly */
	private static int hintColor(Ui ui, Row row) {
		if (row.setting instanceof KeySetting key && !key.quietNote()) {
			return key.conflict() == KeySetting.Conflict.OWN ? 0xFF000000 | SystemColors.RED_TEXT_RGB : SystemColors.ORANGE;
		}
		return ui.palette.textSecondary();
	}

	void renderOverlay(Ui ui, int mouseX, int mouseY) {
		for (Row row : rows) {
			row.control.renderOverlay(ui, mouseX, mouseY);
		}
	}

	/** @return the control with an open popup, or null */
	Control openOverlay() {
		for (Row row : rows) {
			if (row.control.isOverlayOpen()) {
				return row.control;
			}
		}
		return null;
	}

	/** @return whether the click was in the view */
	boolean click(double mouseX, double mouseY, int button) {
		if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) {
			return false;
		}
		for (Row row : rows) {
			if (row.control.mouseClicked(mouseX, mouseY, button)) {
				return true;
			}
		}
		return true;
	}

	boolean drag(double mouseX, double mouseY) {
		for (Row row : rows) {
			if (row.control.mouseDragged(mouseX, mouseY)) {
				return true;
			}
		}
		return false;
	}

	void release(double mouseX, double mouseY) {
		for (Row row : rows) {
			row.control.mouseReleased(mouseX, mouseY);
		}
	}

	/** @return a key field waiting for its key, which takes the next key or mouse button; or null */
	Control listening() {
		for (Row row : rows) {
			if (row.control.wantsKeyboard() && row.setting instanceof KeySetting) {
				return row.control;
			}
		}
		return null;
	}

	void loseFocus() {
		for (Row row : rows) {
			row.control.loseFocus();
		}
	}
}
