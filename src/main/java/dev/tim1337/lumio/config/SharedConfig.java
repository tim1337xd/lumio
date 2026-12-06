package dev.tim1337.lumio.config;

import dev.tim1337.lumio.hud.PanelLook;
import dev.tim1337.lumio.config.setting.FloatSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.features.visual.world.HeldItemTransformFeature;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Settings as text to share, back up and import: which settings are never shared, the export and import of the features' settings by part, the
 * HUD layout fitted to this screen, and the compressed text form. The features and the settings file are {@link FeatureManager}'s.
 */
public final class SharedConfig {
	private static final Gson GSON = ConfigFiles.GSON;
	/** Writes JSON on one line, for text that is shared or compared and not read in a file. */
	private static final Gson COMPACT = new Gson();

	private SharedConfig() {
	}

	/**
	 * Settings that are never shared, as {@code feature.key}: private data (tokens, account ids, other players' names) and state the game fills in
	 * by itself (pets seen, ...). Each with its feature, so a new setting of the same name elsewhere is shared as usual.
	 */
	private static final Set<String> NOT_SHARED = Set.of("music.cider_token", "music.spotify_client_id", "pet_hud.pets", "pet_hud.last_pet", "pet_hud.pets_of_profiles",
		"pet_hud.pet_icons", "configs.load_parts", "configs.active_config", "configs.config_colors", "configs.loaded_print", "configs.own_configs",
		// other players' names: the player carried in carry mode, and the party commands' whitelist and blocked players
		"slayer_phase.carry_name", "party_commands.whitelist", "party_commands.blocked",
		// the last server is private, and a foreign config must not be able to point the Rejoin button at another server
		"menus.last_server_name", "menus.last_server_ip", "keep_server_packs.saved_packs", "mining_ability.learned_cooldown_ms", "hotm_tree_hud.hotm_tree",
		"farming_hud.chosen_vinyl",
		// what the sky quality Auto measured belongs to this computer
		"sky.auto_quality",
		// state observed in game (profits, worn equipment, mineshaft pity, sea creatures) belongs to the player and changes while playing; it is not a setting
		"mining_profit.profit", "farming_profit.profit", "slayer_profit.profit", "slayer_profit.slayers", "fishing_profit.profit", "experiment_profit.profit",
		"dragon_profit.profit", "corpse_profit.profit", "equipment_hud.items", "mineshaft_pity.last_mineshaft", "mineshaft_pity.total", "mineshaft_pity.widget_seen",
		"sea_creatures.total", "item_list.favorites", "borderless.borderless_active",
		// where the menu window is belongs to this screen
		"menu.menu_window_x", "menu.menu_window_y", "menu.menu_window_size", "menu.menu_pane_floating", "menu.menu_pane_x", "menu.menu_pane_y", "menu.whats_new_seen",
		"menu.start_notice_hidden");
	/** A feature whose id starts so is a debugging tool (the Debug log, a debug tool's): none of it is shared, so a config never turns one on. */
	private static final String DEBUG_PREFIX = "debug_";

	/** Upper limit for decoded settings; real settings are a few tens of kilobytes. */
	private static final int MAX_SETTINGS_BYTES = 2 * 1024 * 1024;
	/** Upper limit for settings text as it is pasted or read (encoded or plain JSON): longer text is no config and is not even parsed. */
	static final int MAX_TEXT_CHARS = 2 * MAX_SETTINGS_BYTES;
	/** The longest text value a config may set: every text setting is a short line; a longer value is left out of an import. */
	static final int MAX_IMPORTED_TEXT_CHARS = 4096;

	/** What a setting held back from a config someone else shared does, as the load question names it. */
	public enum Held {
		/** Decides whether or what a feature sends by itself (chat messages, commands). */
		SENDS("sends by itself"),
		/** Decides whether a feature changes, adds or blocks what the player's own clicks and keys send (the named exceptions for Hypixel). */
		CLICKS("acts on your clicks");

		public final String label;

		Held(String label) {
			this.label = label;
		}
	}

	/** In {@link #HOLDS}: every setting of the feature. */
	private static final String ALL = "*";
	/**
	 * Settings that a config someone else shared changes only when the player chose so after seeing them listed: of the features that send by
	 * themselves (what decides what they send) and of those that act on the player's own clicks and keys (the exceptions for Hypixel), each with its
	 * feature's switch. So loading such a config never starts sending anything, or changes what a click sends, unseen. Module keys need no entry:
	 * they live in the game's options, never in a config. The SkyBlock add-on's ids, as the never-shared list names them.
	 */
	private static final Map<String, Map<String, Held>> HOLDS = Map.ofEntries(
		Map.entry("party_commands", keys(Held.SENDS, ALL)), Map.entry("dungeon_auto_requeue", keys(Held.SENDS, ALL)),
		Map.entry("dungeon_announcements", keys(Held.SENDS, ALL)), Map.entry("dungeon_invincibility", keys(Held.SENDS, "announce")),
		Map.entry("fishing_alerts", keys(Held.SENDS, "share", "share_coords", "share_text")), Map.entry("diana", keys(Held.SENDS)),
		Map.entry("diana_rare_drops", keys(Held.SENDS, "tell_party", "tell_drops", "b2b_party")),
		Map.entry("diana_rare_mobs", Map.of("share_mobs", Held.SENDS, "sphinx_click", Held.CLICKS)),
		Map.entry("storage_overlay", keys(Held.CLICKS)), Map.entry("wardrobe_overlay", keys(Held.CLICKS)), Map.entry("dungeon_leap", keys(Held.CLICKS, "keys")),
		Map.entry("dungeon_terminals", keys(Held.CLICKS, "middle_click", "block_wrong_clicks", "first_click")),
		Map.entry("dungeon_f7_devices", keys(Held.CLICKS, "block_arrow_align", "block_lights", "block_simon_says")),
		Map.entry("experiments", keys(Held.CLICKS, "block_wrong_clicks")), Map.entry("slot_binds", keys(Held.CLICKS)),
		Map.entry("loadout_keys", keys(Held.CLICKS, "hotbar_keys")), Map.entry("inventory_buttons", keys(Held.CLICKS)),
		Map.entry("mouse_lock", keys(Held.CLICKS, "auto_lock")));

	private static Map<String, Held> keys(Held kind, String... keys) {
		Map<String, Held> held = new java.util.HashMap<>();
		for (String key : keys) {
			held.put(key, kind);
		}
		return Map.copyOf(held);
	}

	/** Prefix of encoded settings text: the format version. */
	private static final String PREFIX = "LUMIO1:";

	/**
	 * @param feature the feature's id, or null for a value that belongs to none
	 * @return whether a setting is private to the player (a token, observed game state) or a debugging tool's, so configs neither export nor overwrite it
	 */
	public static boolean isPrivate(String feature, String key) {
		return feature != null && (feature.startsWith(DEBUG_PREFIX) || NOT_SHARED.contains(feature + "." + key));
	}

	/**
	 * @return what a setting does that a config someone else shared changes only when the player chose so ({@link #HOLDS}: the switch of a listed
	 *         feature, or one of its listed settings), or null for an ordinary setting
	 */
	public static Held held(Feature feature, Setting<?> setting) {
		Map<String, Held> keys = HOLDS.get(feature.id());
		if (keys == null) {
			return null;
		}
		Held kind = keys.getOrDefault(ALL, keys.get(setting.key()));
		if (kind == null && feature.isSwitch(setting)) {
			kind = keys.containsValue(Held.SENDS) || keys.isEmpty() && SENDS_BY_SWITCH.contains(feature.id()) ? Held.SENDS : Held.CLICKS;
		}
		return kind;
	}

	/** Listed features without settings of their own in the list whose switch alone starts sending (the Diana parts send only under it). */
	private static final Set<String> SENDS_BY_SWITCH = Set.of("diana");

	/** Takes the private settings of a feature out of its saved values. */
	private static void removePrivate(String feature, JsonObject json) {
		json.keySet().removeIf(key -> isPrivate(feature, key));
	}

	/** @return all shareable settings as one line of text: compressed and Base64-encoded, so it is short and not plain JSON */
	public static String exportText() {
		return exportText(ConfigPart.all());
	}

	/** @return the shareable settings of the given parts only, as {@link #exportText()} writes them, such as the colors for a backup of them */
	public static String exportText(Set<ConfigPart> parts) {
		JsonObject root = new JsonObject();
		root.addProperty(ConfigUpgrade.VERSION_KEY, ConfigUpgrade.VERSION);
		for (Feature feature : FeatureManager.features()) {
			JsonObject json = feature.save();
			removePrivate(feature.id(), json);
			if (parts.size() < ConfigPart.values().length) {
				for (var setting : feature.settings()) {
					if (!parts.contains(ConfigPart.of(feature, setting.key(), setting))) {
						json.remove(setting.key());
					}
				}
			}
			if (!json.isEmpty()) {
				root.add(feature.id(), json);
			}
		}
		// store the GUI size the HUD positions refer to, so they can be fitted when the config is loaded on another screen
		int[] screen = parts.contains(ConfigPart.LAYOUT) ? guiScreen() : null;
		if (screen != null) {
			JsonObject size = new JsonObject();
			size.addProperty("w", screen[0]);
			size.addProperty("h", screen[1]);
			root.add(SCREEN_KEY, size);
		}
		return encode(COMPACT.toJson(root));
	}

	/** Key under which a config stores the GUI size it was made on. */
	private static final String SCREEN_KEY = "_screen";
	/** Key under which a saved config keeps where it came from and when, see {@link ConfigStore}; it is not a setting. */
	public static final String META_KEY = "_meta";

	/** The screen size in GUI units unit tests apply configs on, which have no game window; null in the game. */
	static int[] screenForTests;

	/** @return the current screen size in GUI units (which depend on resolution and GUI scale), or null */
	private static int[] guiScreen() {
		if (screenForTests != null) {
			return screenForTests;
		}
		try {
			var window = Minecraft.getInstance().getWindow();
			int w = window.getGuiScaledWidth();
			int h = window.getGuiScaledHeight();
			return w > 0 && h > 0 ? new int[]{w, h} : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	/**
	 * Fits the HUD layout of a config made on another screen to this one. Elements are placed from an anchor (an edge, a corner or the center) at
	 * a distance in GUI units, and sized in GUI units, which follow the GUI scale like the game's own HUD: so they stay as they are, also
	 * where they overlap or reach past this screen. Sizes are never stretched: that made a
	 * layout from a small screen huge on a large one. Only what has no anchor, the music window's top left, moves with the screen's size.
	 */
	private static void fitLayout(JsonObject root, Feature feature, JsonObject wanted) {
		if (!root.has(SCREEN_KEY) || !root.get(SCREEN_KEY).isJsonObject() || feature instanceof HeldItemTransformFeature) {
			return;
		}
		int[] now = guiScreen();
		JsonObject from = root.getAsJsonObject(SCREEN_KEY);
		if (now == null || !from.has("w") || !from.has("h")) {
			return;
		}
		double oldW = from.get("w").getAsDouble();
		double oldH = from.get("h").getAsDouble();
		if (oldW < 50 || oldH < 50 || oldW == now[0] && oldH == now[1]) {
			return;
		}
		double rx = now[0] / oldW;
		double ry = now[1] / oldH;
		for (var setting : feature.settings()) {
			JsonElement value = wanted.get(setting.key());
			if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
				|| ConfigPart.of(feature, setting.key(), setting) != ConfigPart.LAYOUT) {
				continue;
			}
			if (!ConfigPart.UNANCHORED_KEYS.contains(setting.key())) {
				continue;
			}
			double ratio = switch (ConfigPart.axisOf(setting.key())) {
				case 'x' -> rx;
				case 'y' -> ry;
				default -> 1.0;
			};
			if (ratio != 1.0) {
				double fitted = value.getAsDouble() * ratio;
				if (setting instanceof FloatSetting number) {
					fitted = Math.max(number.min(), Math.min(number.max(), fitted));
				}
				wanted.addProperty(setting.key(), fitted);
			}
		}
	}

	/** Encodes settings JSON as gzip + Base64, behind the format prefix. */
	public static String encode(String json) {
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			try (GZIPOutputStream zip = new GZIPOutputStream(bytes)) {
				zip.write(json.getBytes(StandardCharsets.UTF_8));
			}
			return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** @return the JSON of text made by {@link #encode}, or the text itself when it already is plain JSON (a hand-made config) */
	public static String decode(String text) {
		if (text == null || text.length() > MAX_TEXT_CHARS) {
			// longer than any config: not parsed at all, so a huge paste or file cannot fill the memory
			return "";
		}
		String trimmed = text.strip();
		if (!trimmed.startsWith(PREFIX)) {
			return trimmed;
		}
		try {
			byte[] packed = Base64.getUrlDecoder().decode(trimmed.substring(PREFIX.length()).replaceAll("\\s", ""));
			try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
				// reject text that decompresses to more than real settings ever are: a few bytes can expand to gigabytes (zip bomb) and
				// exhaust the game's memory
				byte[] unpacked = zip.readNBytes(MAX_SETTINGS_BYTES + 1);
				if (unpacked.length > MAX_SETTINGS_BYTES) {
					return "";
				}
				return new String(unpacked, StandardCharsets.UTF_8);
			}
		} catch (IOException | IllegalArgumentException e) {
			return "";
		}
	}

	/** @return the settings of a text as plain JSON without never-shared keys, for comparing two configs */
	public static String comparable(String text) {
		try {
			JsonObject root = GSON.fromJson(decode(text), JsonObject.class);
			if (root == null) {
				return "";
			}
			// the screen size is not a setting: identical settings made on a differently sized window are equal
			root.remove(SCREEN_KEY);
			root.remove(META_KEY);
			root.remove(ConfigUpgrade.VERSION_KEY);
			for (var entry : root.entrySet()) {
				if (entry.getValue().isJsonObject()) {
					removePrivate(entry.getKey(), entry.getValue().getAsJsonObject());
				}
			}
			return COMPACT.toJson(root);
		} catch (RuntimeException e) {
			return "";
		}
	}

	/** @return the parts a settings text has settings of: a backup of the colors has only colors, a whole config all three */
	public static Set<ConfigPart> partsIn(String text) {
		try {
			JsonObject root = GSON.fromJson(decode(text), JsonObject.class);
			return root == null ? EnumSet.noneOf(ConfigPart.class) : partsIn(root);
		} catch (RuntimeException e) {
			return EnumSet.noneOf(ConfigPart.class);
		}
	}

	/** @return the parts the settings of a decoded config have settings of */
	public static Set<ConfigPart> partsIn(JsonObject saved) {
		Set<ConfigPart> found = EnumSet.noneOf(ConfigPart.class);
		try {
			JsonObject root = saved.deepCopy();
			AddonUpgrades.run(root);
			for (Feature feature : FeatureManager.features()) {
				JsonElement json = root.get(feature.id());
				if (json == null || !json.isJsonObject()) {
					continue;
				}
				for (var setting : feature.settings()) {
					if (json.getAsJsonObject().has(setting.key()) && !isPrivate(feature.id(), setting.key())) {
						found.add(ConfigPart.of(feature, setting.key(), setting));
					}
				}
				if (found.size() == ConfigPart.values().length) {
					break;
				}
			}
		} catch (RuntimeException ignored) {
			// not settings: no parts
		}
		return found;
	}

	/** @return whether the text contains valid settings */
	public static boolean isSettings(String text) {
		try {
			JsonObject root = GSON.fromJson(decode(text), JsonObject.class);
			if (root == null) {
				return false;
			}
			// settings of which only sections under old names are left are settings too
			AddonUpgrades.run(root);
			return FeatureManager.features().stream().anyMatch(feature -> root.get(feature.id()) != null);
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Imports settings text made by {@link #exportText()}. @return whether it was valid settings and was applied */
	public static boolean importText(String text) {
		return importText(text, ConfigPart.all());
	}

	/** Imports only the given parts of settings text; everything else stays unchanged. @return whether it was valid settings and was applied */
	public static boolean importText(String text, Set<ConfigPart> parts) {
		return importText(text, parts, feature -> true, false);
	}

	/**
	 * Imports the given parts, for the selected features only. With {@code keepSwitches} the enabled state of every feature is kept, so a preset can
	 * be applied on top of the current settings and layout while still deciding itself which features are on.
	 */
	public static boolean importText(String text, Set<ConfigPart> parts, Predicate<Feature> which, boolean keepSwitches) {
		return save(apply(text, parts, which, keepSwitches, false));
	}

	/**
	 * Imports a config someone else shared: as {@link #importText(String, Set, Predicate, boolean)}, but what is held back ({@link #held}: what sends by itself or acts on the player's clicks) stays as
	 * it is unless the player chose to take it ({@code withSending}) after seeing {@link #heldChanged}.
	 */
	public static boolean importForeign(String text, Set<ConfigPart> parts, Predicate<Feature> which, boolean withSending) {
		return save(apply(text, parts, which, false, !withSending));
	}

	private static boolean save(boolean any) {
		if (any) {
			FeatureManager.save();
		}
		return any;
	}

	/** Applies settings text as {@link #importText} does, without saving. @return whether any setting was applied */
	static boolean apply(String text, Set<ConfigPart> parts, Predicate<Feature> which, boolean keepSwitches) {
		return apply(text, parts, which, keepSwitches, false);
	}

	/**
	 * Applies settings text without saving. Only settings are taken, never a feature's own saved state beside them (such as the inventory buttons'
	 * layouts): a feature gets its current values with the config's settings put over them, so nothing it keeps is lost to a config without it.
	 *
	 * @param holdSenders whether what is held back from a config someone else shared ({@link #held}) stays as it is
	 * @return whether any setting was applied
	 */
	static boolean apply(String text, Set<ConfigPart> parts, Predicate<Feature> which, boolean keepSwitches, boolean holdSenders) {
		try {
			JsonObject root = settingsOf(text);
			if (root == null || root.isEmpty() || parts.isEmpty()) {
				return false;
			}
			boolean any = false;
			for (Feature feature : FeatureManager.features()) {
				JsonElement json = which.test(feature) ? root.get(feature.id()) : null;
				if (json != null && json.isJsonObject()) {
					JsonObject wanted = new JsonObject();
					for (var setting : feature.settings()) {
						JsonElement value = json.getAsJsonObject().get(setting.key());
						if (keepSwitches && feature.isSwitch(setting) || holdSenders && held(feature, setting) != null) {
							continue;
						}
						// never-shared keys are never imported either: a hand-made config cannot set a token or the rejoin server
						if (value != null && fits(value) && !isPrivate(feature.id(), setting.key()) && parts.contains(ConfigPart.of(feature, setting.key(), setting))) {
							wanted.add(setting.key(), value);
						}
					}
					if (!wanted.isEmpty()) {
						if (parts.contains(ConfigPart.LAYOUT)) {
							fitLayout(root, feature, wanted);
						}
						JsonObject values = feature.save();
						wanted.entrySet().forEach(setting -> values.add(setting.getKey(), setting.getValue()));
						feature.load(values);
						any = true;
					}
				}
			}
			PanelLook.settleAll();
			return any;
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** @return a config's settings, brought up to date and without private values; null when the text is none */
	private static JsonObject settingsOf(String text) {
		JsonObject root = GSON.fromJson(decode(text), JsonObject.class);
		if (root == null) {
			return null;
		}
		ConfigUpgrade.upgrade(root);
		for (var section : root.entrySet()) {
			if (section.getValue() instanceof JsonObject settings) {
				// before the add-ons' steps, so that none moves a private value to a key that is not
				removePrivate(section.getKey(), settings);
			}
		}
		AddonUpgrades.run(root);
		return root;
	}

	/** @return whether a value can be a setting's: a text no longer than a setting's line ever is */
	private static boolean fits(JsonElement value) {
		return !(value instanceof com.google.gson.JsonPrimitive primitive && primitive.isString() && primitive.getAsString().length() > MAX_IMPORTED_TEXT_CHARS);
	}

	/** A feature a config someone else shared would change in what is held back ({@link #held}), and what those settings do. */
	public record HeldChange(Feature feature, Set<Held> kinds) {
		/** @return the words the load question shows after the feature's name */
		public String label() {
			return String.join(", ", kinds.stream().map(kind -> kind.label).toList());
		}
	}

	/**
	 * @return the features a config someone else shared would change in what is held back ({@link #held}): those it turns on, or whose settings of
	 *         sending or of clicks it changes, in the given parts; empty when it changes none, or the text is no config
	 */
	public static List<HeldChange> heldChanged(String text, Set<ConfigPart> parts) {
		List<HeldChange> changed = new ArrayList<>();
		try {
			JsonObject root = settingsOf(text);
			if (root == null) {
				return changed;
			}
			for (Feature feature : FeatureManager.features()) {
				if (!(root.get(feature.id()) instanceof JsonObject json)) {
					continue;
				}
				JsonObject now = feature.save();
				Set<Held> kinds = EnumSet.noneOf(Held.class);
				for (var setting : feature.settings()) {
					JsonElement value = json.get(setting.key());
					Held kind = held(feature, setting);
					if (kind != null && value != null && fits(value) && !isPrivate(feature.id(), setting.key())
						&& parts.contains(ConfigPart.of(feature, setting.key(), setting)) && !value.equals(now.get(setting.key()))) {
						kinds.add(kind);
					}
				}
				if (!kinds.isEmpty()) {
					changed.add(new HeldChange(feature, kinds));
				}
			}
		} catch (RuntimeException e) {
			changed.clear();
		}
		return changed;
	}
}
