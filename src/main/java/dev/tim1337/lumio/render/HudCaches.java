package dev.tim1337.lumio.render;

import dev.tim1337.lumio.api.experimental.util.Logs;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Mods that keep HUD elements as a picture and draw them anew only now and then (Gnetum). Lumio's glass and the Colored theme's colors are made anew in every
 * frame from what lies behind them and from this frame's values, so an element that draws them cannot be kept as a picture: kept, it shows this frame's glass
 * in one frame and an older picture in the next, and the panels and the menu flicker. Such an element is handed back to be drawn every frame, through the call
 * Gnetum itself makes for an element it cannot keep ({@code Gnetum.disableCachingForCurrentElement}); Gnetum does that only for elements on its "Auto", one the
 * player set to always keep stays kept. Without Gnetum nothing here runs; when Gnetum no longer has that call, Lumio starts as always and only this is left out.
 */
public final class HudCaches {
	private static final String GNETUM = "gnetum";
	private static final String REASON = "Lumio's glass and colors are drawn anew every frame";
	private static volatile GnetumHooks hooks;

	static {
		if (FabricLoader.getInstance().isModLoaded(GNETUM)) {
			hooks = GnetumHooks.bind(GnetumHooks.CLASS);
			if (hooks != null) {
				Logs.info("Gnetum is installed: HUD elements with Lumio's glass are drawn every frame, not kept as a picture");
			} else {
				Logs.warn("Gnetum is installed, but not in a form Lumio knows: Lumio's glass may flicker where Gnetum keeps the HUD as a picture");
			}
		}
	}

	private HudCaches() {
	}

	/** Lumio draws glass or the Colored colors here: an element that Gnetum is keeping as a picture is handed back to be drawn every frame. */
	public static void drawnLive() {
		GnetumHooks now = hooks;
		if (now == null) {
			return;
		}
		try {
			now.drawnLive(REASON);
		} catch (Throwable error) {
			hooks = null;
			Logs.warn("Gnetum's elements could not be handed back: Lumio's glass may flicker where Gnetum keeps the HUD as a picture", error);
		}
	}
}
