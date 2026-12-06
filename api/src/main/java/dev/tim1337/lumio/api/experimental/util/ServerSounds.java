package dev.tim1337.lumio.api.experimental.util;

import java.util.ArrayList;
import java.util.List;

/**
 * The sounds the server plays at a place, as they arrive, for add-ons that read what the server tells with a sound (such as the note that comes
 * with each point of the Diana spade's trail, whose pitch climbs with the trail). Only observed: the game plays them as always. Called on the
 * game's thread, once per packet; listeners must return quickly and keep nothing per call.
 */
public final class ServerSounds {
	/** One sound from the server. */
	@FunctionalInterface
	public interface Listener {
		/**
		 * @param id    the sound's id, such as "minecraft:block.note_block.harp"
		 * @param x     where it plays
		 * @param pitch its pitch as sent (0.5 to 2 for the game's own)
		 */
		void sound(String id, double x, double y, double z, float volume, float pitch);
	}

	private static final List<Listener> LISTENERS = new ArrayList<>();
	private static Listener[] listening = new Listener[0];
	private static boolean warned;

	private ServerSounds() {
	}

	/** Listens to the server's sounds; added once while an add-on starts. */
	public static void listen(Listener listener) {
		LISTENERS.add(listener);
		listening = LISTENERS.toArray(new Listener[0]);
	}

	/** @return whether anything listens: without a listener, Lumio skips reading the packet */
	public static boolean listened() {
		return listening.length > 0;
	}

	/** A sound from the server; called by Lumio on the game's thread. A listener that fails is reported once and never breaks the packet. */
	public static void received(String id, double x, double y, double z, float volume, float pitch) {
		for (Listener listener : listening) {
			try {
				listener.sound(id, x, y, z, volume, pitch);
			} catch (RuntimeException e) {
				if (!warned) {
					warned = true;
					Logs.warn("A listener of the server's sounds failed", e);
				}
			}
		}
	}
}
