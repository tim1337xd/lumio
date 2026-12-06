package dev.tim1337.lumio.config;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.experimental.util.Logs;
import dev.tim1337.lumio.api.experimental.util.ModFiles;
import dev.tim1337.lumio.config.setting.CommandBindsSetting;
import dev.tim1337.lumio.features.misc.keybinds.CommandBind;
import dev.tim1337.lumio.features.misc.keybinds.KeybindImport;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Configs the player saved under a custom name, one file each in {@code config/lumio/configs/}, stored in the same compressed Base64
 * form used for sharing. A config can be loaded, copied to share it, renamed and deleted; a shared one can be imported from the clipboard. Each
 * file also notes where it came from (saved here, imported, or an automatic backup made before a look or a feature set) and when; the parts it
 * has settings of are read from its settings.
 */
public final class ConfigStore {
	private static final String EXTENSION = ".lumioconfig";
	/** Characters no file name may have (path separators, Windows' reserved ones, control characters), runs of white space, the names Windows
	 * reserves for devices, and names of only dots. */
	private static final Pattern NOT_IN_FILE_NAMES = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");
	private static final Pattern SPACES = Pattern.compile("\\s+");
	/** Windows takes a device name for the device also with an extension after it ("con.txt"), and the digits of COM and LPT also as ¹²³. */
	private static final Pattern DEVICE_NAME = Pattern.compile("(?i)(con|prn|aux|nul|conin\\$|conout\\$|com[0-9¹²³]|lpt[0-9¹²³])\\s*(\\..*)?");
	private static final Pattern ONLY_DOTS = Pattern.compile("\\.+");
	/** The longest name of a saved config, in characters. */
	private static final int LONGEST_NAME = 40;
	/** How many automatic backups are kept: making a new one removes the oldest beyond this. */
	private static final int MAX_AUTOMATIC = 3;
	private static final String SOURCE = "source";
	private static final String TIME = "time";

	/** Where a saved config came from. */
	public enum Source {
		SAVED, IMPORTED, AUTOMATIC
	}

	/** A saved config: its name, its file, where it came from, when it was saved (in milliseconds) and the parts it has settings of. */
	public record Saved(String name, Path file, Source source, long time, Set<ConfigPart> parts) {
		public boolean automatic() {
			return source == Source.AUTOMATIC;
		}
	}

	private static List<Saved> cached;

	private ConfigStore() {
	}

	private static Path dir() {
		Path dir = ModFiles.file("configs");
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			Logs.warn("Could not make the folder {}", dir.getFileName(), e);
		}
		return dir;
	}

	/** @return the name with every character that is not allowed in file names removed */
	static String fileName(String name) {
		String safe = SPACES.matcher(NOT_IN_FILE_NAMES.matcher(name.strip()).replaceAll("")).replaceAll(" ");
		if (safe.length() > LONGEST_NAME) {
			safe = safe.substring(0, LONGEST_NAME).strip();
		}
		// reserved Windows device names and dot-only names are not valid file names
		if (DEVICE_NAME.matcher(safe).matches() || ONLY_DOTS.matcher(safe).matches()) {
			safe = "_" + safe;
		}
		return safe;
	}

	/** @return the saved configs, newest first; read once and kept until a config is written or deleted */
	public static List<Saved> list() {
		if (cached != null) {
			return cached;
		}
		List<Saved> found = new ArrayList<>();
		List<Path> paths = new ArrayList<>();
		try (Stream<Path> files = Files.list(dir())) {
			files.filter(path -> path.getFileName().toString().endsWith(EXTENSION)).forEach(paths::add);
		} catch (IOException e) {
			Logs.warn("Could not read the saved configs", e);
		}
		OwnConfigs own = ModFeatures.CONFIGS.own();
		if (!own.taken()) {
			// the first start of a version that keeps prints: the files there now were written by the version before
			List<String> before = new ArrayList<>();
			for (Path path : paths) {
				try {
					before.add(text(path));
				} catch (IOException e) {
					// one that cannot be read now counts as someone else's
				}
			}
			own.takeOnce(before);
		}
		paths.forEach(path -> found.add(describe(path, own)));
		found.sort(Comparator.comparingLong(Saved::time).reversed());
		cached = found;
		return found;
	}

	/**
	 * Reads what a config file is: its note of where it came from (without one: saved, at the file's time) and its parts. A file whose text this game
	 * did not write counts as someone else's, whatever its note says ({@link OwnConfigs}).
	 */
	private static Saved describe(Path path, OwnConfigs own) {
		String file = path.getFileName().toString();
		String name = file.substring(0, file.length() - EXTENSION.length());
		long time = 0;
		Source source = Source.SAVED;
		Set<ConfigPart> parts = EnumSet.noneOf(ConfigPart.class);
		try {
			time = Files.getLastModifiedTime(path).toMillis();
			String text = text(path);
			JsonObject root = parse(text);
			if (root != null) {
				parts = SharedConfig.partsIn(root);
				if (root.get(SharedConfig.META_KEY) instanceof JsonObject meta) {
					source = sourceOf(meta.get(SOURCE));
					if (meta.get(TIME) instanceof JsonElement stamp && stamp.isJsonPrimitive() && stamp.getAsJsonPrimitive().isNumber()) {
						time = stamp.getAsLong();
					}
				}
			}
			source = OwnConfigs.sourceOf(source, own.knows(text));
		} catch (IOException | RuntimeException e) {
			Logs.warn("Could not read the config {}", name, e);
			source = Source.IMPORTED;
		}
		return new Saved(name, path, source, time, parts);
	}

	private static Source sourceOf(JsonElement value) {
		if (value != null && value.isJsonPrimitive()) {
			for (Source source : Source.values()) {
				if (source.name().equalsIgnoreCase(value.getAsString())) {
					return source;
				}
			}
		}
		return Source.SAVED;
	}

	/** @return the settings of a config text as JSON, or null when it is not settings */
	private static JsonObject parse(String text) {
		try {
			return JsonParser.parseString(SharedConfig.decode(text)) instanceof JsonObject root ? root : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** @return the settings text with its note of where it came from and when, encoded */
	private static String withNote(String text, Source source, long time) {
		JsonObject root = parse(text);
		if (root == null) {
			return text;
		}
		JsonObject meta = new JsonObject();
		meta.addProperty(SOURCE, source.name().toLowerCase(Locale.ROOT));
		meta.addProperty(TIME, time);
		root.add(SharedConfig.META_KEY, meta);
		return SharedConfig.encode(root.toString());
	}

	/** Saves the current settings under the name, replacing a config of the same name. @return whether it was saved */
	public static boolean save(String name) {
		return write(name, withNote(SharedConfig.exportText(), Source.SAVED, System.currentTimeMillis()));
	}

	/** Saves settings text (from the clipboard) under the name. @return whether the text was valid settings and was saved */
	public static boolean add(String name, String text) {
		if (!SharedConfig.isSettings(text)) {
			return false;
		}
		// always stored encoded, also when it came as plain JSON
		return write(name, withNote(SharedConfig.encode(SharedConfig.decode(text)), Source.IMPORTED, System.currentTimeMillis()));
	}

	/**
	 * Saves settings text as an automatic backup, such as the colors before a look was kept, under a free variant of the name. Only the newest
	 * few automatic backups are kept. @return the backup, or null if it could not be written
	 */
	public static Saved saveAutomatic(String name, String text) {
		String free = freeName(name);
		if (!write(free, withNote(text, Source.AUTOMATIC, System.currentTimeMillis()))) {
			return null;
		}
		Saved made = null;
		int kept = 0;
		for (Saved saved : List.copyOf(list())) {
			if (!saved.automatic()) {
				continue;
			}
			if (saved.name().equals(free)) {
				made = saved;
			}
			if (++kept > MAX_AUTOMATIC) {
				delete(saved);
			}
		}
		return made;
	}

	/** Writes a config through a temporary file, so a failed write never leaves half a config behind. */
	private static boolean write(String name, String text) {
		String file = fileName(name);
		if (file.isEmpty()) {
			return false;
		}
		Path target = dir().resolve(file + EXTENSION);
		try {
			ModFiles.writeAtomically(target, text);
			ModFeatures.CONFIGS.own().wrote(text);
			cached = null;
			return true;
		} catch (IOException e) {
			Logs.warn("Could not save the config {}", file, e);
			return false;
		}
	}

	/** @return the shareable text of a saved config, or null if it cannot be read */
	public static String read(Saved saved) {
		try {
			return text(saved.file());
		} catch (IOException e) {
			return null;
		}
	}

	/** @return a config file's text; a file longer than any config is not read (put there by hand, it could fill the memory) */
	private static String text(Path file) throws IOException {
		if (Files.size(file) > SharedConfig.MAX_TEXT_CHARS) {
			throw new IOException("longer than any config");
		}
		return Files.readString(file).strip();
	}

	/**
	 * Loads a config, the parts chosen in "What is loaded". The keybinds of a config someone else shared are left out, and so is what it would change
	 * in features that send by themselves or act on the player's clicks ({@link SharedConfig#held}), unless the player chose to import them too after seeing them listed; the
	 * keybinds are then added to the player's own (see {@link KeybindImport}).
	 *
	 * @param withSending whether the keybinds and the senders of a config someone else shared are taken too
	 */
	public static boolean load(Saved saved, boolean withSending) {
		String text = read(saved);
		if (text == null) {
			return false;
		}
		Set<ConfigPart> parts = ModFeatures.CONFIGS.selectedParts();
		if (saved.source() != Source.IMPORTED) {
			return SharedConfig.importText(text, parts);
		}
		boolean loaded = SharedConfig.importForeign(text, parts, KeybindImport.withoutKeybinds(), withSending);
		if (!withSending || !parts.contains(ConfigPart.FEATURES)) {
			return loaded;
		}
		int added = ModFeatures.COMMAND_KEYBINDS.addKeybinds(keybindsToAdd(text));
		if (added > 0) {
			FeatureManager.save();
		}
		return loaded || added > 0;
	}

	/** @return the keybinds a config someone else shared would add to the player's; empty for the player's own configs */
	public static List<CommandBind> keybindsToAdd(Saved saved) {
		String text = saved.source() == Source.IMPORTED ? read(saved) : null;
		return text == null ? List.of() : keybindsToAdd(text);
	}

	/**
	 * @return the features that send by themselves or act on the player's clicks which a config someone else shared would turn on or change, in the
	 *         parts chosen; empty for the player's own configs
	 */
	public static List<SharedConfig.HeldChange> heldChanged(Saved saved) {
		String text = saved.source() == Source.IMPORTED ? read(saved) : null;
		return text == null ? List.of() : SharedConfig.heldChanged(text, ModFeatures.CONFIGS.selectedParts());
	}

	private static List<CommandBind> keybindsToAdd(String text) {
		return KeybindImport.toAdd(ModFeatures.COMMAND_KEYBINDS.binds().binds(), KeybindImport.inConfig(parse(text)), CommandBindsSetting.MOST);
	}

	/** Restores a backup: all it has, which is only the part it was made of. */
	public static boolean restore(Saved saved) {
		String text = read(saved);
		return text != null && SharedConfig.importText(text, ConfigPart.all());
	}

	/** Renames a config, keeping its settings; an automatic backup becomes a config of the player's. @return the new name, or null on failure */
	public static String rename(Saved saved, String wanted) {
		String text = read(saved);
		if (text == null) {
			return null;
		}
		String name = freeName(wanted);
		// someone else's stays someone else's under its new name: its note says so from now on, whatever it said
		String renamed = saved.source() == Source.IMPORTED ? withNote(text, Source.IMPORTED, saved.time())
			: saved.automatic() ? withNote(text, Source.SAVED, saved.time()) : text;
		if (!write(name, renamed)) {
			return null;
		}
		delete(saved);
		return name;
	}

	public static void delete(Saved saved) {
		try {
			Files.deleteIfExists(saved.file());
		} catch (IOException e) {
			Logs.warn("Could not delete the config {}", saved.name(), e);
		}
		cached = null;
	}

	/** @return the wanted name, or the first free variant of it: "Imported", "Imported 2", ... */
	public static String freeName(String wanted) {
		String base = fileName(wanted).isEmpty() ? "My config" : fileName(wanted);
		String name = base;
		int number = 2;
		while (Files.exists(dir().resolve(name + EXTENSION))) {
			name = base + " " + number++;
		}
		return name;
	}
}
