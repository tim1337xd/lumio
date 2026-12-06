package dev.tim1337.lumio.config;

import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.config.setting.EnumSetting;
import dev.tim1337.lumio.config.setting.KeySetting;
import dev.tim1337.lumio.config.setting.LinksRowSetting;
import dev.tim1337.lumio.config.setting.MultiSelectSetting;
import dev.tim1337.lumio.config.setting.NavListSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.ui.MacScreen;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * A feature's page as its outline lays it out ({@link PageOutline}): the rows on the page itself, the Keys group, the overview of the sub-pages,
 * the sub-pages and the Advanced sheet, and the row of links at the end. Made lazily, when the page is first shown or searched.
 */
final class FeaturePage {
	private final Feature feature;
	private PageOutline outline;
	private SettingsView advanced;
	private final Map<Setting<?>, String> groups = new IdentityHashMap<>();
	private List<Setting<?>> rows;
	/** Whether a page of the sidebar is this feature: without the settings pane's footer, its row of links has the reset too. */
	private boolean sidebarPage;
	/** The sub-pages of the outline, made when first opened or searched. */
	private final Map<PageOutline.SubPage, SettingsView> subPages = new LinkedHashMap<>();

	FeaturePage(Feature feature) {
		this.feature = feature;
	}

	/** Lays the page out as the outline says. Names change here; what is saved stays under its keys. */
	void use(PageOutline outline) {
		if (!outline.onlyNames()) {
			this.outline = outline;
		}
		forget();
		for (PageOutline.Row row : outline.rows()) {
			Setting<?> setting = feature.settingOf(row.key());
			if (setting != null && row.label() != null) {
				setting.rename(row.label());
			}
			if (setting != null && row.tooltip() != null) {
				setting.setTooltip(row.tooltip());
			}
			if (setting != null && row.words() != null) {
				setting.searchWords(row.words());
			}
		}
	}

	/** Drops what was laid out, after a key was added to the feature: the page is laid out again when next shown. */
	void forget() {
		rows = null;
		advanced = null;
		subPages.clear();
	}

	/** @return the group the outline puts a setting of the page in, or null for one it does not place */
	String groupOf(Setting<?> setting) {
		if (outline != null) {
			rows(); // the groups are known once the page is laid out; the search asks before it was ever shown
		}
		String group = groups.get(setting);
		return group != null || groups.isEmpty() ? group : groups.get(chipsWith(groups.keySet(), setting));
	}

	/** @return the row of chips that shows a switch saved on its own, or null when none of the rows does */
	private static Setting<?> chipsWith(Iterable<Setting<?>> rows, Setting<?> setting) {
		for (Setting<?> row : rows) {
			if (row instanceof MultiSelectSetting chips && chips.options().contains(setting)) {
				return row;
			}
		}
		return null;
	}

	void asSidebarPage() {
		sidebarPage = true;
		rows = null;
	}

	/** @return the outline of the page, or null */
	PageOutline outline() {
		return outline;
	}

	/** @return the rows on the page itself; only while there is an outline */
	List<Setting<?>> rows() {
		if (rows == null) {
			List<Setting<?>> rows = new ArrayList<>();
			// the feature's keys are fields of its own sheet, never a level deeper: those the outline does not place on the page itself (it
			// names none of them, or lists them under Advanced) stand in a Keys group at the top
			for (Setting<?> key : unplacedKeys()) {
				rows.add(key);
				groups.put(key, Feature.KEYS_GROUP);
			}
			// the page's own rows; the overview of the sub-pages stands where the first sub-page's row is in the outline (after the Sky's preview,
			// before the item list's keys)
			int overviewAt = -1;
			for (PageOutline.Row row : outline.rows()) {
				if (row.place() == PageOutline.Place.PAGE && overviewAt < 0) {
					overviewAt = rows.size();
				}
				Setting<?> setting = row.place() == PageOutline.Place.MAIN ? feature.settingOf(row.key()) : null;
				if (setting != null) {
					rows.add(setting);
					groups.put(setting, row.group());
				}
			}
			// the sub-pages: one row each in the page's overview, opening the sub-page; on a page with tabs, one overview per tab, holding the rows
			// of the sub-pages that name it, after that tab's own rows (an overview in the untitled group would stand under every tab)
			Map<String, List<NavListSetting.Item>> itemsByTab = new LinkedHashMap<>();
			for (Map.Entry<PageOutline.SubPage, List<PageOutline.Row>> page : outline.pages().entrySet()) {
				List<NavListSetting.Item> items = itemsByTab.computeIfAbsent(page.getKey().tab() == null ? "" : page.getKey().tab(), tab -> new ArrayList<>());
				// in gray beside it, what the sub-page's first row chooses (the style, the clouds' style), as the rows of Music's overview show it
				Setting<?> first = feature.settingOf(page.getValue().getFirst().key());
				Supplier<String> value = first instanceof EnumSetting<?> choice ? choice::valueText : () -> "";
				// a sub-page shows while something on it applies
				List<Setting<?>> onPage = new ArrayList<>();
				for (PageOutline.Row row : page.getValue()) {
					Setting<?> setting = feature.settingOf(row.key());
					if (setting != null) {
						onPage.add(setting);
					}
				}
				items.add(new NavListSetting.Item(page.getKey().icon(), feature.iconRgb(), page.getKey().title(), value, null,
					() -> MacScreen.openSubPage(subPage(page.getKey())), () -> anyVisible(onPage)));
			}
			List<NavListSetting.Item> untabbed = itemsByTab.remove("");
			if (untabbed != null) {
				NavListSetting overview = new NavListSetting("page_overview", feature.name(), untabbed, null);
				groups.put(overview, "");
				rows.add(overviewAt < 0 ? rows.size() : overviewAt, overview);
			}
			int tabNumber = 0;
			for (Map.Entry<String, List<NavListSetting.Item>> tab : itemsByTab.entrySet()) {
				NavListSetting overview = new NavListSetting("page_overview_" + tabNumber++, feature.name(), tab.getValue(), null);
				groups.put(overview, tab.getKey());
				rows.add(afterGroup(rows, tab.getKey()), overview);
			}
			boolean hasAdvanced = !advancedSettings().isEmpty();
			if (hasAdvanced || sidebarPage) {
				LinksRowSetting links = new LinksRowSetting("page_links", "sliders", hasAdvanced ? "Advanced…" : "", () -> {
					if (hasAdvanced) {
						MacScreen.openSubPage(feature.pageAdvanced());
					}
				}, sidebarPage ? "Reset page" : "", () -> {
					feature.resetSettings();
					FeatureManager.saveSoon();
				}).confirmRight().leftShownWhen(this::advancedApplies);
				if (!sidebarPage) {
					links.visibleWhen(this::advancedApplies);
				}
				groups.put(links, "");
				rows.add(links);
			}
			this.rows = rows;
		}
		return rows;
	}

	/** @return where a row of the group goes in the page's rows: after the group's last row, or at the end when it has none yet */
	private int afterGroup(List<Setting<?>> rows, String group) {
		int at = rows.size();
		for (int i = 0; i < rows.size(); i++) {
			if (group.equals(groups.get(rows.get(i)))) {
				at = i + 1;
			}
		}
		return at;
	}

	/** @return the feature's keys that its outline does not place on the page itself, in the order they were added */
	private List<Setting<?>> unplacedKeys() {
		List<Setting<?>> keys = new ArrayList<>();
		for (Setting<?> setting : feature.ownSettings()) {
			if (setting instanceof KeySetting) {
				boolean placed = false;
				for (PageOutline.Row row : outline.main()) {
					placed |= row.key().equals(setting.key());
				}
				if (!placed) {
					keys.add(setting);
				}
			}
		}
		return keys;
	}

	/** @return whether something on the Advanced sheet applies now */
	private boolean advancedApplies() {
		// asked every frame while the page shows: the rows under Advanced in their order, without the list advanced() makes
		List<PageOutline.Row> rows = outline.rows();
		for (int i = 0; i < rows.size(); i++) {
			PageOutline.Row row = rows.get(i);
			if (!row.advanced()) {
				continue;
			}
			Setting<?> setting = feature.settingOf(row.key());
			if (setting != null && !(setting instanceof KeySetting) && setting.isVisible()) {
				return true;
			}
		}
		return false;
	}

	private List<SettingsView.Group> advancedSettings() {
		if (outline == null) {
			return List.of();
		}
		Map<String, List<Setting<?>>> groups = new LinkedHashMap<>();
		for (PageOutline.Row row : outline.advanced()) {
			Setting<?> setting = feature.settingOf(row.key());
			// a key is a field of the sheet itself (see rows), also where an outline still lists it here
			if (setting != null && !(setting instanceof KeySetting)) {
				groups.computeIfAbsent(row.group(), group -> new ArrayList<>()).add(setting);
			}
		}
		List<SettingsView.Group> list = new ArrayList<>();
		groups.forEach((title, settings) -> list.add(new SettingsView.Group(title, settings)));
		return list;
	}

	/** @return a sub-page of the outline: its rows in their groups, as a sheet over the page, as Advanced is */
	private SettingsView subPage(PageOutline.SubPage page) {
		return subPages.computeIfAbsent(page, key -> {
			Map<String, List<Setting<?>>> groups = new LinkedHashMap<>();
			for (PageOutline.Row row : outline.pages().getOrDefault(key, List.of())) {
				Setting<?> setting = feature.settingOf(row.key());
				if (setting != null) {
					groups.computeIfAbsent(row.group(), group -> new ArrayList<>()).add(setting);
				}
			}
			List<SettingsView.Group> list = new ArrayList<>();
			groups.forEach((title, settings) -> list.add(new SettingsView.Group(title, settings)));
			String slug = key.title().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
			return new SettingsView(feature.id() + "_" + slug, key.title(), "", key.icon(), feature.iconRgb(), list).asSheet();
		});
	}

	/** @return the sheet with what is under Advanced */
	SettingsView advanced() {
		if (advanced == null) {
			advanced = new SettingsView(feature.id() + "_advanced", "Advanced", "", "sliders", SystemColors.GRAY_RGB, advancedSettings()).asSheet();
		}
		return advanced;
	}

	/** @return the sheet or sub-page a setting is shown on, for the search; null for one on the page itself or without an outline */
	Feature viewOf(Setting<?> setting) {
		if (outline == null) {
			return null;
		}
		for (PageOutline.SubPage page : outline.pages().keySet()) {
			if (subPage(page).shows(setting)) {
				return subPage(page);
			}
		}
		return advanced().shows(setting) ? advanced() : null;
	}

	/** @return whether any of the settings shows; asked for every frame while an overview is open, so without a stream */
	private static boolean anyVisible(List<Setting<?>> settings) {
		for (int i = 0; i < settings.size(); i++) {
			if (settings.get(i).isVisible()) {
				return true;
			}
		}
		return false;
	}
}
