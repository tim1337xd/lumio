package dev.tim1337.lumio.features.waypoints;

/**
 * What a waypoint's label says: its name, and its distance where its group's label names it (an add-on's flat marker always, unless the add-on
 * left it out, such as the Diana markers within 50 blocks). Where labels meet it is always the whole text ({@link LabelFade}). Plain logic, tested
 * without the game.
 */
final class LabelText {
	/** An easing width this near its target counts as there, in GUI pixels. */
	private static final float SETTLED_PIXELS = 0.05f;

	private LabelText() {
	}

	/**
	 * @param named    whether the label names a distance by its kind: its group's label is "name and distance", or it is an add-on's flat marker
	 * @param allowed  whether the waypoints' look shows distances at all
	 * @param leftOut  whether the add-on asked for its point's label without the distance
	 * @return whether the label shows its distance
	 */
	static boolean showsDistance(boolean named, boolean allowed, boolean leftOut) {
		return named && allowed && !leftOut;
	}

	/**
	 * @param before the width the label was placed by last frame, below 0 for none (it starts at its own)
	 * @param width  its text's drawn width now
	 * @param step   how far toward it this frame, 0 to 1
	 * @return the width to place it by: on the way to its drawn width, there once within a twentieth of a pixel
	 */
	static float eased(float before, float width, float step) {
		if (before < 0f) {
			return width;
		}
		float next = before + (width - before) * step;
		return Math.abs(width - next) < SETTLED_PIXELS ? width : next;
	}

	/**
	 * @return the headline of a posted place's label (a shared rare mob, 2026-12-02): the text before the first {@code split} ("Sphinx" of
	 *         "Sphinx · Friend ·"), or the whole name without one
	 */
	static String postedHead(String name, String split) {
		int at = name.indexOf(split);
		return at > 0 ? name.substring(0, at) : name;
	}

	/**
	 * @return what stands beside a posted place's headline at the distance's size: the rest of its name without a dot at its end ("Friend"), then
	 *         the distance after a dot ("Friend · 84 m"); only one of them when the other is empty
	 */
	static String postedRest(String name, String split, String distance) {
		int at = name.indexOf(split);
		String rest = at > 0 ? name.substring(at + split.length()).strip() : "";
		String dot = split.strip();
		if (rest.endsWith(dot)) {
			rest = rest.substring(0, rest.length() - dot.length()).strip();
		}
		if (rest.isEmpty()) {
			return distance;
		}
		return distance.isEmpty() ? rest : rest + split + distance;
	}
}
