package dev.tim1337.lumio.api.experimental.ui;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A note of a mod for one player in Lumio's window "What is new": a short text at the top of the newest version on the mod's tab, for something only
 * some players need to know (the changelog file is the same for everyone). While a note waits, the window has its dot and opens on its tab; it is
 * shown until the window has shown it once, and the mod is told then, so it can remember that.
 */
public final class WhatsNewNotes {
	/**
	 * A note.
	 *
	 * @param text   what it says, plain words, a few lines at most
	 * @param target what its "Open ›" leads to: {@link ResetNumbers#TITLE} or a feature's id; null for none
	 * @param seen   run once, on the game's thread, when the window showed it; the mod keeps that, as Lumio does not
	 */
	public record Note(String text, String target, Runnable seen) {
	}

	private static final Map<String, Note> WAITING = new LinkedHashMap<>();
	private static int changes;

	private WhatsNewNotes() {
	}

	/** Adds a mod's note, in place of one it had; on the game's thread. */
	public static void show(String modId, Note note) {
		WAITING.put(modId, note);
		changes++;
	}

	/** @return the note waiting for a mod's tab, or null */
	public static Note of(String modId) {
		return WAITING.get(modId);
	}

	/** The window showed a mod's note: it is gone from the next one on, and the mod is told. */
	public static void shown(String modId) {
		Note note = WAITING.remove(modId);
		if (note != null) {
			changes++;
			note.seen().run();
		}
	}

	/** @return a number that changes whenever a note comes or goes, for what is worked out from them */
	public static int changes() {
		return changes;
	}
}
