package dev.tim1337.lumio.ui;

import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.setting.ColorRowSetting;
import dev.tim1337.lumio.config.setting.MultiSelectSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.config.setting.TickTableSetting;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The rows of a settings page with their sections, as the menu lays them out: the feature's parts first, each an open section under its name with
 * its switch on top and then its own page's rows, and the feature's own rows after them. Plain logic without drawing, so it is unit tested.
 */
final class SheetRows {
	/** Between a section's tab, or the part it belongs to, and its heading: "Look · Theme" is the group Theme of Look. */
	static final String SEPARATOR = " · ";
	/** The key of a feature's own switch, which is in its list and its title bar; only a part has it as a row. */
	static final String SWITCH_KEY = "enabled";
	/** Key of the reset row of a feature, which a settings window shows in its footer instead. */
	static final String RESET_KEY = "reset_page";
	/** Group of the style settings edited in the HUD editor, such as the colors of each status bar. */
	private static final String STYLE_SECTION = "Style";
	/** The heading of rows without one that still stand apart from the section before them. */
	private static final String APART = " ";

	/** A setting on a page, with the title of its section. */
	record Entry(Setting<?> setting, String title) {
	}

	private SheetRows() {
	}

	/** @param ownReset whether the feature's reset stands as a row on the page, not in a footer */
	static List<Entry> of(Feature feature, boolean ownReset) {
		List<Entry> own = new ArrayList<>();
		for (Setting<?> setting : feature.shownSettings()) {
			if (setting instanceof MultiSelectSetting column && column.isInTable()) {
				continue;
			}
			if (RowGuard.visible(setting) && !setting.key().equals(SWITCH_KEY) && (ownReset || !setting.key().equals(RESET_KEY))) {
				String section = setting.isEditorOnly() ? STYLE_SECTION : feature.sectionOf(setting);
				own.add(new Entry(setting, section == null ? "" : section));
			}
		}
		// groups the feature wants last (panel appearance, shared by every panel) follow its own groups, in order
		Set<String> trailing = feature.trailingSections();
		if (!trailing.isEmpty()) {
			List<Entry> later = new ArrayList<>();
			own.removeIf(entry -> trailing.contains(entry.title()) && later.add(entry));
			own.addAll(later);
		}
		// the parts first, then the page's own rows such as a reset of everything
		List<Entry> entries = new ArrayList<>();
		for (Feature part : feature.children()) {
			addPart(entries, part);
		}
		entries.addAll(own);
		return entries;
	}

	/** Adds a part's rows: its switch, then what its own page shows, its Look row and the rows to its sub-pages and Advanced included. */
	private static void addPart(List<Entry> entries, Feature part) {
		String name = part.nameText();
		Setting<?> partSwitch = part.settingOf(SWITCH_KEY);
		if (partSwitch != null && RowGuard.visible(partSwitch)) {
			entries.add(new Entry(partSwitch, name));
		}
		for (Entry entry : of(part, false)) {
			entries.add(new Entry(entry.setting(), partTitle(part, entry.setting(), entry.title())));
		}
	}

	/** @return the title of the section a part's row stands in: the part's name alone, or with the part's own group after it */
	private static String partTitle(Feature part, Setting<?> setting, String group) {
		if (!group.isEmpty()) {
			return part.nameText() + SEPARATOR + group;
		}
		// the overview of the sub-pages and the row of links are cards and links of their own: they stand under the part's sections, not on a card
		return setting.key().startsWith("page_") ? part.nameText() + SEPARATOR + APART : part.nameText();
	}

	/** @return the row a part's section starts with, or null when nothing of it shows */
	static Setting<?> firstOf(Feature part) {
		List<Entry> entries = new ArrayList<>();
		addPart(entries, part);
		return entries.isEmpty() ? null : entries.getFirst().setting();
	}

	/** @return whether a row shows a setting: it is the row, or one of a row's chips, colors or columns */
	static boolean shows(Setting<?> row, Setting<?> setting) {
		return row == setting || row instanceof MultiSelectSetting chips && setting != null && chips.options().contains(setting)
			|| row instanceof ColorRowSetting colors && setting != null && colors.colors().contains(setting)
			|| row instanceof TickTableSetting table && setting != null && table.columns().contains(setting);
	}

	/** @return the feature whose sheet shows a feature's rows: the one it is a part of, or itself */
	static Feature sheetOf(Feature feature) {
		Feature sheet = feature;
		while (sheet.parent() != null) {
			sheet = sheet.parent();
		}
		return sheet;
	}

	/** @return the tab a section belongs to: the part of its title before " · ", or the whole title */
	static String tabOf(String title) {
		int at = title.indexOf(SEPARATOR);
		return at < 0 ? title : title.substring(0, at);
	}

	/** @return the heading a section shows: the part of its title after " · ", or the whole title */
	static String headingOf(String title) {
		int at = title.indexOf(SEPARATOR);
		return at < 0 ? title : title.substring(at + SEPARATOR.length());
	}

	/** @return where a section is, for a search result: "Glass and glow  ›  Glass", or only the tab for one without a heading */
	static String pathOf(String title) {
		String tab = tabOf(title);
		String heading = headingOf(title);
		return tab.equals(title) ? title : heading.isBlank() ? tab : tab + SettingsSearch.STEP + heading;
	}
}
