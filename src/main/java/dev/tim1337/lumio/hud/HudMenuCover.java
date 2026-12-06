package dev.tim1337.lumio.hud;

import dev.tim1337.lumio.api.experimental.util.HudCover;
import dev.tim1337.lumio.mixin.accessor.AbstractContainerScreenAccessor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the open menu with slots lies, and the add-ons' overlays on it, for the HUD elements that step back behind it ({@link HudInMenus}). Read
 * once per frame by the first panel drawn; the overlays at most once per {@link #AREAS_NANOS}. Render thread only.
 */
public final class HudMenuCover {
	/** The window of the menu with slots that is open (x, y, width, height), or null without one. */
	private static int[] window;
	private static final int[] WINDOW = new int[4];
	/** The places of the add-ons' menu overlays (inventory buttons, a chest's profit panel), collected at most once per this long. */
	private static final List<int[]> AREAS = new ArrayList<>();
	private static final long AREAS_NANOS = 4_000_000L;
	private static long areasAt;

	private HudMenuCover() {
	}

	/**
	 * @return the share of a HUD element's box that lies under the open menu's window or one of the add-ons' overlays on it, from 0 to 1; 0
	 *         without a menu with slots. For the elements that are no panels (the info bar), which step back like the panels do.
	 */
	public static float coveredByMenu(Minecraft client, int[] box) {
		if (box == null || !(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
			return 0f;
		}
		return HudInMenus.covered(box, window(screen), AREAS);
	}

	/** Reads the open screen. @return whether it is a menu with slots */
	static boolean read(Screen screen) {
		boolean open = screen instanceof AbstractContainerScreen<?>;
		window = null;
		if (open) {
			window = window(screen);
		} else {
			AREAS.clear();
		}
		return open;
	}

	/** @return the open menu's window as last read, or null without one */
	static int[] window() {
		return window;
	}

	/** @return the share of a box under the menu's window or its overlays, as last read */
	static float covered(int[] box) {
		return HudInMenus.covered(box, window, AREAS);
	}

	/** @return the open menu's window; the add-ons' own overlays on it are looked up once per frame for all elements */
	private static int[] window(Screen screen) {
		AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) screen;
		WINDOW[0] = accessor.lumio$left();
		WINDOW[1] = accessor.lumio$top();
		WINDOW[2] = accessor.lumio$width();
		WINDOW[3] = accessor.lumio$height();
		if (HudCover.replaced(screen)) {
			// an overlay stands in the window's place: the window is not on the screen and covers nothing
			WINDOW[2] = 0;
			WINDOW[3] = 0;
		}
		long now = System.nanoTime();
		if (now - areasAt > AREAS_NANOS) {
			areasAt = now;
			AREAS.clear();
			HudCover.areas(AREAS);
		}
		return WINDOW;
	}
}
