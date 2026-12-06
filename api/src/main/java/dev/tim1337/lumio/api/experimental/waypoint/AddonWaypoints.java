package dev.tim1337.lumio.api.experimental.waypoint;

/**
 * Temporary waypoints an add-on keeps up itself, such as the Hotspot Radar's guess: drawn exactly as the temporary waypoints from chat (the same
 * beam, color and label with the distance) and listed with them on the Waypoints page, where Save copies one into a group; never stored on
 * their own. The add-on moves and removes its own (by a key of its choosing); Lumio only lets them go on a world change. Lumio's own time limit, the most temporary waypoints and "remove when reached" are for the
 * chat's waypoints and do not apply. The main mod sets what shows them; without it nothing happens.
 */
public final class AddonWaypoints {
	/** How an add-on's waypoint is drawn. */
	public enum Look {
		/** As the chat's temporary waypoints: the slim beam, the block and the label, seen through walls as every waypoint. */
		BEAM,
		/**
		 * A flat marker on the block's top, no beam, shown through walls with its label and the distance (such as a burrow guess or the Hotspot
		 * Radar's guess, where a beam would hide what is around it).
		 */
		FLAT,
		/** The whole block outlined and tinted, at its real size at any distance, seen through walls with its label above (the Diana markers: guesses and burrows alike). */
		BLOCK,
		/** As {@link #BLOCK}, dimmer and never labelled: the lesser places beside a main one (a burrow guess's other candidates). */
		BLOCK_DIM,
		/** As {@link #BLOCK}, with the beam rising from it, also seen through walls (the main burrow guess, when the player asks for it). */
		BLOCK_BEAM,
		/** As {@link #BLOCK}, with a stronger outline, fill and glow: a find (a corpse the player has seen). */
		BLOCK_STRONG,
		/** As {@link #BLOCK}, with a thin outline and a faint fill: a place something may be (a corpse spot's guess). Ranks below a solid marker. */
		BLOCK_FAINT,
		/**
		 * A place another player posted (a shared rare mob, 2026-12-02): stronger than every other marker, so it is found first from afar: the whole
		 * block with a strong outline, fill and glow, a thicker slim beam (3 to 8 pixels at 1080 lines) with a soft glow in its color, and a label
		 * half as large again whose name (the text before its first " · ") is in the marker's color, the rest and the distance beside it as usual.
		 */
		SHARED
	}

	/**
	 * How an add-on's waypoint's text ranks where labels overlap on the screen: the one placed first shows, a later one that overlaps it fades out in
	 * its place. Since 2026-12-05 {@link #LOOK}, {@link #SEEN} and {@link #GUESS} rank alike, the nearer first: where two overlap, the farther fades.
	 */
	public enum Rank {
		/** By its distance: the nearer first. */
		LOOK,
		/** A thing seen where it is (a found burrow); ranks as {@link #LOOK}. */
		SEEN,
		/** A place something may be (a burrow guess); ranks as {@link #LOOK}. */
		GUESS,
		/** The marker the add-on's line points to (its current target): placed first, before every other rule but {@link #SHARED}, and never fades. */
		TARGET,
		/**
		 * A place another player posted (a shared rare mob): placed before every other, the current target too, and never gives way; of two such,
		 * the nearer first.
		 */
		SHARED
	}

	/** Shows the waypoints; set by the main mod. */
	public interface Shower {
		void show(String key, String name, int x, int y, int z);

		/** Shows one in a color of its own, with or without its label; without this, in the temporary waypoints' color with its label. */
		default void show(String key, String name, int x, int y, int z, int rgb, boolean label) {
			show(key, name, x, y, z);
		}

		/** Shows one in a look of its own; without this, as {@link #show(String, String, int, int, int, int, boolean)}. */
		default void show(String key, String name, int x, int y, int z, int rgb, boolean label, Look look) {
			show(key, name, x, y, z, rgb, label);
		}

		/** Sets the second line under one's label, or clears it with an empty text; without this, nothing. */
		default void note(String key, String text) {
		}

		/** Sets how one's text ranks where labels meet; without this, by its look. */
		default void rank(String key, Rank rank) {
		}

		/** Sets whether one's label shows its distance; without this, it does. */
		default void distance(String key, boolean shown) {
		}

		void remove(String key);
	}

	/**
	 * Hears the player's click on a chat line's "+ Waypoint", before Lumio makes its own temporary waypoint of it, so an add-on can show the place
	 * in its own way (such as a rare mob a player posted, as the add-on's marker for it). Called on the game's thread, only after the player's click.
	 */
	public interface ChatPicker {
		/**
		 * @param sender  who wrote the line, or "" when it is not known
		 * @param message what the player wrote (the text after the name and the colon), never a line of the game
		 * @param name    the place's name Lumio read from the message, or ""
		 * @return whether the add-on shows the place itself; Lumio then makes no waypoint of its own
		 */
		boolean picked(String sender, String message, int x, int y, int z, String name);
	}

	private static Shower shower;
	private static final java.util.List<ChatPicker> PICKERS = new java.util.concurrent.CopyOnWriteArrayList<>();

	private AddonWaypoints() {
	}

	/** Adds what hears the clicks on "+ Waypoint" in chat; an add-on calls it once when it starts. */
	public static void chatPicker(ChatPicker picker) {
		if (picker != null) {
			PICKERS.add(picker);
		}
	}

	/**
	 * Asks the add-ons whether one shows a place the player picked from chat; called by the main mod on a click of "+ Waypoint". An add-on that
	 * fails is skipped.
	 *
	 * @return whether an add-on shows it
	 */
	public static boolean picked(String sender, String message, int x, int y, int z, String name) {
		boolean[] shown = new boolean[1];
		for (ChatPicker picker : PICKERS) {
			dev.tim1337.lumio.api.experimental.util.Guard.run("chat waypoint picker " + picker.getClass().getName(),
				() -> shown[0] = picker.picked(sender == null ? "" : sender, message == null ? "" : message, x, y, z, name == null ? "" : name));
			if (shown[0]) {
				return true;
			}
		}
		return false;
	}

	/** Sets what shows them; called by the main mod when it starts. */
	public static void shower(Shower value) {
		shower = value;
	}

	/**
	 * Shows an add-on's waypoint, or moves and renames the one it shows under the same key. Called on the game's thread.
	 *
	 * @param key  the add-on's own key for it, such as "lumio-skyblock:hotspot"
	 * @param name the label, such as "Hotspot"
	 */
	public static void show(String key, String name, int x, int y, int z) {
		if (shower != null) {
			shower.show(key, name, x, y, z);
		}
	}

	/**
	 * As {@link #show(String, String, int, int, int)}, in a color of the add-on's choosing and with or without its label.
	 *
	 * @param rgb   the color (0xRRGGBB), or 0 for the temporary waypoints' own
	 * @param label whether the label (the name and the distance) shows
	 */
	public static void show(String key, String name, int x, int y, int z, int rgb, boolean label) {
		if (shower != null) {
			shower.show(key, name, x, y, z, rgb, label);
		}
	}

	/**
	 * As {@link #show(String, String, int, int, int, int, boolean)}, in a look of the add-on's choosing.
	 *
	 * @param look {@link Look#FLAT} for a flat marker without a beam, seen through walls
	 */
	public static void show(String key, String name, int x, int y, int z, int rgb, boolean label, Look look) {
		if (shower != null) {
			shower.show(key, name, x, y, z, rgb, label, look);
		}
	}

	/**
	 * Sets a second line under the label of an add-on's waypoint that shows (such as the warp hint "Castle · 180 m closer" under a Diana guess), or
	 * clears it with an empty text. A label with a note keeps a least size and stays bright however far it is, so the note stays readable. Kept
	 * while the waypoint is moved or renamed under the same key. Called on the game's thread.
	 */
	public static void note(String key, String text) {
		if (shower != null) {
			shower.note(key, text == null ? "" : text);
		}
	}

	/**
	 * Sets how the text of an add-on's waypoint that shows ranks where labels overlap on the screen ({@link Rank#LOOK} until set): the add-on's
	 * current target first, never faded; else the nearer. Kept while the waypoint is moved or renamed under the same key.
	 * Called on the game's thread.
	 */
	public static void rank(String key, Rank rank) {
		if (shower != null) {
			shower.rank(key, rank == null ? Rank.LOOK : rank);
		}
	}

	/**
	 * Sets whether the label of an add-on's waypoint that shows names its distance (shown until set): without it the label is its name alone
	 * ("Guess" for "Guess 109 m") and the note under it stays. Kept while the waypoint is moved or renamed under the same key. Called on the game's thread.
	 */
	public static void distance(String key, boolean shown) {
		if (shower != null) {
			shower.distance(key, shown);
		}
	}

	/** Takes an add-on's waypoint away; nothing happens when it does not show. Called on the game's thread. */
	public static void remove(String key) {
		if (shower != null) {
			shower.remove(key);
		}
	}
}
