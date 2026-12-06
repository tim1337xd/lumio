package dev.tim1337.lumio.api.experimental.draw;

/**
 * When text measured before may measure differently now: the Font setting switched (Lumio's font or the game's), the GUI scale changed, or the
 * fonts were loaded anew (a resource pack, the game's font options). Whatever keeps a text's width, layout or glyph run from frame to frame keeps
 * the {@link #generation()} it was made at and makes it again when the generation differs: one hook all such caches listen to, Lumio's own and an
 * add-on's alike. Render thread only.
 */
public final class TextMeasures {
	private static int generation;

	private TextMeasures() {
	}

	/** @return a number that changes whenever text measured before may measure differently now */
	public static int generation() {
		return generation;
	}

	/** For Lumio only: text may measure differently from now on, so every cache made before is old. */
	public static void changed() {
		generation++;
	}
}
