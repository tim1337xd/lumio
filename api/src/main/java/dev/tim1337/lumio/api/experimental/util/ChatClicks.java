package dev.tim1337.lumio.api.experimental.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Clicks of the player's in the open chat that nothing else took: Lumio asks its listeners only for a click inside the open chat's box as it is
 * drawn (the panel of Lumio's chat look, which can be moved and resized, or the game's own chat lines while the look is off), and only when no
 * line, link, button, tab, scroll bar, suggestion or the input took it. Such a click would otherwise do nothing; a listener may take it.
 * <p>
 * A listener added with {@link #addAnywhere} hears such clicks on the whole screen while the chat is open, after every other use of the click (the
 * Diana Sphinx's "Answer with a click"). Asked on the game's thread, once per click; listeners must return quickly.
 */
public final class ChatClicks {
	/** Hears a click in the open chat that nothing else took. */
	@FunctionalInterface
	public interface Listener {
		/**
		 * @param x      where the click was, in GUI pixels
		 * @param button the mouse button, as {@link ScreenInput#button} gives it
		 * @return whether the listener took the click; the others then do not hear it
		 */
		boolean clicked(double x, double y, int button);
	}

	private static final List<Listener> LISTENERS = new ArrayList<>();
	private static Listener[] listening = new Listener[0];
	private static final List<Listener> ANYWHERE = new ArrayList<>();
	private static Listener[] listeningAnywhere = new Listener[0];
	private static boolean warned;

	private ChatClicks() {
	}

	/** Adds a listener; added once while an add-on starts. */
	public static void add(Listener listener) {
		LISTENERS.add(listener);
		listening = LISTENERS.toArray(new Listener[0]);
	}

	/**
	 * Adds a listener for the whole screen while the chat is open, not only the chat's box; added once while an add-on starts. It is asked last: only
	 * for a click that nothing took, neither the chat, a HUD panel or another control over it, nor a listener of {@link #add}; that was not on the
	 * input or the list of suggestions as they are drawn, edges included; and that did not close something of the chat's (its list of more tabs) or
	 * take the keyboard from its search.
	 */
	public static void addAnywhere(Listener listener) {
		ANYWHERE.add(listener);
		listeningAnywhere = ANYWHERE.toArray(new Listener[0]);
	}

	/**
	 * A click in the open chat's box that nothing else took; called by Lumio.
	 *
	 * @return whether a listener took it. A listener that fails is reported once and takes nothing.
	 */
	public static boolean emptyClick(double x, double y, int button) {
		return offer(listening, x, y, button);
	}

	/**
	 * A click anywhere on the screen, with the chat open, that did nothing else; called by Lumio, after {@link #emptyClick}.
	 *
	 * @return whether a listener took it. A listener that fails is reported once and takes nothing.
	 */
	public static boolean anywhereClick(double x, double y, int button) {
		return offer(listeningAnywhere, x, y, button);
	}

	private static boolean offer(Listener[] listeners, double x, double y, int button) {
		for (Listener listener : listeners) {
			try {
				if (listener.clicked(x, y, button)) {
					return true;
				}
			} catch (RuntimeException e) {
				if (!warned) {
					warned = true;
					Logs.warn("A chat click listener failed", e);
				}
			}
		}
		return false;
	}
}
