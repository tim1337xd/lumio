package dev.tim1337.lumio.features.misc.keybinds;

import dev.tim1337.lumio.api.experimental.util.KeyRenames;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.api.experimental.util.ModFiles;
import dev.tim1337.lumio.api.experimental.util.Threads;
import dev.tim1337.lumio.util.DataFiles;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * A copy of the keys of Lumio and its add-ons in Lumio's own file ({@code keys.json}), so a key the player set is never lost. The game keeps a key only
 * in options.txt, and only while the mod that registered it is loaded: one game start without Lumio or an add-on (switched off, or a start of the
 * instance with other mods) writes options.txt again without their keys, and the next start with them finds them unbound. Lumio reads the copy where
 * options.txt has no line for one of its keys and sets it again, and moves a key of a renamed mapping ({@link KeyRenames}) to its new name.
 * <p>
 * The copy is not part of a config: shared configs and presets never carry it, and a line in options.txt (also "not bound") always wins over it.
 */
public final class KeyKeeper {
	private static final String FILE = "keys.json";
	/** Bounds the file: more keys than the game has. */
	private static final int MOST = 512;
	/** Longer than any key mapping's name or key name ever is. */
	private static final int MOST_NAME_CHARS = 128;
	private static final String OPTION_PREFIX = "key_";
	/** The mappings of Lumio and its add-ons: "key.lumio.…" and "key.lumio-skyblock.…". */
	private static final String OWN_NAME = "key.lumio";
	private static final Map<String, String> KEPT = new LinkedHashMap<>();
	/** The key lines options.txt had when the game read it last, by the mapping's name. */
	private static final Map<String, String> IN_OPTIONS = new HashMap<>();
	private static final ExecutorService WRITER = Threads.daemonExecutor("Lumio keys");
	private static boolean loaded;

	private KeyKeeper() {
	}

	/** @return whether a key mapping is Lumio's or one of its add-ons' */
	public static boolean own(String name) {
		return name.startsWith(OWN_NAME + ".") || name.startsWith(OWN_NAME + "-");
	}

	/** Notes the options the game read from options.txt ("key_key.lumio.zoom" → "key.keyboard.z"), before it applies them. */
	public static void readOptions(Map<String, String> options) {
		IN_OPTIONS.clear();
		options.forEach((option, value) -> {
			if (option.startsWith(OPTION_PREFIX)) {
				IN_OPTIONS.put(option.substring(OPTION_PREFIX.length()), value);
			}
		});
	}

	/**
	 * Sets the keys of Lumio and its add-ons that options.txt had no line for: from a renamed mapping's old line, else from the copy. Called right after
	 * the game read options.txt, so the game's next save writes them there again.
	 *
	 * @return how many keys were set
	 */
	public static int restore(KeyMapping[] mappings) {
		loadOnce();
		List<String> names = new ArrayList<>(mappings.length);
		for (KeyMapping mapping : mappings) {
			names.add(mapping.getName());
		}
		Map<String, String> found = lost(names, IN_OPTIONS, KEPT, KeyRenames.all());
		// read once: a later load without options.txt finds no line at all
		IN_OPTIONS.clear();
		for (KeyMapping mapping : mappings) {
			String key = found.get(mapping.getName());
			if (key != null) {
				mapping.setKey(InputConstants.getKey(key));
			}
		}
		if (!found.isEmpty()) {
			KeyMapping.resetMapping();
			Logs.info("Set {} keys again that options.txt had lost: {}", found.size(), found.keySet());
		}
		return found.size();
	}

	/**
	 * The keys to set again: for each of Lumio's mappings without a line in options.txt, the key of its old name's line (a rename), else the copy's
	 * (under its name or its old name). A key the copy holds as unbound is not set (it is unbound already).
	 *
	 * @param registered the names of the mappings registered now
	 * @param inOptions  the key lines options.txt had, by name
	 * @param kept       the copy, by name
	 * @param renames    old name to new name
	 * @return the key to set, by the mapping's name
	 */
	static Map<String, String> lost(Collection<String> registered, Map<String, String> inOptions, Map<String, String> kept, Map<String, String> renames) {
		Map<String, String> oldNames = new HashMap<>();
		renames.forEach((oldName, newName) -> oldNames.putIfAbsent(newName, oldName));
		Map<String, String> found = new LinkedHashMap<>();
		for (String name : registered) {
			if (!own(name) || inOptions.containsKey(name)) {
				continue;
			}
			String oldName = oldNames.get(name);
			String key = oldName != null && inOptions.containsKey(oldName) ? inOptions.get(oldName) : kept.get(name);
			if (key == null && oldName != null) {
				key = kept.get(oldName);
			}
			if (key != null && usable(key) && !key.equals(InputConstants.UNKNOWN.getName())) {
				found.put(name, key);
			}
		}
		return found;
	}

	/**
	 * Keeps the keys of Lumio and its add-ons as the game just saved them. Keys of mappings not registered in this game (an add-on switched off) stay in
	 * the copy, for the game it is back in.
	 */
	public static void keep(KeyMapping[] mappings) {
		loadOnce();
		boolean changed = false;
		for (KeyMapping mapping : mappings) {
			String name = mapping.getName();
			if (own(name)) {
				changed |= remember(name, mapping.saveString());
			}
		}
		if (changed) {
			save();
		}
	}

	/** @return whether the copy changed */
	static boolean remember(String name, String key) {
		if (!usable(name) || !usable(key) || key.equals(KEPT.get(name)) || !KEPT.containsKey(name) && KEPT.size() >= MOST) {
			return false;
		}
		KEPT.put(name, key);
		return true;
	}

	private static boolean usable(String text) {
		return text != null && !text.isEmpty() && text.length() <= MOST_NAME_CHARS;
	}

	// ------------------------------------------------------------------------------------------------ the file

	private static void loadOnce() {
		if (!loaded) {
			loaded = true;
			load(ModFiles.file(FILE));
		}
	}

	static void load(Path file) {
		DataFiles.read(file, text -> {
			JsonObject json = JsonParser.parseString(text).getAsJsonObject();
			read(json);
			return json;
		});
	}

	/** Takes the keys of a file in; what is not a key of Lumio or an add-on, or not a text, is left out. */
	static void read(JsonObject json) {
		KEPT.clear();
		for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
			JsonElement value = entry.getValue();
			if (own(entry.getKey()) && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
				remember(entry.getKey(), value.getAsString());
			}
		}
	}

	static JsonObject write() {
		JsonObject json = new JsonObject();
		KEPT.forEach(json::addProperty);
		return json;
	}

	/** @return the copy, for the tests */
	static Map<String, String> kept() {
		return Map.copyOf(KEPT);
	}

	/** Starts again with nothing kept and nothing read, for the tests. */
	static void clear() {
		KEPT.clear();
		IN_OPTIONS.clear();
		loaded = true;
	}

	private static void save() {
		String text = new Gson().toJson(write());
		Path file = ModFiles.file(FILE);
		WRITER.execute(() -> write(file, text));
	}

	static void write(Path file, String text) {
		try {
			DataFiles.write(file, text);
		} catch (IOException e) {
			Logs.warn("Could not keep the keys", e);
		}
	}
}
