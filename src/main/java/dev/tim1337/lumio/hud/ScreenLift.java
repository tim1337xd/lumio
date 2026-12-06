package dev.tim1337.lumio.hud;

import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.FeatureManager;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import dev.tim1337.lumio.ui.HudStyle;

/**
 * Panels meant to be used while a menu is open (their {@code usedInMenus}, such as the Diana trackers with their range switch) are drawn above the
 * screen's dim and blur, at full brightness, and still under the screen's own content (2026-11-28): the HUD pass leaves them out while a screen draws
 * its background, and they are drawn at the end of that background instead, before a menu draws its own picture over it. So where a panel lies
 * under the inventory, the inventory wins. Each is dimmed like the game behind the screen, and whole while the mouse is over it, with a 0.1 s
 * fade (2026-11-28). Every other panel stays as it is, under the screen's dimming.
 */
public final class ScreenLift {
	/** The screen whose background was drawn last; while it is open, the lifted panels wait for its background. */
	private static Screen seen;
	private static boolean drawing;
	/** The dimming over a lifted panel, as the game's own behind a screen; its fade in and out, in seconds. */
	private static final float DIM_OPACITY = 0.75f;
	private static final int DIM_RGB = 0x101010;
	private static final float FADE_SECONDS = 0.1f;
	private static final float NANOS_PER_SECOND = 1_000_000_000f;

	private ScreenLift() {
	}

	/** @return whether the HUD pass leaves this panel for the screen's background, drawn later in the frame */
	static boolean waitsForScreen(Minecraft client, boolean usedInMenus) {
		return usedInMenus && !drawing && client.gui.screen() != null && client.gui.screen() == seen;
	}

	/** At the end of a screen's background: draws the lifted panels there. */
	public static void afterBackground(Screen screen, GuiGraphicsExtractor graphics) {
		Minecraft client = Minecraft.getInstance();
		// only over a menu with slots or the chat, where such panels are used; the pause menu, Lumio's menu and the HUD editor keep them under
		if (!(screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) && !(screen instanceof net.minecraft.client.gui.screens.ChatScreen)) {
			seen = null;
			return;
		}
		seen = screen;
		if (client.gui.hud.isHidden()) {
			return;
		}
		DeltaTracker delta = client.getDeltaTracker();
		double mouseX = client.mouseHandler.xpos() * client.getWindow().getGuiScaledWidth() / Math.max(1, client.getWindow().getScreenWidth());
		double mouseY = client.mouseHandler.ypos() * client.getWindow().getGuiScaledHeight() / Math.max(1, client.getWindow().getScreenHeight());
		long now = System.nanoTime();
		dev.tim1337.lumio.ui.Ui ui = null;
		drawing = true;
		try {
			for (Feature feature : FeatureManager.features()) {
				if (feature instanceof HudPanelFeature panel && panel.usedInMenusNow()) {
					panel.render(graphics, delta);
					if (!panel.hudShown()) {
						continue;
					}
					// dimmed like the game behind the screen, until the mouse is over it: then whole, in a short fade both ways
					int[] box = panel.hudBounds();
					boolean over = mouseX >= box[0] && mouseY >= box[1] && mouseX < box[0] + box[2] && mouseY < box[1] + box[3];
					float step = panel.liftedAt == 0L ? 1f : Math.min(1f, (now - panel.liftedAt) / NANOS_PER_SECOND / FADE_SECONDS);
					panel.liftedAt = now;
					panel.lift = over ? Math.min(1f, panel.lift + step) : Math.max(0f, panel.lift - step);
					if (panel.lift < 1f && !panel.plain()) {
						if (ui == null) {
							ui = new dev.tim1337.lumio.ui.Ui(graphics, client.font, HudStyle.palette(), dev.tim1337.lumio.ModFeatures.MENU.accentArgb(), 0f, false);
						}
						graphics.nextStratum();
						int alpha = Math.round(DIM_OPACITY * (1f - panel.lift) * 255f);
						ui.rounded(box[0], box[1], box[2], box[3], panel.hudRadius(), alpha << 24 | DIM_RGB);
					}
				}
			}
		} finally {
			drawing = false;
		}
	}
}
