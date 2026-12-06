package dev.tim1337.lumio.ui;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;

/**
 * The colors of Plain panels: text stands on the game itself, with only its outline and the veil behind it. Every color is lifted toward white,
 * keeping its hue, until it reads with a contrast of at least {@link #LEAST_CONTRAST} against mid grey seen through the glyph's outline: plain mid
 * grey alone allows no light color that much (even white has 3.95:1), so the outline is what carries the contrast, and it is counted at the
 * opacity it is drawn with. Muted text is lighter than on glass for the same reason. Plain logic, tested without the game.
 */
public final class PlainColors {
	/** The contrast every Plain text color reaches at least (WCAG AA for body text). */
	public static final double LEAST_CONTRAST = 4.5;
	/** Mid grey, the scene the contrast is measured on: a bright grey sky, stone, a lit wall. */
	public static final int MID_GREY = 0xFF808080;
	/** How opaque the dark outline of every Plain glyph is; the shader draws it with this opacity. */
	public static final float OUTLINE_OPACITY = 0.85f;
	/** The outline's color: near black, a little blue so it does not look dirty over warm scenes. */
	public static final int OUTLINE_RGB = 0x05060A;
	/** How strong the soft shadow under the outline is. */
	public static final float SHADOW_OPACITY = 0.5f;
	/** Muted (grey) text is at least this light on Plain: lighter than on glass, as nothing behind it sets it apart. */
	private static final double MUTED_LUMINANCE = 0.42;
	/** A color whose channels lie this close together is a grey. */
	private static final int GREY_SPREAD = 40;
	/** The step a color is lifted by toward white at a time. */
	private static final float LIFT_STEP = 0.04f;
	private static final int MOST_CACHED = 512;
	private static final Int2IntOpenHashMap LIFTED = new Int2IntOpenHashMap();

	/** Muted text on Plain: lighter than the glass theme's (0xCCCCD4), as nothing behind it sets it apart. */
	public static final int MUTED = 0xFFE0E0E8;
	/** Plain's own colors, whatever the theme: white text and light muted text, as both stand on the game with their outline. */
	public static Palette palette() {
		return Holder.PALETTE;
	}

	/** Made on first use: the themes are not needed before. */
	private static final class Holder {
		static final Palette PALETTE = made();
	}

	private PlainColors() {
	}

	private static Palette made() {
		Palette glass = MacTheme.GLASS.palette();
		return new Palette(glass.window(), glass.windowBorder(), glass.sidebar(), glass.card(), glass.cardBorder(), 0xFFFFFFFF, MUTED, glass.trackOff(),
			glass.knob(), glass.onKnob(), glass.control(), glass.controlBorder(), glass.hover(), 0xFFFFFFFF, MUTED, 0, true);
	}

	/** @return the color the outline makes of mid grey around a glyph: what its fill is read against */
	public static int backdrop() {
		return mix(MID_GREY & 0xFFFFFF, OUTLINE_RGB, OUTLINE_OPACITY) | 0xFF000000;
	}

	/** @return the color lifted until it reads on the Plain backdrop, with its own opacity; cached per color */
	public static int readable(int argb) {
		int rgb = argb & 0xFFFFFF;
		int found = LIFTED.getOrDefault(rgb, -1);
		if (found < 0) {
			found = lift(rgb);
			if (LIFTED.size() >= MOST_CACHED) {
				LIFTED.clear();
			}
			LIFTED.put(rgb, found);
		}
		return argb & 0xFF000000 | found;
	}

	/** @return the color (0xRRGGBB) mixed toward white in small steps until its contrast on the backdrop is enough */
	static int lift(int rgb) {
		double backdrop = luminance(backdrop());
		int color = rgb;
		for (float amount = LIFT_STEP; (contrast(luminance(color), backdrop) < LEAST_CONTRAST || muted(rgb) && luminance(color) < MUTED_LUMINANCE) && amount <= 1f;
			amount += LIFT_STEP) {
			color = mix(rgb, 0xFFFFFF, amount);
		}
		return color & 0xFFFFFF;
	}

	private static boolean muted(int rgb) {
		int r = rgb >> 16 & 0xFF;
		int g = rgb >> 8 & 0xFF;
		int b = rgb & 0xFF;
		return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < GREY_SPREAD;
	}

	/** @return the contrast of two colors given as 0xRRGGBB (alpha ignored), as WCAG defines it: from 1 to 21 */
	public static double contrast(int a, int b) {
		return contrast(luminance(a), luminance(b));
	}

	private static double contrast(double a, double b) {
		return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
	}

	/** @return the relative luminance of a color, as WCAG defines it */
	public static double luminance(int rgb) {
		return 0.2126 * linear(rgb >> 16 & 0xFF) + 0.7152 * linear(rgb >> 8 & 0xFF) + 0.0722 * linear(rgb & 0xFF);
	}

	private static double linear(int channel) {
		double c = channel / 255.0;
		return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
	}

	private static int mix(int from, int to, float amount) {
		int r = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * amount);
		int g = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * amount);
		int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * amount);
		return r << 16 | g << 8 | b;
	}
}
