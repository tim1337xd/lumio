package dev.tim1337.lumio.api.experimental.debug;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps player names out of what the debug tools write (the Debug log file, a debug tool's logs and dumps): every name a source knows (the own
 * name, the player list, the party, who wrote in chat) and every name where chat puts a player's name (after a rank, in front of a party, guild or
 * private message, after a SkyBlock level) becomes {@value #PLACEHOLDER}, unless a debug tool's "Include names" is on ({@link #show}). The one replacement for all of them.
 */
public final class DebugNames {
	public static final String PLACEHOLDER = "<player>";
	/** Shorter names are words of the game's texts more often than names. */
	private static final int SHORTEST_NAME = 3;
	private static final long REFRESH_MILLIS = 1000L;
	private static final String NAME = "[A-Za-z0-9_]{" + SHORTEST_NAME + ",16}";
	/** Color codes, which a raw line has between the parts of a rank and around a name. */
	private static final String CODES = "(?:§.){0,4}";
	private static final String RANK = "\\[" + CODES + "(?:VIP|MVP|YOUTUBE|ADMIN|MOD|HELPER|GM|OWNER|PIG|INNIT|EVENTS|MOJANG)" + CODES + "(?:\\+" + CODES + "){0,3}] " + CODES;
	/**
	 * Where chat puts a player's name: after a rank, after "Party > ", "Guild > ", "Officer > " or "Co-op > " (with a rank or not), colors and all. Bounded and without nested open repeats, so it is quick on any line.
	 */
	private static final Pattern IN_CHAT = Pattern.compile("(" + RANK + "|(?:Party|Guild|Officer|Co-op) " + CODES + "> " + CODES + "(?:" + RANK + ")?)(" + NAME + ")");
	/** A private message's other side: "From [VIP] Name: ", "To Name: " (only with the ":", as "To" and "From" also begin sentences). */
	private static final Pattern DIRECT = Pattern.compile("((?:From|To) " + CODES + "(?:" + RANK + ")?)(" + NAME + ")(?=" + CODES + ": )");
	/** A SkyBlock chat line's level in front of a name without a rank, an emblem between them or not: "[372] Name: ", "[372] ♲ Name: ". */
	private static final Pattern AFTER_LEVEL = Pattern.compile("(\\[\\d{1,4}] " + CODES + "(?:[^\\sA-Za-z0-9_\\[§]{1,2} " + CODES + ")?)(" + NAME + ")(?=" + CODES + ": )");

	private static final Map<String, Supplier<? extends Collection<String>>> SOURCES = new ConcurrentHashMap<>();
	private static volatile boolean shown;
	private static volatile Pattern known;
	private static long refreshedAt;

	private DebugNames() {
	}

	/** Adds or replaces a source of names (owner: who gives them, such as "player list" or an add-on's id); read on the game's thread. */
	public static void source(String owner, Supplier<? extends Collection<String>> names) {
		SOURCES.put(owner, names);
	}

	/** Sets whether names are written as they are: only a debug tool's "Include names" does. */
	public static void show(boolean names) {
		shown = names;
	}

	/** @return whether names are written as they are */
	public static boolean shown() {
		return shown;
	}

	/** Reads the sources again, at most once a second; on the game's thread, while a probe listens. */
	public static void refreshIfDue(long now) {
		if (now - refreshedAt < REFRESH_MILLIS) {
			return;
		}
		refreshedAt = now;
		List<String> names = new ArrayList<>();
		for (Supplier<? extends Collection<String>> source : SOURCES.values()) {
			try {
				Collection<String> some = source.get();
				if (some != null) {
					names.addAll(some);
				}
			} catch (RuntimeException e) {
				// a source that fails gives no names this time
			}
		}
		known = pattern(names);
	}

	/** @return the text with names replaced, or as it is while names are shown */
	public static String redact(String text) {
		return shown ? text : replace(text);
	}

	/** @return the text with every known name and every name in a chat place replaced, whatever {@link #show} says */
	public static String replace(String text) {
		return replace(text, known);
	}

	/** @return the text with the given names and every name in a chat place replaced */
	public static String replace(String text, Collection<String> names) {
		return replace(text, pattern(names));
	}

	private static String replace(String text, Pattern names) {
		if (text == null || text.isEmpty()) {
			return text;
		}
		String result = IN_CHAT.matcher(text).replaceAll(match -> Matcher.quoteReplacement(match.group(1) + PLACEHOLDER));
		result = DIRECT.matcher(result).replaceAll(match -> Matcher.quoteReplacement(match.group(1) + PLACEHOLDER));
		result = AFTER_LEVEL.matcher(result).replaceAll(match -> Matcher.quoteReplacement(match.group(1) + PLACEHOLDER));
		return names == null ? result : names.matcher(result).replaceAll(Matcher.quoteReplacement(PLACEHOLDER));
	}

	/** @return a pattern of the names as whole words, the longest first so a name inside another is not cut out of it; null for none */
	static Pattern pattern(Collection<String> names) {
		List<String> usable = new ArrayList<>();
		for (String name : names) {
			if (name != null && name.matches(NAME) && !usable.contains(name.toLowerCase(Locale.ROOT))) {
				usable.add(name.toLowerCase(Locale.ROOT));
			}
		}
		if (usable.isEmpty()) {
			return null;
		}
		usable.sort(Comparator.comparingInt(String::length).reversed());
		return Pattern.compile("(?<![A-Za-z0-9_])(?:" + String.join("|", usable.stream().map(Pattern::quote).toList()) + ")(?![A-Za-z0-9_])",
			Pattern.CASE_INSENSITIVE);
	}
}
