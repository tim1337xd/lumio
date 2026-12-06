package dev.tim1337.lumio.ui;

import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.setting.FeatureCardsSetting;
import dev.tim1337.lumio.config.setting.FeatureGroupSetting;
import dev.tim1337.lumio.config.setting.FeatureRowSetting;
import dev.tim1337.lumio.config.setting.MultiSelectSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.menu.FeatureListFeature;
import dev.tim1337.lumio.menu.HomeFeature;
import dev.tim1337.lumio.menu.MenuFeature;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;

/** The menu's search: which features and settings a query finds, and where each is. Plain logic without drawing, so it is unit tested. */
final class SettingsSearch {
	/** Between two steps of a result's path. */
	static final String STEP = "  ›  ";

	/**
	 * A result.
	 *
	 * @param feature the feature found, or the one the setting belongs to
	 * @param setting the setting found, or null for the feature itself
	 * @param path    where the setting is: the feature with the sheet, then the part, the sub-page and the section; for a part itself its sheet, for a feature empty
	 */
	record Hit(Feature feature, Setting<?> setting, String path) {
	}

	private SettingsSearch() {
	}

	/** @return the words of a query */
	static String[] words(String query) {
		return query.strip().toLowerCase(Locale.ROOT).split("\\s+");
	}

	/**
	 * @param reachable whether a click reaches a feature's settings: a page lists it
	 * @param shown     whether a page shows a setting of a feature no page lists
	 * @return the results, in the features' order: a feature before its settings
	 */
	static List<Hit> find(String[] words, Iterable<? extends Feature> features, Predicate<Feature> reachable, Predicate<Setting<?>> shown) {
		return find(words, features, reachable, shown, setting -> setting.searchText() + " " + setting.searchWords());
	}

	/** @param more the words a setting is found by besides its name, section and description; a key's combination needs the running game */
	static List<Hit> find(String[] words, Iterable<? extends Feature> features, Predicate<Feature> reachable, Predicate<Setting<?>> shown, Function<Setting<?>, String> more) {
		List<Hit> hits = new ArrayList<>();
		for (Feature feature : features) {
			if (feature instanceof HomeFeature || feature instanceof FeatureListFeature) {
				continue;
			}
			Feature sheet = SheetRows.sheetOf(feature);
			// only what a click can reach (2026-11-29): a feature no page lists (an add-on's part, such as the old Diana Rare drops) gives no
			// result of its own, and its settings only where a page shows them
			boolean listed = reachable.test(sheet);
			if (listed && !(feature instanceof MenuFeature) && matches(words, feature.nameText() + " " + feature.searchWordsText())) {
				hits.add(new Hit(feature, null, sheet == feature ? "" : sheet.nameText()));
			}
			List<Setting<?>> settings = new ArrayList<>(feature.settings());
			for (Setting<?> setting : settings) {
				// the sheet a setting sits on is made when first needed, and sets the conditions of its rows then (a Look sheet hides its custom
				// rows while the look follows the theme): made here, so a row it hides is no result (2026-11-29)
				Feature view = feature.viewOf(setting);
				// a page of its own (an overview of sub-pages) shows only its own rows: a setting on none of its sheets is nowhere to be found
				if (view == null && feature.pageSettings() != null && !feature.pageSettings().contains(setting)) {
					continue;
				}
				// nor is one that its page or sheet leaves out (a value behind another row, such as a glow's two switches)
				if ((view != null || feature.outline() != null) && !isShown(view != null ? view : feature, setting)) {
					continue;
				}
				if (!searchable(setting) || inChipsOf(settings, setting) || !listed && !shown.test(setting)) {
					continue;
				}
				String group = view != null ? view.sectionOf(setting) : feature.sectionOf(setting);
				String section = group == null ? "" : group;
				String explanation = setting.description() == null ? "" : setting.description();
				if (matches(words, setting.labelText() + " " + section + " " + explanation + " " + more.apply(setting))) {
					hits.add(new Hit(feature, setting, path(feature, sheet, view, section)));
				}
			}
		}
		return hits;
	}

	private static boolean isShown(Feature page, Setting<?> setting) {
		for (Setting<?> row : page.shownSettings()) {
			if (SheetRows.shows(row, setting)) {
				return true;
			}
		}
		return false;
	}

	private static boolean searchable(Setting<?> setting) {
		return RowGuard.visible(setting) && setting.searchable() && !(setting instanceof FeatureRowSetting || setting instanceof FeatureGroupSetting
			|| setting instanceof FeatureCardsSetting) && !setting.key().equals(SheetRows.SWITCH_KEY);
	}

	/** @return whether a setting is a chip of a row that is itself among the settings: the row is the result, found by its chips' names */
	private static boolean inChipsOf(List<Setting<?>> settings, Setting<?> setting) {
		for (Setting<?> row : settings) {
			if (row instanceof MultiSelectSetting && row != setting && SheetRows.shows(row, setting)) {
				return true;
			}
		}
		return false;
	}

	private static String path(Feature feature, Feature sheet, Feature view, String section) {
		StringBuilder path = new StringBuilder(sheet.nameText());
		if (sheet != feature) {
			path.append(STEP).append(feature.nameText());
		}
		if (view != null) {
			path.append(STEP).append(view.nameText());
		}
		String where = SheetRows.pathOf(section);
		if (!where.isBlank() && (view == null || !where.equals(view.nameText()))) {
			path.append(STEP).append(where);
		}
		return path.toString();
	}

	/** @return whether every word of the query starts a word of the text, ignoring case: "min", "mining" and "skyblock mining" find "SkyBlock Mining" */
	static boolean matches(String[] words, String text) {
		String lower = text.toLowerCase(Locale.ROOT);
		for (String word : words) {
			if (!word.isEmpty() && !startsWord(lower, word)) {
				return false;
			}
		}
		return true;
	}

	private static boolean startsWord(String text, String word) {
		for (int at = text.indexOf(word); at >= 0; at = text.indexOf(word, at + 1)) {
			if (at == 0 || !Character.isLetterOrDigit(text.charAt(at - 1))) {
				return true;
			}
		}
		return false;
	}
}
