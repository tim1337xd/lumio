package dev.tim1337.lumio.api;

import dev.tim1337.lumio.api.feature.AddonFeature;
import dev.tim1337.lumio.api.feature.AddonPage;
import dev.tim1337.lumio.api.feature.AddonPanel;
import dev.tim1337.lumio.api.setting.SettingFactory;

import com.google.gson.JsonObject;

import java.util.function.Consumer;

/**
 * What an add-on registers while it is initialized ({@link LumioAddon#onInitialize}). Everything is collected once, at the start of the
 * game; registering later is not possible. Features and pages keep the order they are registered in.
 */
public interface AddonContext {
	/** @return the factory of settings for the add-on's features */
	SettingFactory settings();

	/** @return the add-on being initialized */
	AddonInfo addon();

	/** Registers a feature; its settings are saved in the add-on's own settings file. @return the feature, for a constant */
	<F extends AddonFeature> F registerFeature(F feature);

	/**
	 * Registers a step on the add-on's saved settings, run before any feature reads them, so values can move to another feature or key, or change
	 * their form. It runs on everything settings come in by: the settings file, a config saved in Configs and one that is imported, so an old
	 * config of any of them keeps its values.
	 * <p>The step gets an object with one section per feature id and changes it in place. It sees the add-on's own features and sections no feature has any
	 * more (a feature that is gone), never those of Lumio or of another add-on, and a config may hold only some of them. It runs at every start
	 * and more than once, also on settings it already changed or that a newer version saved: take the old key out, and leave a value that is there under the new key. If it
	 * throws, nothing of it is kept.
	 * <p>Before the first save after a step changed something, Lumio keeps the settings file as it was beside it, once per name.
	 *
	 * @param name what the step is for, in lower case ("diana-page"); part of the kept file's name, so never reuse one
	 * @since 1.37.0
	 */
	void registerSettingsUpgrade(String name, Consumer<JsonObject> step);

	/** Registers a sidebar page and its sub-pages, listed after the Interface page; their features must be registered before. */
	void registerPage(AddonPage page);

	/** Registers an element of the HUD for the HUD editor, listed in a group of its own ("SkyBlock"). */
	void registerHud(AddonPanel panel, String group);

	/** Registers where the player is, in the world the add-on knows. */
	void registerLocation(LocationProvider provider);

	/** Registers a reader of chat messages and the action bar. */
	void registerChatListener(ChatListener listener);

	/** Registers outlines for entities. */
	void registerHighlighter(EntityHighlighter highlighter);

	/** Registers entries for the game's command suggestions. */
	void registerSuggestions(SuggestionProvider provider);

	/** Registers hooks into the game's container screens. */
	void registerScreenHooks(ScreenHooks hooks);

	/** Registers the values of info bar segments. */
	void registerInfoValues(InfoValueProvider provider);

	/** Registers values for the status bars, read from the action bar. */
	void registerStatusValues(StatusValueProvider provider);

	/** Registers the reading of the tab list's info columns as cards. */
	void registerTabCards(TabCardProvider provider);

	/** Registers simulations and moments for the HUD editor. */
	void registerSimulator(HudSimulator simulator);

	/** Registers the add-on's part of the feature sets on the Configs page. */
	void registerFeatureSets(FeatureSetProvider provider);

	/** Registers the add-on's part of the first setup ("How you play"). */
	void registerSetup(SetupProvider provider);

	/** Registers the features that fit where the player is, for the Home page's "You are in" card. */
	void registerPlaceFeatures(PlaceFeatureProvider provider);

	/** Registers the scoreboard's lines in the add-on's world. */
	void registerScoreboard(ScoreboardProvider provider);

	/** Registers a tab of the chat. */
	void registerChatTab(ChatTabProvider provider);

	/** Registers lines for the tooltips of items, in the one block Lumio adds to what the game sends. */
	void registerTooltipLines(TooltipLineProvider provider);

	/** Registers a column of items in the restyled inventory, next to the player. */
	void registerInventoryColumn(InventoryColumn column);

	/** Registers the color of the block outline for blocks the add-on cares about. */
	void registerBlockTint(BlockTint tint);

	/**
	 * Registers lines that describe what the add-on read (for help with problems), shown by {@code /lumio <name>}.
	 *
	 * @param name  the command word, in lower case ("skyblock")
	 * @param lines makes the lines when the command runs
	 */
	void registerDiagnostics(String name, java.util.function.Supplier<java.util.List<String>> lines);
}
