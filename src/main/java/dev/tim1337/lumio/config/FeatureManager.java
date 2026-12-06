package dev.tim1337.lumio.config;

import dev.tim1337.lumio.hud.PanelLook;
import dev.tim1337.lumio.addon.AddonConfigs;
import dev.tim1337.lumio.addon.AddonSwitches;
import dev.tim1337.lumio.api.LumioApi;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.api.experimental.util.ModFiles;
import dev.tim1337.lumio.api.experimental.util.Threads;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;


import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/** Holds every registered feature and persists their settings to {@code config/lumio/config.json}. */
public final class FeatureManager {
	private static final Gson GSON = ConfigFiles.GSON;
	private static final List<Feature> FEATURES = new ArrayList<>();

	private FeatureManager() {
	}

	public static <F extends Feature> F register(F feature) {
		FEATURES.add(feature);
		return feature;
	}

	/** The add-on each add-on feature belongs to, by feature; main mod features are not in it. */
	private static final Map<Feature, String> ADDON_OF = new HashMap<>();

	/** Registers a feature of an add-on at a place in the list (the sidebar lists pages in this order); its settings go to the add-on's file. */
	public static <F extends Feature> F registerAddonFeature(int index, F feature, String addonId) {
		FEATURES.add(Math.max(0, Math.min(FEATURES.size(), index)), feature);
		ADDON_OF.put(feature, addonId);
		return feature;
	}

	/** @return the id of the add-on a feature belongs to, or null for a feature of the main mod */
	public static String addonOf(Feature feature) {
		return ADDON_OF.get(feature);
	}

	/** @return the features with a switch of their own that are on now: what "turn everything off" switches off */
	public static List<Feature> switchedOn() {
		List<Feature> on = new java.util.ArrayList<>();
		for (Feature feature : features()) {
			if (feature.isSwitchable() && !feature.isChild() && feature.isAnyOn()) {
				on.add(feature);
			}
		}
		return on;
	}

	/**
	 * Switches off every feature that is on; their settings, the HUD layout and the keys stay as they are.
	 *
	 * @return what was switched off, to put back exactly (a feature made of parts gets back the parts that were on, not all of them)
	 */
	public static SwitchedOff switchAllOff() {
		List<Feature> on = switchedOn();
		Map<Feature, Boolean> before = new java.util.LinkedHashMap<>();
		for (Feature feature : on) {
			if (feature.children().isEmpty()) {
				before.put(feature, feature.ownSwitch());
			} else {
				for (Feature part : feature.children()) {
					before.put(part, part.ownSwitch());
				}
			}
			feature.setEnabled(false);
		}
		return new SwitchedOff(before, on.size());
	}

	/** What "turn everything off" switched off: each switch as it was, and how many features were on. */
	public static final class SwitchedOff {
		private final Map<Feature, Boolean> before;
		private final int features;

		private SwitchedOff(Map<Feature, Boolean> before, int features) {
			this.before = before;
			this.features = features;
		}

		/** @return how many features were on and are off now */
		public int features() {
			return features;
		}

		/** Puts every switch back as it was before; features that were off stay off. */
		public void restore() {
			before.forEach(Feature::setOwnSwitch);
		}
	}

	public static List<Feature> features() {
		return FEATURES;
	}

	private static Path configPath() {
		return ModFiles.file("config.json");
	}

	/** Whether this is the first launch: no settings exist. */
	private static boolean freshInstall;

	public static boolean freshInstall() {
		return freshInstall;
	}

	/**
	 * Features whose settings could not be loaded: what the file had for them, and what they saved right after (their defaults). Their saved values
	 * are written back, with only what the player changed since put over them, so a feature that fails to load never wipes its settings.
	 */
	private static final Map<Feature, Unloaded> UNLOADED = new HashMap<>();

	/** What the file had for a feature that could not load, and what the feature saved right after: its defaults. */
	private record Unloaded(JsonObject fromFile, JsonObject defaults) {
	}

	/** The shipped default settings, in the main mod's assets and in each add-on's: {@code /assets/<mod or add-on id>/defaults.json}. */
	private static final String SHIPPED_DEFAULTS = "defaults.json";
	/** The shipped settings a fresh install starts with besides the defaults, beside them: {@code /assets/<mod or add-on id>/defaults-fresh.json}. */
	private static final String FRESH_INSTALL_SETTINGS = "defaults-fresh.json";

	/** @return whether the game tests run, which keep the defaults of the code their scenes count on */
	private static boolean codeDefaultsOnly() {
		return Boolean.getBoolean("lumio.test.codeDefaults");
	}

	/**
	 * Takes the shipped default settings as the features' defaults, before any saved file is read: so they are what a fresh install starts with and
	 * what "reset to default" goes back to. A player's saved values are read over them as before, and every value is saved, so nobody who has
	 * played before sees a setting change by itself. Private values, debugging tools and HUD positions are never taken from it.
	 */
	static void applyShippedDefaults() {
		if (!codeDefaultsOnly()) {
			takeShipped(SHIPPED_DEFAULTS, addon -> true, true);
		}
	}

	/**
	 * On a true fresh install only (no settings file of that part yet), sets the shipped fresh-install settings as values, not as defaults: settings
	 * a player of an earlier version keeps at their old default (they are new since, and nothing may change by itself for that player) start set
	 * as shipped here. The same values are left out as of the defaults.
	 *
	 * @param fresh whether a part has no settings file yet, by its add-on id (null for the main mod)
	 */
	static void applyFreshInstallSettings(Predicate<String> fresh) {
		if (!codeDefaultsOnly()) {
			takeShipped(FRESH_INSTALL_SETTINGS, fresh, false);
		}
	}

	/**
	 * @param mainFileExists whether the main settings file exists
	 * @param addonHasSettings whether an add-on has settings of its own yet (its own file, or its sections in an old main file), by its id
	 * @return whether a part (by add-on id, null for the main mod) is freshly installed: the main mod without its settings file; an add-on without
	 *         settings of its own, also when it is added later to an install whose main settings exist (those stay as they are)
	 */
	static Predicate<String> freshParts(boolean mainFileExists, Predicate<String> addonHasSettings) {
		return addon -> addon == null ? !mainFileExists : !addonHasSettings.test(addon);
	}

	/** @return whether a main settings file holds a section of one of an add-on's features (as files did before the add-ons had their own) */
	private static boolean hasSectionOf(JsonObject main, String addon) {
		if (main == null) {
			return false;
		}
		for (Feature feature : FEATURES) {
			if (addon.equals(ADDON_OF.get(feature)) && main.has(feature.id())) {
				return true;
			}
		}
		return false;
	}

	/** Reads a shipped settings file of each part named by {@code parts} into its features' settings, as values and with {@code asDefault} also as defaults. */
	private static void takeShipped(String name, Predicate<String> parts, boolean asDefault) {
		Map<String, JsonObject> files = new HashMap<>();
		for (Feature feature : FEATURES) {
			String addon = ADDON_OF.get(feature);
			if (!parts.test(addon)) {
				continue;
			}
			String resource = "/assets/" + (addon == null ? LumioApi.MOD_ID : addon) + "/" + name;
			JsonObject file = files.computeIfAbsent(resource, FeatureManager::shippedDefaults);
			JsonElement own = file.get(feature.id());
			if (own == null || !own.isJsonObject()) {
				continue;
			}
			for (dev.tim1337.lumio.config.setting.Setting<?> setting : feature.settings()) {
				JsonElement value = own.getAsJsonObject().get(setting.key());
				if (value == null || SharedConfig.isPrivate(feature.id(), setting.key()) || ConfigPart.of(feature, setting.key(), setting) == ConfigPart.LAYOUT) {
					continue;
				}
				try {
					setting.load(value);
					if (asDefault) {
						setting.adoptAsDefault();
					}
				} catch (RuntimeException e) {
					Logs.warn("Could not take the shipped setting {} of {}.{}", name, feature.id(), setting.key(), e);
				}
			}
		}
	}

	/** @return a shipped defaults file, or an empty one when there is none or it cannot be read */
	private static JsonObject shippedDefaults(String resource) {
		try (var in = FeatureManager.class.getResourceAsStream(resource)) {
			if (in == null) {
				return new JsonObject();
			}
			JsonObject json = GSON.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
			return json == null ? new JsonObject() : json;
		} catch (IOException | RuntimeException e) {
			Logs.warn("Could not read the shipped defaults {}", resource, e);
			return new JsonObject();
		}
	}

	public static void load() {
		applyShippedDefaults();
		Path path = configPath();
		freshInstall = !Files.exists(path);
		JsonObject main = read(path);
		applyFreshInstallSettings(freshParts(!freshInstall, addon -> Files.exists(AddonConfigs.fileOf(addon)) || hasSectionOf(main, addon)));
		// every add-on reads its own file
		Map<String, JsonObject> addons = new LinkedHashMap<>();
		for (Feature feature : FEATURES) {
			String addon = ADDON_OF.get(feature);
			if (addon != null && !addons.containsKey(addon)) {
				JsonObject own = read(AddonConfigs.fileOf(addon));
				if (own != null) {
					addons.put(addon, own);
				}
			}
		}
		if (main == null && addons.isEmpty()) {
			PanelLook.settleAll();
			return;
		}
		try {
			JsonObject root = AddonConfigMerge.merged(main, addons);
			ConfigUpgrade.upgrade(root);
			for (AddonUpgrades.Step step : AddonUpgrades.run(root)) {
				// its own file, or the main one an add-on's settings were in before it had its own
				Path from = addons.containsKey(step.addon()) ? AddonConfigs.fileOf(step.addon()) : path;
				ConfigFiles.keepBeforeUpgrade(from, AddonSwitches.clean(step.name()));
			}
			for (Feature feature : FEATURES) {
				JsonElement json = root.get(feature.id());
				if (json != null && json.isJsonObject()) {
					// one feature that cannot load keeps its defaults; every other one still loads, and its saved values stay in the file
					try {
						feature.load(json.getAsJsonObject());
					} catch (RuntimeException e) {
						Logs.warn("Could not load the settings of {}, it keeps its defaults", feature.id(), e);
						UNLOADED.put(feature, new Unloaded(json.getAsJsonObject().deepCopy(), feature.save()));
					}
				}
			}
		} catch (RuntimeException e) {
			Logs.warn("Could not read {}, using defaults", path.getFileName(), e);
		}
		PanelLook.settleAll();
	}

	/** @return a settings file, or null when there is none or it cannot be read */
	private static JsonObject read(Path path) {
		try {
			String text = ConfigFiles.read(path);
			return text == null ? null : GSON.fromJson(text, JsonObject.class);
		} catch (IOException | RuntimeException e) {
			Logs.warn("Could not read {}, using defaults", path.getFileName(), e);
			ConfigFiles.keepUnreadable(path);
			return null;
		}
	}

	/** Time of the first unsaved change, or 0. */
	private static long dirtySince;

	/**
	 * Schedules a save instead of writing on every change: dragging a slider changes a setting many times per second, and writing the file each
	 * time is slow and wears the disk. {@link #flushIfDue()} does the writing.
	 */
	public static void saveSoon() {
		if (dirtySince == 0) {
			dirtySince = System.currentTimeMillis();
		}
	}

	/** Writes pending changes once they have been pending for a moment, so the file is written after a drag and not during it. Called every tick. */
	public static void flushIfDue() {
		if (dirtySince != 0 && System.currentTimeMillis() - dirtySince > 700) {
			save();
		}
	}

	/** Writes the settings file off the game's thread, one write at a time. */
	private static final ExecutorService WRITER = Threads.daemonExecutor("Lumio settings");
	/** Numbers the saves, so an older state never overwrites a newer one (the save at quitting can overtake a queued one). */
	private static final AtomicLong SAVES = new AtomicLong();
	private static final Object WRITE_LOCK = new Object();
	/** The number of the save last written; guarded by {@link #WRITE_LOCK}. */
	private static long written;

	/** Saves the settings: they are collected now, and written to the file on a background thread. */
	public static void save() {
		Map<Path, String> text = settingsText();
		long number = SAVES.incrementAndGet();
		String caller = caller();
		WRITER.execute(() -> write(text, number, caller));
	}

	/** Saves the settings and writes them at once, on the calling thread: when the game closes, a background write might not run any more. */
	public static void saveNow() {
		write(settingsText(), SAVES.incrementAndGet(), caller());
	}

	/**
	 * @return the text of every settings file: the main file with the main mod's features, and one file per
	 *         add-on with its features
	 */
	private static Map<Path, String> settingsText() {
		dirtySince = 0;
		JsonObject main = new JsonObject();
		main.addProperty(ConfigUpgrade.VERSION_KEY, ConfigUpgrade.VERSION);
		Map<String, JsonObject> addons = new LinkedHashMap<>();
		for (Feature feature : FEATURES) {
			String addon = ADDON_OF.get(feature);
			if (addon == null) {
				main.add(feature.id(), saved(feature));
				continue;
			}
			addons.computeIfAbsent(addon, key -> {
				JsonObject root = new JsonObject();
				root.addProperty(ConfigUpgrade.VERSION_KEY, ConfigUpgrade.VERSION);
				return root;
			}).add(feature.id(), saved(feature));
		}
		Map<Path, String> files = new LinkedHashMap<>();
		files.put(configPath(), GSON.toJson(main));
		addons.forEach((addon, root) -> files.put(AddonConfigs.fileOf(addon), GSON.toJson(root)));
		return files;
	}

	/** @return who asked for a save, a few calls up, for the log of the write */
	private static String caller() {
		return StackWalker.getInstance().walk(frames -> frames.skip(2).limit(4)
			.map(frame -> frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1) + "." + frame.getMethodName())
			.collect(java.util.stream.Collectors.joining(" < ")));
	}

	/** @return a feature's settings to write: its own, or for one that could not load what the file had, with what changed since put over it */
	private static JsonObject saved(Feature feature) {
		JsonObject now = feature.save();
		Unloaded kept = UNLOADED.get(feature);
		if (kept == null) {
			return now;
		}
		JsonObject result = kept.fromFile().deepCopy();
		for (var setting : now.entrySet()) {
			if (!setting.getValue().equals(kept.defaults().get(setting.getKey()))) {
				result.add(setting.getKey(), setting.getValue());
			}
		}
		return result;
	}

	private static void write(Map<Path, String> files, long number, String caller) {
		synchronized (WRITE_LOCK) {
			if (number <= written) {
				return;
			}
			for (Map.Entry<Path, String> file : files.entrySet()) {
				try {
					ConfigFiles.write(file.getKey(), file.getValue(), caller);
				} catch (IOException e) {
					Logs.warn("Could not write {}", file.getKey().getFileName(), e);
				}
			}
			written = number;
		}
	}
}
