package dev.tim1337.lumio.config;

import dev.tim1337.lumio.api.experimental.util.Logs;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The add-ons' own steps on saved settings ({@link dev.tim1337.lumio.api.AddonContext#registerSettingsUpgrade}), run before any feature reads
 * them, in every way settings come in: the settings files, a saved config and an imported one. A step sees only its add-on's sections and those
 * no feature has any more, never those of Lumio or of another add-on. One that fails changes nothing.
 */
public final class AddonUpgrades {
	/** Keys of a settings object that are no feature's section start so (the version, the screen, the note of a config). */
	private static final String NO_SECTION = "_";
	private static final List<Step> STEPS = new CopyOnWriteArrayList<>();

	/** A step of an add-on, by the add-on's id and the step's name. */
	record Step(String addon, String name, Consumer<JsonObject> apply) {
	}

	private AddonUpgrades() {
	}

	public static void register(String addon, String name, Consumer<JsonObject> apply) {
		STEPS.add(new Step(addon, name, apply));
	}

	/** Forgets an add-on's steps, for tests. */
	static void forget(String addon) {
		STEPS.removeIf(step -> step.addon().equals(addon));
	}

	/** Runs every step on settings read from anywhere. @return the steps that changed something */
	static Set<Step> run(JsonObject root) {
		Set<Step> changed = new LinkedHashSet<>();
		for (Step step : STEPS) {
			if (run(root, step, others(step.addon()))) {
				changed.add(step);
			}
		}
		return changed;
	}

	/** @return the ids of the features that are not the add-on's */
	private static Set<String> others(String addon) {
		Set<String> ids = new LinkedHashSet<>();
		for (Feature feature : FeatureManager.features()) {
			if (!addon.equals(FeatureManager.addonOf(feature))) {
				ids.add(feature.id());
			}
		}
		return ids;
	}

	private static boolean run(JsonObject root, Step step, Set<String> others) {
		JsonObject before = new JsonObject();
		for (Map.Entry<String, JsonElement> section : root.entrySet()) {
			if (ownSection(section.getKey(), others)) {
				before.add(section.getKey(), section.getValue());
			}
		}
		JsonObject after = before.deepCopy();
		try {
			step.apply().accept(after);
		} catch (RuntimeException e) {
			Logs.warn("The settings step {} of {} failed, the settings stay as they were saved", step.name(), step.addon(), e);
			return false;
		}
		if (after.equals(before)) {
			return false;
		}
		before.keySet().forEach(root::remove);
		for (Map.Entry<String, JsonElement> section : after.entrySet()) {
			if (ownSection(section.getKey(), others)) {
				root.add(section.getKey(), section.getValue());
			}
		}
		return true;
	}

	private static boolean ownSection(String key, Set<String> others) {
		return !key.startsWith(NO_SECTION) && !others.contains(key);
	}
}
