package dev.tim1337.lumio.api.experimental.util;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Marks on chat lines that an add-on asks for, such as the right answer of a riddle among its options: Lumio's chat lays the theme's accent
 * behind a line, or dims it. The line itself stays exactly as the server sent it; nothing is added to its text. Asked once per message when it
 * arrives, on the game's thread; markers must return quickly. Shown while Lumio's chat look is on.
 */
public final class ChatMarks {
	/** How a line is marked. */
	public enum Mark {
		NONE, ACCENT, DIM
	}

	/** Says how a message is marked. */
	@FunctionalInterface
	public interface Marker {
		/**
		 * @param plain the message without colors
		 * @return its mark, {@link Mark#NONE} for none
		 */
		Mark mark(Component message, String plain);
	}

	private static final List<Marker> MARKERS = new ArrayList<>();
	private static Marker[] marking = new Marker[0];
	private static boolean warned;

	private ChatMarks() {
	}

	/** Adds a marker; added once while an add-on starts. */
	public static void add(Marker marker) {
		MARKERS.add(marker);
		marking = MARKERS.toArray(new Marker[0]);
	}

	/** @return the first mark an add-on gives a message; called by Lumio. A marker that fails is reported once and marks nothing. */
	public static Mark of(Component message, String plain) {
		for (Marker marker : marking) {
			try {
				Mark mark = marker.mark(message, plain);
				if (mark != null && mark != Mark.NONE) {
					return mark;
				}
			} catch (RuntimeException e) {
				if (!warned) {
					warned = true;
					Logs.warn("A chat marker failed", e);
				}
			}
		}
		return Mark.NONE;
	}
}
