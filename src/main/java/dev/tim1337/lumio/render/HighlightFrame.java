package dev.tim1337.lumio.render;

/**
 * One frame of Lumio's outline ({@link HighlightOutlines}), as plain state: the entities the frame extracted with Lumio's outline, by slot, with their
 * colors; the widest line and glow they asked for; and whether the game drew its outline target anew. The outline is laid only when both hold, so it
 * is never made from an earlier frame's silhouettes. Plain logic, tested without the game.
 */
final class HighlightFrame {
	/** The most entities with their own slot in a frame; the code's red channel holds the slot from 1. */
	static final int MOST_SLOTS = 255;
	/** The mark of a code in green and blue: the shaders tell Lumio's silhouettes from the game's own glow by it. */
	static final int MARK = 0x137B;
	/** The widest line and glow, in screen pixels: the reach of the passes. */
	static final float MOST_WIDTH = 8f;
	static final float MOST_GLOW = 24f;

	private final int[] slotIds = new int[MOST_SLOTS];
	private final int[] slotColors = new int[MOST_SLOTS];
	private int slots;
	private float width;
	private float glow;
	private boolean silhouettesDrawn;

	/** A new frame: nothing asked, no silhouettes drawn. */
	void reset() {
		slots = 0;
		width = 0f;
		glow = 0f;
		silhouettesDrawn = false;
	}

	/**
	 * An entity the frame extracts gets its outline color: with Lumio's outline the code of its slot (the same slot for the same entity within the
	 * frame), and its line and glow count for the frame.
	 *
	 * @return the code to draw the entity with into the outline target; its own color when every slot is taken
	 */
	int code(int entityId, int color, float lineWidth, float glowWidth) {
		ask(lineWidth, glowWidth);
		for (int i = 0; i < slots; i++) {
			if (slotIds[i] == entityId) {
				slotColors[i] = color;
				return (i + 1) << 16 | MARK;
			}
		}
		if (slots == MOST_SLOTS) {
			return color;
		}
		slotIds[slots] = entityId;
		slotColors[slots] = color;
		return ++slots << 16 | MARK;
	}

	/** A line and glow asked for in this frame; the widest are kept, within their bounds. */
	void ask(float lineWidth, float glowWidth) {
		if (lineWidth > 0f) {
			width = Math.max(width, Math.min(lineWidth, MOST_WIDTH));
			glow = Math.max(glow, Math.min(Math.max(glowWidth, 0f), MOST_GLOW));
		}
	}

	/** The game is about to draw its outline target: whether it draws silhouettes into it anew. */
	void silhouettes(boolean drawn) {
		silhouettesDrawn |= drawn;
	}

	/** @return whether an entity the frame extracted asked for Lumio's outline */
	boolean asked() {
		return width > 0f;
	}

	/** @return whether the outline is laid in this frame: asked for, and the game drew this frame's silhouettes */
	boolean lays() {
		return asked() && silhouettesDrawn;
	}

	float width() {
		return width;
	}

	float glow() {
		return glow;
	}

	int slots() {
		return slots;
	}

	/** @return the color of a slot (from 0) as 0xRRGGBB */
	int color(int slot) {
		return slotColors[slot];
	}

	/** @return whether a color is a code of Lumio's outline, and which slot (from 0) it names; -1 for any other color */
	static int slotOf(int code) {
		return (code & 0xFFFF) == MARK && (code >> 16 & 0xFF) > 0 ? (code >> 16 & 0xFF) - 1 : -1;
	}
}
