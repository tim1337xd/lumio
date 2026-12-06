package dev.tim1337.lumio.features.visual.hud;

import com.mojang.blaze3d.platform.Monitor;

import net.minecraft.client.Minecraft;

/**
 * The frame rate that is shown, the same wherever it is ({@link dev.tim1337.lumio.api.experimental.util.ShownFps}). The game counts a little under its limit,
 * so within {@link #LIMIT_BAND} of it the limit itself is shown. Elsewhere a value stays until it moved by a few frames or percent, against flicker; reaching
 * the limit and leaving it show at once.
 */
final class FpsReading {
	/** No limit in force. */
	static final int UNLIMITED = 0;
	/** How near to the limit counts as running at it, as a share of it. */
	private static final double LIMIT_BAND = 0.02;
	/** The shown value changes only by at least this much, or this share of it, so it does not flicker between close values. */
	private static final int LEAST_CHANGE = 3;
	private static final int CHANGE_SHARE = 20;
	/** The options' value that means no limit. */
	private static final int OPTION_UNLIMITED = 260;
	private static final long READ_NANOS = 1_000_000_000L;

	private static final FpsReading GAME = new FpsReading();
	private static long readAt;

	private int shown = -1;
	private boolean atLimit;

	/** @return the frame rate to show in the running game, read once per second whoever asks */
	static int now() {
		long now = System.nanoTime();
		if (GAME.shown < 0 || now - readAt >= READ_NANOS) {
			readAt = now;
			Minecraft client = Minecraft.getInstance();
			GAME.read(client.getFps(), limit(client));
		}
		return GAME.shown;
	}

	/** @return the limit in force: the game's (lower in its menus and while the player is away), or the display's refresh rate with VSync where that is lower */
	private static int limit(Minecraft client) {
		float refresh = 0f;
		if (client.options.enableVsync().get()) {
			Monitor monitor = client.getWindow().findBestMonitor();
			refresh = monitor == null ? 0f : monitor.currentMode().getRefreshRate();
		}
		return limit(client.getFramerateLimitTracker().getFramerateLimit(), refresh);
	}

	/**
	 * @param option  the game's limit, {@value #OPTION_UNLIMITED} or more for none
	 * @param refresh the display's refresh rate while VSync is on, else 0
	 */
	static int limit(int option, float refresh) {
		int own = option >= OPTION_UNLIMITED || option <= 0 ? UNLIMITED : option;
		int display = Math.round(refresh);
		return display <= 0 ? own : own == UNLIMITED ? display : Math.min(own, display);
	}

	/** @param limit the limit in force, or {@link #UNLIMITED}. @return what is shown after this measurement */
	int read(int measured, int limit) {
		if (limit != UNLIMITED && Math.abs(measured - limit) <= limit * LIMIT_BAND) {
			shown = limit;
			atLimit = true;
		} else if (atLimit || shown < 0 || Math.abs(measured - shown) >= Math.max(LEAST_CHANGE, shown / CHANGE_SHARE)) {
			shown = measured;
			atLimit = false;
		}
		return shown;
	}
}
