package dev.tim1337.lumio.ui;

import dev.tim1337.lumio.api.experimental.motion.Spring;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/**
 * What the screens that are one glass window in the middle share: how the window springs open and shrinks away when it closes, and its surface.
 * A screen makes one, asks for the frame's seconds first, follows, and draws between {@link #push} and a pop of the pose.
 */
public final class WindowFrame {
	private static final float MOST_FRAME_SECONDS = 0.1f;
	/** From here on a closing window counts as gone. */
	private static final float GONE = 0.97f;

	private final Spring open = Spring.bouncy(Spring.GENTLE);
	private final Spring close = Spring.smooth(Spring.DEFAULT);
	private boolean closing;
	private long last = System.nanoTime();
	private float grown;
	private float gone;

	/** @return the seconds since the last frame, at most a tenth; asked once per frame */
	public float frameSeconds() {
		long now = System.nanoTime();
		float seconds = Math.min(MOST_FRAME_SECONDS, (now - last) / 1_000_000_000f);
		last = now;
		return seconds;
	}

	/** Moves the window by the frame of the Ui. @return whether it has closed, so the screen before it comes back */
	public boolean closed(Ui ui) {
		grown = open.follow(ui, 1f);
		gone = close.follow(ui, closing ? 1f : 0f);
		return closing && gone > GONE;
	}

	/** Starts closing, with its sound; the window is gone a moment later ({@link #closed}). */
	public void close() {
		if (!closing) {
			closing = true;
			UiSounds.play(UiSounds.Cue.CLOSE);
		}
	}

	public boolean closing() {
		return closing;
	}

	/** @return how opaque the window is, from 0 to 1 */
	public float fade() {
		return Mth.clamp(Math.min(grown, 1f - gone), 0f, 1f);
	}

	/** Scales what is drawn next about the window's middle, as far as it is open; the caller pops the pose. */
	public void push(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		var pose = graphics.pose();
		pose.pushMatrix();
		float scale = 0.92f + 0.08f * Math.min(grown, 1.04f) - 0.06f * gone;
		pose.translate(x + width / 2f, y + height / 2f);
		pose.scale(scale, scale);
		pose.translate(-(x + width / 2f), -(y + height / 2f));
	}

	/** Draws a window's surface with its edges, for a window whose content comes on top of both. */
	public static void surface(Ui ui, int x, int y, int width, int height, float radius, float alpha) {
		if (ui.palette.glass()) {
			Glass.body(ui, x, y, width, height, radius, alpha, true, UiGlow.Target.MENU);
			Glass.edges(ui, x, y, width, height, radius, alpha, true, UiGlow.Target.MENU);
		} else {
			HudStyle.panel(ui, x, y, width, height, radius, HudStyle.opacity() * alpha, UiGlow.Target.MENU, alpha);
		}
	}
}
