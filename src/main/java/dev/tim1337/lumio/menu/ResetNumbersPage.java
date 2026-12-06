package dev.tim1337.lumio.menu;

import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.api.experimental.ui.ResetNumbers;
import dev.tim1337.lumio.config.SettingsView;
import dev.tim1337.lumio.config.setting.ButtonSetting;
import dev.tim1337.lumio.config.setting.NoteSetting;
import dev.tim1337.lumio.config.setting.PageLinkSetting;
import dev.tim1337.lumio.config.setting.ResetLineSetting;
import dev.tim1337.lumio.config.setting.Setting;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The window "Reset numbers" ({@link ResetNumbers}): one line per tracker with a button for the session, today and all time, each showing the number
 * it clears, and under "Saved" what has one button. It lies over the page or sheet it was opened from. Nothing in it is a setting or saved.
 */
public final class ResetNumbersPage {
	private static final String TRACKERS = "Trackers";
	private static final String SAVED = "Saved";
	/** An untitled group: a title of a space, as on the Music page. */
	private static final String GROUP_NOTE = " ";
	/** The group of what clears much at once, at the very end: untitled as well. */
	private static final String GROUP_ALL = "  ";
	/** The key of the first such button's row, for showing it when the window is opened for it. */
	public static final String RESET_ALL_KEY = "reset_all_0";
	private static final String NOTE = "Click a number to set it to zero. It asks once more.";
	/** What the rows were called that the window took the place of. */
	private static final String OLD_NAMES = "start over reset session today all time delete clear";

	private static SettingsView view;
	/** How many lines the window was made with: it is made again when an add-on registered more. */
	private static int lines = -1;

	private ResetNumbersPage() {
	}

	/** @return the window, made when it is first opened */
	public static SettingsView view() {
		List<ResetNumbers.Tracker> trackers = ResetNumbers.trackers();
		List<ResetNumbers.Saved> saved = ResetNumbers.saved();
		List<ResetNumbers.ResetAll> all = ResetNumbers.resetAll();
		if (view == null || lines != trackers.size() + saved.size() + all.size()) {
			lines = trackers.size() + saved.size() + all.size();
			List<SettingsView.Group> groups = new ArrayList<>();
			if (!trackers.isEmpty()) {
				List<Setting<?>> rows = new ArrayList<>();
				rows.add(ResetLineSetting.titles("reset_titles"));
				for (ResetNumbers.Tracker tracker : trackers) {
					rows.add(new ResetLineSetting("reset_tracker_" + rows.size(), tracker));
				}
				groups.add(new SettingsView.Group(TRACKERS, rows));
			}
			if (!saved.isEmpty()) {
				List<Setting<?>> rows = new ArrayList<>();
				for (ResetNumbers.Saved each : saved) {
					ButtonSetting row = new ButtonSetting("reset_saved_" + rows.size(), Component.literal(each.name()), Component.literal(each.button()), true,
						each.clear()).confirm(ButtonSetting.CLICK_AGAIN);
					if (each.note() != null) {
						row.setDescription(each.note());
					}
					rows.add(row);
				}
				groups.add(new SettingsView.Group(SAVED, rows));
			}
			if (!trackers.isEmpty()) {
				groups.add(new SettingsView.Group(GROUP_NOTE, List.of(new NoteSetting("reset_note", NOTE))));
			}
			if (!all.isEmpty()) {
				List<Setting<?>> rows = new ArrayList<>();
				for (ResetNumbers.ResetAll each : all) {
					ButtonSetting row = new ButtonSetting("reset_all_" + rows.size(), Component.literal(each.name()), Component.literal(each.button()), true,
						each.clear()).confirm(each.question());
					if (each.note() != null) {
						row.setDescription(each.note());
					}
					rows.add(row);
				}
				groups.add(new SettingsView.Group(GROUP_ALL, rows));
			}
			view = new SettingsView("reset_numbers", ResetNumbers.TITLE, "", "reset", SystemColors.RED_RGB, groups).asSheet().fullWidth().withoutFooter();
		}
		return view;
	}

	/** @return the row of the first button that clears much at once, or null without one: shown when the window is opened for it */
	public static Setting<?> resetAllRow() {
		return view().settings().stream().filter(setting -> setting.key().equals(RESET_ALL_KEY)).findFirst().orElse(null);
	}

	/** @return a quiet row that opens the window, for the end of a feature's sheet */
	public static PageLinkSetting link(String text) {
		PageLinkSetting link = PageLinkSetting.quiet(ResetNumbers.LINK_KEY, text, ResetNumbers.TITLE, ResetNumbersPage::view);
		// the settings search names the row after where it leads
		link.rename(ResetNumbers.TITLE);
		return link;
	}

	/** @return what the settings search finds the window by besides its name: its lines, and what the rows were called before */
	static String searchWords() {
		StringBuilder words = new StringBuilder(OLD_NAMES);
		ResetNumbers.trackers().forEach(tracker -> words.append(' ').append(tracker.name()));
		ResetNumbers.saved().forEach(saved -> words.append(' ').append(saved.name()));
		return words.toString();
	}
}
