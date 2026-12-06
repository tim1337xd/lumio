package dev.tim1337.lumio.config;

import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.api.feature.FeatureView;
import dev.tim1337.lumio.api.setting.AddonSetting;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.ButtonSetting;
import dev.tim1337.lumio.config.setting.KeySetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.config.setting.StringSetting;
import dev.tim1337.lumio.ui.PagePreview;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.tim1337.lumio.ui.PanelTheme;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Base class of every feature of the mod. Settings added in the constructor are persisted automatically and shown on the feature's settings
 * page.
 */
public abstract class Feature implements FeatureView {
	private final String id;
	private final Component name;
	private final Component description;
	// the same texts as plain strings, which menus draw every frame
	private final String nameText;
	private final String descriptionText;
	/** One line of what the feature does, for the feature lists; null to use the description. */
	private String summary;
	private String badge;
	private final List<Setting<?>> settings = new ArrayList<>();
	private final BooleanSetting enabled;
	private final List<Feature> children = new ArrayList<>();
	private Feature parent;
	private int iconRgb = SystemColors.GRAY_RGB;
	private String iconName = "sliders";

	protected Feature(String id, String name, String description, boolean enabledByDefault) {
		this(id, name, description, enabledByDefault, true);
	}

	/** @param hasSwitch whether the feature can be turned off; the switch is shown at the top of its page */
	protected Feature(String id, String name, String description, boolean enabledByDefault, boolean hasSwitch) {
		this.id = id;
		this.name = Component.literal(name);
		this.description = Component.literal(description);
		this.nameText = name;
		this.descriptionText = description;
		this.enabled = new BooleanSetting("enabled", Component.literal("Turned on"), enabledByDefault);
		if (hasSwitch) {
			settings.add(enabled);
		}
	}

	protected <S extends AddonSetting<?>> S add(S setting) {
		// every setting is one of the main mod's, also those an add-on made through the API
		settings.add((Setting<?>) setting);
		if (setting instanceof ButtonSetting button) {
			button.ownedBy(nameText);
		}
		return setting;
	}

	/** @param section title of the settings group this setting belongs to on the feature's page */
	protected <S extends AddonSetting<?>> S add(S setting, String section) {
		((Setting<?>) setting).setSection(section);
		return add(setting);
	}

	/** @param description short plain-language line shown under the setting's name */
	protected <S extends AddonSetting<?>> S add(S setting, String section, String description) {
		setting.setDescription(description);
		return add(setting, section);
	}

	/** Sets the description of an already added setting. */
	protected static <S extends Setting<?>> S describe(S setting, String description) {
		setting.setDescription(description);
		return setting;
	}

	/**
	 * @return settings groups shown after all others on the page: the panel appearance (size, background, theme), which every panel has, comes after
	 *         the settings specific to the panel
	 */
	public Set<String> trailingSections() {
		return Set.of();
	}

	/** @return whether the page shows its groups as tabs, one at a time, instead of as sections under each other: only for a page as long as Menu settings */
	public boolean alwaysTabbed() {
		return false;
	}

	/** @return whether a tab of the page lays its groups out in two columns where the window is wide enough (else in one) */
	public boolean twoColumns(String tab) {
		return false;
	}

	/** @return whether the footer's reset takes back only the settings of the open tab ("Reset this tab") instead of the whole page */
	public boolean resetsByTab() {
		return false;
	}

	// ---------------------------------------------------------------------------------------------- the page's outline

	/** The page as its outline lays it out, see {@link FeaturePage}. */
	private final FeaturePage page = new FeaturePage(this);

	/** Lays the page out as the outline says. Names change here; what is saved stays under its keys. Called once, when the mod's outlines are read. */
	public void useOutline(PageOutline outline) {
		page.use(outline);
	}

	/** @return the setting with a key, also one a feature makes for its page only, such as its Look row; null when there is none */
	public Setting<?> settingOf(String key) {
		for (Setting<?> setting : settings) {
			if (setting.key().equals(key)) {
				return setting;
			}
		}
		return null;
	}

	/** @return the page a feature without a page of its own lives on, as a row there; null for one with a place of its own */
	public Feature homePage() {
		return null;
	}

	/** Says that a page of the sidebar is this feature, not a list that opens it in the settings pane. */
	public void asSidebarPage() {
		page.asSidebarPage();
	}

	/** @return the outline of the page, or null */
	public PageOutline outline() {
		return page.outline();
	}

	/** The group of a feature's keys. */
	public static final String KEYS_GROUP = "Keys";

	/** @return the settings this class added, whatever a subclass's {@link #settings()} shows */
	List<Setting<?>> ownSettings() {
		return settings;
	}

	/** @return the sheet with what is under Advanced */
	public SettingsView pageAdvanced() {
		return page.advanced();
	}

	/** @return the settings shown on the feature's page: all of them, or for a feature with a settings card the card (the rest is under More) */
	public List<Setting<?>> shownSettings() {
		return page.outline() != null ? page.rows() : settings();
	}

	/** @return the sheet or sub-page a setting is shown on, for the search; null for one on the feature's own page */
	public Feature viewOf(Setting<?> setting) {
		return page.viewOf(setting);
	}

	/** @return whether the page has tighter rows and groups, to keep all of it in view as far as it can */
	public boolean compactRows() {
		return false;
	}

	/** @return whether this sub-page lies over its page as a sheet, with a title, a line under it and Done, and not with a path back */
	public boolean isSheet() {
		return false;
	}

	/** @return whether the footer of the settings card offers to copy the element's style to the other HUD panels */
	public boolean copiesStyle() {
		return false;
	}

	/** Copies the element's style (background, glow, theme, depth, see-through) to the other HUD panels. */
	public void copyStyleToOthers() {
	}

	/** Takes the theme of a panel whose style is copied; only what has a theme, and is not a panel, does something. */
	public void takePanelTheme(PanelTheme theme) {
	}

	/** Adds a button at the end of the page that resets every setting on it to its default. */
	protected void addResetButton() {
		add(new ButtonSetting("reset_page", Component.literal("Reset page"), Component.literal("Reset"), false,
			() -> {
				settings.forEach(Setting::reset);
				afterReset();
			}).confirm(), "Reset");
		settingOf("reset_page").visibleWhen(() -> page.outline() == null);
	}

	/** Called after the page's settings were reset, for what depends on them. */
	protected void afterReset() {
	}

	/**
	 * Adds a key of the feature to its settings window, in the Keys group. Called when the key is registered, during mod initialization, which can
	 * be after the feature was created. A key added again for another place (in the world and in menus) stays one row, which acts in both.
	 */
	protected void addKey(KeyMapping mapping, KeySetting.Where where) {
		for (Setting<?> setting : settings) {
			if (setting instanceof KeySetting key && key.mapping() == mapping && key.alsoActs(where)) {
				return;
			}
		}
		add(new KeySetting(mapping, where).ownedBy(nameText), KEYS_GROUP);
		page.forget();
	}

	/** Adds a key that acts only while one menu is open, named as the player knows it: there it is used instead of other keys on the same key. */
	protected void addMenuKey(KeyMapping mapping, String menu) {
		add(new KeySetting(mapping, KeySetting.Where.SCREENS).inMenu(menu).ownedBy(nameText), KEYS_GROUP);
		page.forget();
	}

	/** @return the title at the top of the feature's page; the name in the sidebar may be shorter */
	public String headerTitle() {
		return nameText;
	}

	/** @return a short text in a chip after the page title, such as the version on the home page, or null */
	public String headerChip() {
		return null;
	}

	/** @return the tooltip of the chip after the page title, or null for none */
	public String headerChipTooltip() {
		return null;
	}

	/**
	 * A button in a page's header, right-aligned on the title's line; a primary one is filled with the accent, and it may carry a small dot.
	 *
	 * @param icon    an icon before the text, which stays alone where there is no room for the text; null for none
	 * @param divided whether a thin line parts it from the button after it
	 */
	public record HeaderButton(String text, boolean primary, Runnable action, java.util.function.BooleanSupplier dot, String icon, boolean divided) {
		public HeaderButton(String text, boolean primary, Runnable action) {
			this(text, primary, action, () -> false);
		}

		public HeaderButton(String text, boolean primary, Runnable action, java.util.function.BooleanSupplier dot) {
			this(text, primary, action, dot, null, false);
		}

		/** A button with an icon that gives up its text first. */
		public HeaderButton(String text, String icon, boolean divided, Runnable action) {
			this(text, false, action, () -> false, icon, divided);
		}
	}

	/** @return the buttons in the page's header, such as the changelog on the home page; none by default */
	public List<HeaderButton> headerButtons() {
		return List.of();
	}

	/**
	 * The search leads to one of the feature's settings on its page: a page that draws some settings inside a control of its own (the Waypoints
	 * page's All waypoints) shows that one there.
	 */
	public void reveal(Setting<?> setting) {
	}

	/** Called when the menu leaves the feature's page: another page is shown or the menu closes; such as to end something only tried there. */
	public void pageLeft() {
	}

	/** @return the live preview the menu draws beside the feature's page, or null for none */
	public PagePreview preview() {
		return null;
	}

	/** Sets the color of the feature's icon in the page list. */
	protected void iconRgb(int rgb) {
		this.iconRgb = rgb;
	}

	/** Sets the feature's icon in the page list. */
	protected void iconName(String name) {
		this.iconName = name;
	}

	public String iconName() {
		return iconName;
	}

	/**
	 * Shows a child feature on this feature's page: its settings appear there in groups, and it gets no page of its own. This feature is on while one
	 * of its parts is; switched off and on again, it brings back the parts that were on.
	 */
	protected void addChild(Feature child) {
		if (partsToBringBack == null) {
			partsToBringBack = new StringSetting(PARTS_KEY, Component.literal("Parts that were on"), "", false);
			partsToBringBack.visibleWhen(() -> false);
			partsToBringBack.hideFromSearch();
			partsToBringBack.hideFromRecent();
			settings.add(partsToBringBack);
		}
		child.parent = this;
		children.add(child);
		child.enabled.whenSet(() -> partSwitched(child));
	}

	/** The key under which a feature made of parts saves which of them were on when it was switched off. */
	public static final String PARTS_KEY = "parts_on";
	private static final String PART_SEPARATOR = ",";
	/**
	 * The ids of the parts that were on when this feature was switched off as a whole; empty while it is on, and once a part was switched by itself.
	 * Null for a feature without parts. Never shown, but saved and shared as the switches are.
	 */
	private StringSetting partsToBringBack;
	/** Whether the parts are switched together now, by this feature's own switch. */
	private boolean switchingParts;
	/** Whether the saved values are read now. */
	private boolean loading;

	/**
	 * A part was switched by itself: what was on before no longer counts. One that is read as off may come after this feature's own values, which say what
	 * to bring back, so it leaves them.
	 */
	private void partSwitched(Feature part) {
		if (!switchingParts && (part.enabled.get() || !part.loading)) {
			bringBackLater("");
		}
	}

	private void bringBackLater(String parts) {
		if (!partsToBringBack.get().equals(parts)) {
			partsToBringBack.set(parts);
		}
	}

	private boolean anyPartSwitchedOn() {
		for (Feature part : children) {
			if (part.enabled.get()) {
				return true;
			}
		}
		return false;
	}

	/** Switches the parts off and remembers which were on, or brings those back: all of them when nothing is remembered. */
	private void switchParts(boolean on) {
		List<String> remembered = List.of(partsToBringBack.get().split(PART_SEPARATOR));
		boolean all = children.stream().noneMatch(part -> remembered.contains(part.id()));
		String wereOn = children.stream().filter(part -> part.enabled.get()).map(Feature::id).collect(Collectors.joining(PART_SEPARATOR));
		switchingParts = true;
		try {
			for (Feature part : children) {
				part.enabled.set(on && (all || remembered.contains(part.id())));
			}
		} finally {
			switchingParts = false;
		}
		bringBackLater(on ? "" : wereOn);
	}

	/** @return what puts the feature's switch back as it is now; for one made of parts each part's, and what it would bring back */
	Runnable switchesAsNow() {
		if (children.isEmpty()) {
			boolean on = enabled.get();
			return () -> enabled.set(on);
		}
		String remembered = partsToBringBack.get();
		Map<Feature, Boolean> parts = new LinkedHashMap<>();
		children.forEach(part -> parts.put(part, part.enabled.get()));
		return () -> {
			parts.forEach(Feature::setOwnSwitch);
			bringBackLater(remembered);
		};
	}

	/** @return whether a setting says what is on (the switch, or the parts to bring back) rather than how the feature is set up */
	public boolean isSwitch(Setting<?> setting) {
		return setting == enabled || setting == partsToBringBack;
	}

	public Feature parent() {
		return parent;
	}

	private boolean listed = true;

	/** Removes the feature from the page list; it is opened from the feature list instead, with its settings in a separate window. */
	public void unlist() {
		listed = false;
	}

	/** @return whether the feature has its own page in the menu's sidebar */
	public boolean isListed() {
		return listed && parent == null;
	}

	/** @return title of the group a setting is shown in; pages that show settings of other features assign their own groups */
	public String sectionOf(Setting<?> setting) {
		String group = page.groupOf(setting);
		return group != null ? group : setting.section();
	}

	public boolean isChild() {
		return parent != null;
	}

	public List<Feature> children() {
		return children;
	}

	public int iconRgb() {
		return iconRgb;
	}

	public String id() {
		return id;
	}

	public Component name() {
		return name;
	}

	public Component description() {
		return description;
	}

	/** @return the name as plain text */
	public String nameText() {
		return nameText;
	}

	/** @return the description as plain text: the line under a page's title, and in the feature lists where there is no summary */
	public String descriptionText() {
		return descriptionText;
	}

	/** The settings shown on the feature's card where its page shows cards; empty for a row. */
	private java.util.List<dev.tim1337.lumio.config.setting.Setting<?>> cardSettings = java.util.List.of();

	public java.util.List<dev.tim1337.lumio.config.setting.Setting<?>> cardSettings() {
		return cardSettings;
	}

	public void cardSettings(java.util.List<dev.tim1337.lumio.config.setting.Setting<?>> settings) {
		cardSettings = java.util.List.copyOf(settings);
	}

	/** Sets the one-line summary shown in the feature lists: what the feature does, never its settings or state. */
	protected void summary(String text) {
		this.summary = text;
	}

	/** Sets a short badge after the name in the feature lists (the floor or phase a feature is for). */
	protected void badge(String text) {
		this.badge = text;
	}

	/** @return the badge after the name in the feature lists, or null for none */
	public String badge() {
		return badge;
	}

	private String searchWords = "";

	/**
	 * Words the menu's search also finds the feature by, besides its name: what players call it elsewhere, or called it before a rename
	 * ("toast" for the pop-ups). Never shown.
	 */
	public void searchWords(String words) {
		searchWords = words == null ? "" : words;
	}

	/** @return the extra words the search finds the feature by, or an empty text */
	public String searchWordsText() {
		return searchWords;
	}

	private String pageGroup;

	/**
	 * Names the group the feature is listed under on its page, when that page is long enough to be split into named groups (see
	 * {@code PageGroups}): "Items and inventory". Declared in the feature's definition; a short page ignores it.
	 */
	public void pageGroup(String name) {
		pageGroup = name;
	}

	/** @return the group the feature declared for its page's list, or null */
	public String pageGroupName() {
		return pageGroup;
	}

	/** The words of the tag a feature (or a page's tab) that is still being tested carries, and their short form where there is little room. */
	public static final String WORK_IN_PROGRESS = "Work in progress";
	public static final String WORK_IN_PROGRESS_SHORT = "WIP";
	private boolean workInProgress;

	/**
	 * Flags the feature as work in progress: a small tag after its name in the feature lists and the search results says so. It changes nothing
	 * about what the feature does or whether it is on. One line in the feature's definition; taking the line out takes the tag away.
	 */
	public void workInProgress() {
		workInProgress = true;
	}

	/** @return whether the feature is flagged as work in progress, by itself or through the tab of its page */
	public boolean isWorkInProgress() {
		return workInProgress;
	}

	/** @return the one-line summary for the feature lists, or the description if the feature has none */
	public String summary() {
		return summary != null ? summary : descriptionText;
	}

	public List<Setting<?>> settings() {
		return settings;
	}

	/**
	 * @return the settings a page that shows this feature's settings lists, in their order: all of them by default; a feature whose page shows only
	 *         a few and opens the rest in windows of their own gives those
	 */
	public List<Setting<?>> pageSettings() {
		return settings();
	}

	/**
	 * @return whether the feature's settings are laid out by an outline: on a page of the sidebar that is this feature, it has its header with icon and switch
	 */
	public boolean ownPage() {
		return page.outline() != null;
	}

	public boolean isSwitchable() {
		return settings.contains(enabled) || !children.isEmpty();
	}

	/** Toggles the feature, as {@link #setEnabled} does. @return whether it is enabled afterwards */
	public boolean toggle() {
		boolean on = children.isEmpty() ? !enabled.get() : !anyPartSwitchedOn();
		setEnabled(on);
		return on;
	}

	/**
	 * Enables or disables the feature. One made of parts is on while any of them is: disabling it switches all of them off, and enabling it again brings
	 * back those that were on, or all of them when none is remembered. One that is already as wanted stays as it is.
	 */
	public void setEnabled(boolean on) {
		if (children.isEmpty()) {
			enabled.set(on);
		} else if (on != anyPartSwitchedOn()) {
			switchParts(on);
		}
	}

	/** @return this feature's own switch as saved, without the master switch over it; for putting switches back exactly */
	boolean ownSwitch() {
		return enabled.get();
	}

	void setOwnSwitch(boolean on) {
		enabled.set(on);
	}

	public boolean isEnabled() {
		return enabled.get() && (master == null || master.get());
	}

	/** @return whether the feature is on, as its switch shows it: a feature made of parts is on while any part is */
	public boolean isAnyOn() {
		if (children.isEmpty()) {
			return isEnabled();
		}
		for (Feature part : children) {
			if (part.isEnabled()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Resets every setting of the feature and its parts to its default, including its keys, except the switches that turn them on: the feature
	 * stays on or off.
	 */
	public void resetSettings() {
		resetSettingsOf(this);
		for (Feature part : children) {
			resetSettingsOf(part);
		}
		afterReset();
	}

	private static void resetSettingsOf(Feature feature) {
		for (Setting<?> setting : feature.settings) {
			KeySetting key = KeySetting.in(setting);
			if (key != null) {
				key.resetKey(); // keys are left alone by other resets, see KeySetting.reset
			} else if (!feature.isSwitch(setting)) {
				setting.reset();
			}
		}
	}

	/** @return how many settings of the feature and its parts differ from their defaults, not counting the switches that turn them on */
	/** Resets this feature's settings that the test picks (keys excepted, as in {@link #resetSettings()}), then what follows a reset. */
	public void resetSettings(java.util.function.Predicate<Setting<?>> which) {
		for (Setting<?> setting : settings) {
			if (!isSwitch(setting) && !(setting instanceof KeySetting) && which.test(setting)) {
				setting.reset();
			}
		}
		afterReset();
	}

	/** @return how many of this feature's settings that the test picks differ from their defaults (the open tab's, for its reset) */
	public int changedSettings(java.util.function.Predicate<Setting<?>> which) {
		int count = 0;
		for (Setting<?> setting : settings) {
			if (!isSwitch(setting) && which.test(setting) && !setting.isDefault()) {
				count++;
			}
		}
		return count;
	}

	public int changedSettings() {
		int count = changedSettingsOf(this);
		for (Feature part : children) {
			count += changedSettingsOf(part);
		}
		return count;
	}

	private static int changedSettingsOf(Feature feature) {
		int count = 0;
		for (Setting<?> setting : feature.settings) {
			if (!feature.isSwitch(setting) && !setting.isDefault()) {
				count++;
			}
		}
		return count;
	}

	/** @return whether the settings always open in a separate window instead of inline on the page, however few there are */
	public boolean ownWindow() {
		return false;
	}

	/** The master switch of the page this feature is on (an add-on's, such as SkyBlock's): while it is off, the feature is off; or null. */
	private BooleanSetting master;

	/** Puts the feature, and its parts, under a page's master switch. */
	public void underMaster(BooleanSetting master) {
		this.master = master;
		children.forEach(child -> child.underMaster(master));
	}

	/** @return whether the feature is under a page's master switch */
	public boolean hasMaster() {
		return master != null;
	}

	public JsonObject save() {
		JsonObject json = new JsonObject();
		for (Setting<?> setting : settings) {
			JsonElement value = setting.save();
			if (value != null) {
				json.add(setting.key(), value);
			}
		}
		return json;
	}

	public void load(JsonObject json) {
		loading = true;
		try {
			for (Setting<?> setting : settings) {
				// a value that cannot be read keeps its default; the other settings still load
				try {
					setting.load(json.get(setting.key()));
				} catch (RuntimeException e) {
					Logs.warn("Could not load the setting {} of {}, it keeps its default", setting.key(), id(), e);
				}
			}
		} finally {
			loading = false;
		}
	}
}
