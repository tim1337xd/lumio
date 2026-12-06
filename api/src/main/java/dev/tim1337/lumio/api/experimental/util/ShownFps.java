package dev.tim1337.lumio.api.experimental.util;

import java.util.function.IntSupplier;

/**
 * The frame rate as Lumio shows it in its info bar and menu: the game's own count of the last second, calmed against flicker, and the limit in force while it
 * runs at it (a limit of 240 reads 240, not 237). So every place that names the frame rate names the same.
 */
public final class ShownFps {
	private static volatile IntSupplier source = () -> 0;

	private ShownFps() {
	}

	/** @return the frames per second to show; on the game's thread */
	public static int now() {
		return source.getAsInt();
	}

	/** Sets where it comes from; from Lumio, once at its start. */
	public static void from(IntSupplier shown) {
		source = shown;
	}
}
