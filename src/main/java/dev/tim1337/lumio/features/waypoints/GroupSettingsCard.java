package dev.tim1337.lumio.features.waypoints;

import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.api.experimental.draw.TextScale;
import dev.tim1337.lumio.api.experimental.waypoint.WaypointColors;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.ColorDotsSetting;
import dev.tim1337.lumio.config.setting.EnumSetting;
import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.Ui;
import dev.tim1337.lumio.ui.UiSounds;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The Settings tab of the group shown on the Waypoints page: Where (its areas) across the top, then Route on the left and Look on the right
 * (one under the other where the page is narrow). Route: which points show, with how many in the same row; when the next one comes and the
 * restart in a new lobby (routes only); the map. Look: the marker, the label, the line to the next point (routes only), the color. Every waypoint
 * shows through walls (2026-12-01), so there is no row for it.
 * A row that does not apply is not there ({@link #routeRows}, {@link #lookRows}). What is the same for every waypoint (label size and background,
 * strength) is on All waypoints. The rows use the menu's own controls on settings of their own, which take the group's values when another group
 * is shown and give them back when they change.
 */
final class GroupSettingsCard {
	private static final int ROW = 24;
	private static final int ROW_WITH_HINT = 30;
	private static final int PAD = 10;
	private static final int SECTION_LABEL = 16;
	private static final int SECTION_GAP = 8;
	private static final int COLUMN_GAP = 10;
	/** Below this width of a column, Route and Look go one under the other. */
	private static final int MIN_COLUMN = 190;
	/** The share of the two columns Look takes: Route needs more, for Show with its count beside it. */
	private static final float LOOK_SHARE = 0.44f;
	/** The room between the count's dropdown and the Show choice in their row. */
	private static final int CONTROL_GAP = 4;
	/** The room between a row's name and its control, and the count's width: enough for its digit and arrow, so the Show choice keeps its cells. */
	private static final int NAME_GAP = 8;
	private static final int COUNT_WIDTH = 36;
	private static final int CHIP_HEIGHT = 15;
	private static final int CHIP_PAD = 6;
	private static final int CHIP_GAP = 4;
	private static final int NOTE_GAP = 4;
	private static final String ADD_AREA = "+ Add";
	private static final String NOTE = "Label size, background and strength are the same for every waypoint: All waypoints, at the top of the list.";

	/** The colors of the dots, in the order of {@link WaypointColors}. */
	enum Dot {
		BLUE, PURPLE, GREEN, YELLOW, ORANGE, RED;

		int rgb() {
			return WaypointColors.get(ordinal());
		}
	}

	/** How many points Next and Nearest show. */
	enum Count {
		ONE, TWO, THREE;

		String label() {
			return String.valueOf(ordinal() + 1);
		}
	}

	/** The marker on a point: its block outlined, a beam of light, or both. */
	enum Marker {
		BLOCK("Block"), BEAM("Beam"), BOTH("Both");

		private final String label;

		Marker(String label) {
			this.label = label;
		}

		String label() {
			return label;
		}
	}

	/** The rows the tab can have, by what they set. */
	enum RowId {
		SHOW("Show"), ADVANCE("Go to next when"), LOBBY("Restart in a new lobby"), MAP("Map"), MARKER("Marker"), LABEL("Label"),
		LINE("Line to the next point"), COLOR("Color");

		private final String name;

		RowId(String name) {
			this.name = name;
		}

		String rowName() {
			return name;
		}
	}

	/** @return the Route rows for a Show value: when the next comes and the lobby restart only for a route (Next) */
	static List<RowId> routeRows(WaypointGroup.Show show) {
		return show == WaypointGroup.Show.NEXT ? List.of(RowId.SHOW, RowId.ADVANCE, RowId.LOBBY, RowId.MAP) : List.of(RowId.SHOW, RowId.MAP);
	}

	/** @return the Look rows for a Show value: the line to the next point only for a route (Next) */
	static List<RowId> lookRows(WaypointGroup.Show show) {
		return show == WaypointGroup.Show.NEXT ? List.of(RowId.MARKER, RowId.LABEL, RowId.LINE, RowId.COLOR)
			: List.of(RowId.MARKER, RowId.LABEL, RowId.COLOR);
	}

	/** @return whether the Show row has the count beside it: Next and Nearest show some of the points, All shows all */
	static boolean countShown(WaypointGroup.Show show) {
		return show != WaypointGroup.Show.ALL;
	}

	/** A row as laid out: what it sets, its name, its hint under the name or null, its control (null for the areas), and its place. */
	private static final class Row {
		final RowId id;
		final String name;
		final String hint;
		final Control control;
		int left;
		int width;
		int top;
		int height;

		Row(RowId id, String name, String hint, Control control) {
			this.id = id;
			this.name = name;
			this.hint = hint;
			this.control = control;
		}
	}

	/** A group of rows under its label, drawn as one card: left, top, width and height in its box. */
	private record Section(String title, List<Row> rows, int[] box) {
	}

	private final WaypointsFeature feature;
	private final EnumSetting<WaypointGroup.Show> show = new EnumSetting<>("waypoint_show", Component.literal("Show"), WaypointGroup.Show.NEXT,
		value -> Component.literal(value.label()), EnumSetting.Style.SEGMENTED);
	private final EnumSetting<Count> count = new EnumSetting<>("waypoint_count", Component.literal("How many"), Count.TWO,
		value -> Component.literal(value.label()), EnumSetting.Style.DROPDOWN);
	private final EnumSetting<WaypointGroup.Advance> advance = new EnumSetting<>("waypoint_advance", Component.literal("Go to next when"),
		WaypointGroup.Advance.REACHED, value -> Component.literal(value.label()), EnumSetting.Style.SEGMENTED);
	private final BooleanSetting lobby = new BooleanSetting("waypoint_restart_lobby", Component.literal("Restart in a new lobby"), false);
	private final EnumSetting<WaypointGroup.MapMode> map = new EnumSetting<>("waypoint_map", Component.literal("Map"), WaypointGroup.MapMode.OFF,
		value -> Component.literal(value.label()), EnumSetting.Style.SEGMENTED);
	private final EnumSetting<Marker> marker = new EnumSetting<>("waypoint_marker", Component.literal("Marker"), Marker.BLOCK,
		value -> Component.literal(value.label()), EnumSetting.Style.SEGMENTED);
	private final EnumSetting<WaypointGroup.Label> label = new EnumSetting<>("waypoint_label", Component.literal("Label"), WaypointGroup.Label.NAME,
		value -> Component.literal(value.label()), EnumSetting.Style.DROPDOWN);
	private final BooleanSetting line = new BooleanSetting("waypoint_line", Component.literal("Line to the next point"), false);
	private final ColorDotsSetting<Dot> color = new ColorDotsSetting<>("waypoint_color", Component.literal("Color"), Dot.BLUE,
		value -> Component.literal(value.name()), value -> 0xFF000000 | value.rgb(), null);
	private final Control showControl;
	private final Control countControl;
	private final Control[] controls;
	/** The control of each row, by its {@link RowId}. */
	private final Control[] rowControls = new Control[RowId.values().length];
	private final List<Section> sections = new ArrayList<>();
	private WaypointGroup shown;
	private int shownChanges = -1;
	private int x;
	private int y;
	private int width;
	private int height;
	/** Where the note under Look starts, and its lines. */
	private int noteX;
	private int noteY;
	private List<String> noteLines = List.of();
	/** The area chips of the last layout, for clicks: left edges and widths, the last one is "+ Add"; and their row's top. */
	private int[] chipX = new int[0];
	private int[] chipWidth = new int[0];
	private int chipCount;
	private int chipsY;
	private Row areasRow;

	GroupSettingsCard(WaypointsFeature feature) {
		this.feature = feature;
		Runnable changed = this::giveBack;
		showControl = show.createControl(changed);
		countControl = count.createControl(changed);
		rowControls[RowId.SHOW.ordinal()] = showControl;
		rowControls[RowId.ADVANCE.ordinal()] = advance.createControl(changed);
		rowControls[RowId.LOBBY.ordinal()] = lobby.createControl(changed);
		rowControls[RowId.MAP.ordinal()] = map.createControl(changed);
		rowControls[RowId.MARKER.ordinal()] = marker.createControl(changed);
		rowControls[RowId.LABEL.ordinal()] = label.createControl(changed);
		rowControls[RowId.LINE.ordinal()] = line.createControl(changed);
		rowControls[RowId.COLOR.ordinal()] = color.createControl(changed);
		List<Control> all = new ArrayList<>(List.of(rowControls));
		all.add(countControl);
		controls = all.toArray(new Control[0]);
	}

	/** Takes the group's values into the controls, when another group is shown or the group changed elsewhere. */
	private void take(WaypointGroup group) {
		show.set(group.show());
		count.set(Count.values()[group.nextCount() - 1]);
		advance.set(group.advance());
		lobby.set(group.restartInNewLobby());
		map.set(group.map());
		boolean block = group.has(WaypointGroup.Look.BLOCK);
		boolean beam = group.has(WaypointGroup.Look.BEAM);
		marker.set(block && beam ? Marker.BOTH : beam ? Marker.BEAM : Marker.BLOCK);
		label.set(group.label());
		line.set(group.has(WaypointGroup.Look.LINE));
		color.set(Dot.values()[WaypointColors.nearest(group.rgb())]);
	}

	/** Gives a change made with a control back to the group. */
	private void giveBack() {
		WaypointGroup group = shown;
		if (group == null) {
			return;
		}
		group.show(show.get());
		group.nextCount(count.get().ordinal() + 1);
		group.advance(advance.get());
		group.restartInNewLobby(lobby.get());
		group.map(map.get());
		boolean hadMarker = group.has(WaypointGroup.Look.BLOCK) || group.has(WaypointGroup.Look.BEAM);
		Marker chosen = marker.get();
		if (hadMarker || chosen != Marker.BLOCK) {
			group.set(WaypointGroup.Look.BLOCK, chosen != Marker.BEAM);
			group.set(WaypointGroup.Look.BEAM, chosen != Marker.BLOCK);
		}
		group.label(label.get());
		group.set(WaypointGroup.Look.LINE, line.get());
		if (WaypointColors.nearest(group.rgb()) != color.get().ordinal()) {
			group.rgb(color.get().rgb());
		}
		feature.store().changed(group);
		shownChanges = feature.store().changes();
	}

	/** Builds the sections for what applies now. */
	private void build(WaypointGroup group) {
		sections.clear();
		areasRow = new Row(null, "Areas", "Only shown in these places", null);
		sections.add(new Section("WHERE", List.of(areasRow), new int[4]));
		sections.add(new Section("ROUTE", rows(routeRows(group.show())), new int[4]));
		sections.add(new Section("LOOK OF THIS GROUP", rows(lookRows(group.show())), new int[4]));
	}

	private List<Row> rows(List<RowId> ids) {
		List<Row> rows = new ArrayList<>(ids.size());
		for (RowId id : ids) {
			rows.add(new Row(id, id.rowName(), null, rowControls[id.ordinal()]));
		}
		return rows;
	}

	/** @return the tab's height for a width */
	int measure(Ui ui, WaypointGroup group, int x, int y, int width) {
		this.x = x;
		this.y = y;
		this.width = width;
		if (group != shown || feature.store().changes() != shownChanges) {
			shown = group;
			take(group);
			shownChanges = feature.store().changes();
		}
		build(group);
		int bottom = layOut(ui, sections.get(0), x, y, width);
		boolean side = width >= 2 * MIN_COLUMN + COLUMN_GAP;
		int lookWidth = side ? Math.max(MIN_COLUMN, Math.round((width - COLUMN_GAP) * LOOK_SHARE)) : width;
		int column = side ? width - COLUMN_GAP - lookWidth : width;
		int top = bottom + SECTION_GAP;
		int routeBottom = layOut(ui, sections.get(1), x, top, column);
		int lookX = side ? x + column + COLUMN_GAP : x;
		int lookTop = side ? top : routeBottom + SECTION_GAP;
		int lookBottom = layOut(ui, sections.get(2), lookX, lookTop, lookWidth);
		noteX = lookX + 2;
		noteY = lookBottom + NOTE_GAP;
		noteLines = ui.wrapScaled(NOTE, lookWidth - 4, TextScale.SMALL, 3);
		height = Math.max(routeBottom, noteY + noteLines.size() * 10) - y;
		return height;
	}

	/** Lays out a section's rows in a box; @return its bottom */
	private int layOut(Ui ui, Section section, int left, int top, int boxWidth) {
		int rowTop = top + SECTION_LABEL;
		for (Row row : section.rows()) {
			row.left = left;
			row.width = boxWidth;
			row.top = rowTop;
			row.height = row.hint != null ? ROW_WITH_HINT : ROW;
			place(ui, row);
			rowTop += row.height;
		}
		int[] box = section.box();
		box[0] = left;
		box[1] = top + SECTION_LABEL;
		box[2] = boxWidth;
		box[3] = rowTop - box[1];
		return rowTop;
	}

	/** Places a row's control at its right end, centered in the row; what is left of it is the name's, which it never squeezes. */
	private void place(Ui ui, Row row) {
		int right = row.left + row.width - PAD;
		if (row.control == null) {
			chipsY = row.top + (row.height - CHIP_HEIGHT) / 2;
			return;
		}
		int nameWidth = ui.width(row.name) + PAD + NAME_GAP;
		int room = Math.max(40, row.width - nameWidth - PAD);
		boolean withCount = row.id == RowId.SHOW && countShown(shown.show());
		int countWidth = withCount ? Math.min(COUNT_WIDTH, countControl.inlineWidth(ui, room)) : 0;
		int controlRoom = withCount ? Math.max(40, room - countWidth - CONTROL_GAP) : room;
		int wanted = Math.min(controlRoom, row.control.inlineWidth(ui, controlRoom));
		row.control.place(ui, right - wanted, row.top, wanted);
		row.control.place(ui, right - wanted, row.top + (row.height - row.control.height()) / 2, wanted);
		if (withCount) {
			int countRight = right - wanted - CONTROL_GAP;
			countControl.place(ui, countRight - countWidth, row.top, countWidth);
			countControl.place(ui, countRight - countWidth, row.top + (row.height - countControl.height()) / 2, countWidth);
		}
	}

	void render(Ui ui, int mouseX, int mouseY) {
		for (Section section : sections) {
			int[] box = section.box();
			ui.sectionLabel(section.title(), box[0] + 4, box[1] - SECTION_LABEL + 4, ui.palette.textSecondary());
			ui.rounded(box[0], box[1], box[2], box[3], Radius.LG, ui.palette.card());
			ui.ring(box[0], box[1], box[2], box[3], Radius.LG, 1, ui.palette.cardBorder());
			for (int i = 0; i < section.rows().size(); i++) {
				Row row = section.rows().get(i);
				if (i > 0) {
					ui.fill(row.left + PAD, row.top, row.width - 2 * PAD, 1, ui.palette.cardBorder());
				}
				int nameX = row.left + PAD;
				int middle = row.top + row.height / 2;
				if (row.hint == null) {
					ui.textMiddle(row.name, nameX, middle, ui.palette.text());
				} else {
					ui.textAtScaled(row.name, nameX, middle - 9, TextScale.BODY, ui.palette.text());
					ui.textAtScaled(row.hint, nameX, middle + 2, TextScale.SMALL, ui.palette.textSecondary());
				}
				if (row.control == null) {
					drawAreas(ui, row, nameX + Math.max(ui.width(row.name), Math.round(ui.widthScaled(row.hint, TextScale.SMALL))) + 12, mouseX, mouseY);
				} else {
					row.control.renderSafely(ui, mouseX, mouseY);
					if (row.id == RowId.SHOW && countShown(shown.show())) {
						countControl.renderSafely(ui, mouseX, mouseY);
					}
				}
			}
		}
		for (int i = 0; i < noteLines.size(); i++) {
			ui.textAtScaled(noteLines.get(i), noteX, noteY + i * 10, TextScale.SMALL, ui.palette.textSecondary());
		}
	}

	/**
	 * The group's areas as chips, ending at the right, with "+ Add" last; a chip's "×" on hover takes the area away. An area's name is one the
	 * player chose, so it is the only text here that may be cut short, with the whole name on hover.
	 */
	private void drawAreas(Ui ui, Row row, int leftLimit, int mouseX, int mouseY) {
		List<String> areas = shown.areas();
		int count = areas.size() + 1;
		if (chipX.length < count) {
			chipX = new int[count];
			chipWidth = new int[count];
		}
		chipCount = count;
		int right = row.left + row.width - PAD;
		for (int i = count - 1; i >= 0; i--) {
			boolean add = i == areas.size();
			String full = add ? ADD_AREA : WaypointAreas.nameOf(areas.get(i));
			int room = Math.max(30, right - leftLimit - (add ? 0 : 8) - 2 * CHIP_PAD);
			String text = add ? full : ui.fitScaled(full, room, TextScale.SMALL);
			int w = Math.round(ui.widthScaled(text, TextScale.SMALL)) + 2 * CHIP_PAD + (add ? 0 : 10);
			int left = right - w;
			chipX[i] = left;
			chipWidth[i] = w;
			boolean over = mouseX >= left && mouseX < right && mouseY >= chipsY && mouseY < chipsY + CHIP_HEIGHT;
			if (add) {
				ui.dashedRounded(left, chipsY, w, CHIP_HEIGHT, Radius.XS, Ui.withOpacity(ui.palette.textSecondary(), over ? 0.9f : 0.5f));
				ui.textAtScaled(text, left + CHIP_PAD, chipsY + CHIP_HEIGHT / 2f - 3.5f, TextScale.SMALL, over ? ui.palette.text() : ui.palette.textSecondary());
			} else {
				ui.rounded(left, chipsY, w, CHIP_HEIGHT, Radius.XS, ui.palette.control());
				ui.ring(left, chipsY, w, CHIP_HEIGHT, Radius.XS, 1, ui.palette.controlBorder());
				ui.textAtScaled(text, left + CHIP_PAD, chipsY + CHIP_HEIGHT / 2f - 3.5f, TextScale.SMALL, ui.palette.text());
				ui.textAtScaled("×", right - CHIP_PAD - 4, chipsY + CHIP_HEIGHT / 2f - 3.5f, TextScale.SMALL,
					over ? ui.palette.text() : Ui.withOpacity(ui.palette.textSecondary(), 0.6f));
				if (over && !text.equals(full)) {
					Control.showFullText(full);
				}
			}
			right = left - CHIP_GAP;
		}
	}

	/** @return whether the click was in the tab */
	boolean click(double mouseX, double mouseY, int button, java.util.function.BiConsumer<Integer, Integer> addArea) {
		if (shown == null || mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) {
			return false;
		}
		if (mouseY >= chipsY && mouseY < chipsY + CHIP_HEIGHT) {
			for (int i = 0; i < chipCount; i++) {
				if (mouseX >= chipX[i] && mouseX < chipX[i] + chipWidth[i]) {
					if (i == chipCount - 1) {
						addArea.accept(chipX[i] + chipWidth[i], chipsY + CHIP_HEIGHT + 2);
					} else if (!shown.readOnly()) {
						shown.areas().remove(i);
						feature.areasChanged(shown);
					}
					return true;
				}
			}
		}
		for (Control control : controls) {
			if (inRows(control) && control.mouseClicked(mouseX, mouseY, button)) {
				return true;
			}
		}
		return true;
	}

	/** @return whether a control has a row now: one left out (the count with All) takes no clicks */
	private boolean inRows(Control control) {
		if (control == countControl) {
			return shown != null && countShown(shown.show());
		}
		for (Section section : sections) {
			for (Row row : section.rows()) {
				if (row.control == control) {
					return true;
				}
			}
		}
		return false;
	}

	/** Starts the route at its first point again, now. */
	void restart(WaypointGroup group) {
		group.restart();
		UiSounds.click();
		feature.store().changed(group);
		shownChanges = feature.store().changes();
	}

	void renderOverlay(Ui ui, int mouseX, int mouseY) {
		for (Control control : controls) {
			control.renderOverlay(ui, mouseX, mouseY);
		}
	}

	/** @return the control with an open popup (a dropdown), or null */
	Control openOverlay() {
		for (Control control : controls) {
			if (control.isOverlayOpen()) {
				return control;
			}
		}
		return null;
	}
}
