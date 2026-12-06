package dev.tim1337.lumio.api.experimental.draw;

import dev.tim1337.lumio.api.draw.Canvas;

import java.util.HashMap;
import java.util.Map;

/**
 * Bold text measured, cut and shadowed as it is really drawn. The game's pixel font has no bold of its own: its bold is every glyph drawn twice, one
 * font pixel apart, so every glyph is a font pixel wider; and since the two copies show where see-through text lies over itself, see-through bold
 * text is drawn once, in the regular face, with the regular widths. So in that font the width of bold text depends on its color, and a see-through
 * shadow drawn as bold text of its own had other letter places than the name it lay under (2026-12-02). Place and cut bold text with
 * {@link #width} and {@link #fit}, and draw its shadow with {@link #shadow}. In Lumio's font, which has a real bold face, all of it is the bold
 * face's. Render thread only.
 */
public final class BoldText {
	/** From this opacity (of 255) the two copies of the pixel font's bold are not told apart, and bold text is drawn as bold; below it once. */
	public static final int OPAQUE_ENOUGH = 0xF4;
	private static final String CUT = "...";

	/** A text cut to a room, with all it depends on (part of the screen may keep the other font, without a new generation): it is asked for every frame. */
	private record Fitted(float room, float scale, float zoom, boolean pixelFont, boolean bold, int generation, String text) {
	}

	private static final Map<String, Fitted> FITTED = new HashMap<>();
	private static final int MOST_FITTED = 500;

	/** Set while a shadow is drawn under text that is drawn bold: the shadow has the same face, however see-through it is. */
	private static boolean underBold;

	private BoldText() {
	}

	/** @return whether bold text of this opacity (0 to 255) is drawn in the bold face; otherwise in the regular one */
	public static boolean drawnBold(boolean pixelFont, int alpha) {
		return !pixelFont || underBold || alpha >= OPAQUE_ENOUGH;
	}

	/** @return whether bold text in this color is drawn in the bold face now, in the current font and at the current opacity */
	public static boolean drawnBold(int color) {
		return drawnBold(Draw.pixelFont(), Draw.faded(color) >>> 24);
	}

	/** @return the width of text as {@link Canvas#textAtScaledBold} draws it in this color, in menu pixels: what it is right-aligned or centered by */
	public static float width(Canvas ui, String text, float scale, int color) {
		return drawnBold(color) ? ui.boldWidthScaled(text, scale) : ui.widthScaled(text, scale);
	}

	/** @return the text, shortened with "..." when {@link Canvas#textAtScaledBold} draws it wider than the room in this color */
	public static String fit(Canvas ui, String text, float room, float scale, int color) {
		if (width(ui, text, scale, color) <= room) {
			return text;
		}
		boolean bold = drawnBold(color);
		Fitted known = FITTED.get(text);
		if (known != null && known.room() == room && known.scale() == scale && known.zoom() == Draw.zoom() && known.pixelFont() == Draw.pixelFont()
			&& known.bold() == bold && known.generation() == TextMeasures.generation()) {
			return known.text();
		}
		int length = text.length();
		while (length > 0 && width(ui, text.substring(0, length) + CUT, scale, color) > room) {
			length--;
		}
		String cut = text.substring(0, length).stripTrailing() + CUT;
		if (FITTED.size() >= MOST_FITTED) {
			FITTED.clear();
		}
		FITTED.put(text, new Fitted(room, scale, Draw.zoom(), Draw.pixelFont(), bold, TextMeasures.generation(), cut));
		return cut;
	}

	/**
	 * Draws the shadow (or another see-through copy) of bold text: in the face the text itself is drawn in, so every letter lies under its own.
	 *
	 * @param shadow the copy's color
	 * @param color  the color the text itself is drawn in
	 */
	public static void shadow(Canvas ui, String text, float x, float y, float scale, int shadow, int color) {
		if (!drawnBold(color)) {
			ui.textAtScaled(text, x, y, scale, shadow);
			return;
		}
		boolean before = underBold;
		underBold = true;
		try {
			ui.textAtScaledBold(text, x, y, scale, shadow);
		} finally {
			underBold = before;
		}
	}
}
