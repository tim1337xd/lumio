package dev.tim1337.lumio.config;

import dev.tim1337.lumio.api.setting.AddonSetting;
import dev.tim1337.lumio.config.setting.MultiSelectSetting;
import dev.tim1337.lumio.config.setting.Setting;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * A sub-page over a part of a feature's settings, in groups of its own, such as the music settings the music page keeps out of sight or a HUD
 * element's More. It is not a feature of its own: the settings belong to their feature and are saved there, so this saves nothing.
 */
public final class SettingsView extends Feature {
	/** A group of the window: its title and its settings, in order. */
	public record Group(String title, List<Setting<?>> settings) {
	}

	/** @return a group of settings, also of settings an add-on made through the API */
	public static Group group(String title, List<? extends AddonSetting<?>> settings) {
		List<Setting<?>> own = new ArrayList<>(settings.size());
		for (AddonSetting<?> setting : settings) {
			own.add((Setting<?>) setting);
		}
		return new Group(title, own);
	}

	private final List<Setting<?>> shown = new ArrayList<>();
	private final Map<Setting<?>, String> groups = new IdentityHashMap<>();

	public SettingsView(String id, String name, String description, String icon, int rgb, List<Group> content) {
		super(id, name, description, true, false);
		iconName(icon);
		iconRgb(rgb);
		for (Group group : content) {
			for (Setting<?> setting : group.settings()) {
				shown.add(setting);
				groups.put(setting, group.title());
			}
		}
	}

	private boolean sheet;

	/** Makes it lie over its page as a sheet. */
	public SettingsView asSheet() {
		sheet = true;
		return this;
	}

	private boolean fullWidth;

	/** Gives it the whole width: the preview of the page it was opened from, which it has nothing to do with, does not stand beside it. */
	public SettingsView fullWidth() {
		fullWidth = true;
		return this;
	}

	public boolean isFullWidth() {
		return fullWidth;
	}

	private boolean footer = true;

	/**
	 * Leaves out the settings footer ("All at their defaults" and its Reset) in its window, for one whose rows are no settings (Reset numbers): its
	 * Reset would reset nothing there.
	 */
	public SettingsView withoutFooter() {
		footer = false;
		return this;
	}

	/** @return whether its window has the settings footer, as settings windows have */
	public boolean hasFooter() {
		return footer;
	}

	@Override
	public boolean isSheet() {
		return sheet;
	}

	@Override
	public boolean compactRows() {
		return sheet;
	}

	@Override
	public List<Setting<?>> settings() {
		return shown;
	}

	@Override
	public String sectionOf(Setting<?> setting) {
		return groups.get(rowOf(setting));
	}

	/** @return whether a setting is on the page, as a row or as one of a row's chips */
	public boolean shows(Setting<?> setting) {
		return rowOf(setting) != null;
	}

	/** @return the row that shows a setting: its own, or the chips it is one of; null when it is not on the page */
	private Setting<?> rowOf(Setting<?> setting) {
		if (groups.containsKey(setting)) {
			return setting;
		}
		for (Setting<?> row : shown) {
			if (row instanceof MultiSelectSetting chips && chips.options().contains(setting)) {
				return row;
			}
		}
		return null;
	}

	@Override
	public JsonObject save() {
		return new JsonObject();
	}

	@Override
	public void load(JsonObject json) {
	}
}
