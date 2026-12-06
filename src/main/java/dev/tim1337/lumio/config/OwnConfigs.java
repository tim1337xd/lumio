package dev.tim1337.lumio.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Which saved config files this game wrote: the SHA-256 of every config text it writes (saved, renamed, imported or an automatic backup) is kept
 * in a private setting. A file in the configs folder whose text this game never wrote (copied there by hand, or changed since) counts as someone
 * else's, whatever its own note claims, so loading it asks first as an imported one does. The files that were there when this version first
 * started were written by an earlier one: they are taken as the player's once.
 */
public final class OwnConfigs {
	/** The first line of the kept text once the files of before were taken; without it nothing was taken yet. */
	private static final String TAKEN = "taken";
	/** The most prints kept, the newest last; far more than anyone keeps configs. */
	static final int MOST_PRINTS = 500;

	private final Supplier<String> read;
	private final Consumer<String> write;

	/** @param read the kept text (one print per line), @param write keeps a new text */
	public OwnConfigs(Supplier<String> read, Consumer<String> write) {
		this.read = read;
		this.write = write;
	}

	/** @return the print of a config text as it is stored (without the white space around it) */
	public static String print(String text) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.strip().getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** @return whether the files of before were taken already */
	public boolean taken() {
		return read.get().startsWith(TAKEN);
	}

	/** Takes the texts of the files there now as the player's, once: they were written by an earlier version, which kept no prints. */
	public void takeOnce(Collection<String> texts) {
		if (taken()) {
			return;
		}
		Set<String> prints = prints();
		texts.forEach(text -> prints.add(print(text)));
		keep(prints);
	}

	/** Notes a text this game wrote to a config file. */
	public void wrote(String text) {
		Set<String> prints = prints();
		String print = print(text);
		prints.remove(print);
		prints.add(print);
		keep(prints);
	}

	/** @return whether this game wrote this text to a config file */
	public boolean knows(String text) {
		return prints().contains(print(text));
	}

	private Set<String> prints() {
		Set<String> prints = new LinkedHashSet<>();
		for (String line : read.get().split("\n")) {
			if (line.length() == 64 && line.chars().allMatch(c -> c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) {
				prints.add(line);
			}
		}
		return prints;
	}

	private void keep(Set<String> prints) {
		List<String> kept = new ArrayList<>(prints);
		List<String> newest = kept.subList(Math.max(0, kept.size() - MOST_PRINTS), kept.size());
		write.accept(TAKEN + (newest.isEmpty() ? "" : "\n" + String.join("\n", newest)));
	}

	/**
	 * @param noted         where the file's own note says it came from
	 * @param writtenHere   whether this game wrote its text
	 * @return where it counts as coming from: the note, for a text this game wrote; otherwise someone else's
	 */
	public static ConfigStore.Source sourceOf(ConfigStore.Source noted, boolean writtenHere) {
		return writtenHere ? noted : ConfigStore.Source.IMPORTED;
	}
}
