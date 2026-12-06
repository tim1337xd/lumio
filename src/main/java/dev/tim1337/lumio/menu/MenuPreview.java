package dev.tim1337.lumio.menu;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.ui.Glass;
import dev.tim1337.lumio.ui.HudStyle;
import dev.tim1337.lumio.ui.FeaturePreview;
import dev.tim1337.lumio.ui.PagePreview;
import dev.tim1337.lumio.ui.Palette;
import dev.tim1337.lumio.ui.Ui;
import dev.tim1337.lumio.ui.UiGlow;
import dev.tim1337.lumio.ui.controls.SwitchControl;

/** A card of the menu and the HUD over the world that is behind the window now, drawn as the theme, the accent, the glass and the glow currently make them look. */
final class MenuPreview implements PagePreview {
	private static final String NOTE = "The menu and the HUD over your world, live while you change things.";
	/** Room beside and above the card and the HUD, in menu pixels. */
	private static final int SIDE = 12;
	private static final int PAD = 10;
	private static final int TILE = 16;
	/** The three rows of the card (a setting, a slider, a button) are this far apart, middle to middle, with the padding above and below. */
	private static final int ROW = 24;
	private static final int BUTTON_HEIGHT = 22;
	private static final int CARD_HEIGHT = 2 * PAD + 3 * ROW;
	private static final int BAR_HEIGHT = 20;
	private static final int HOTBAR_HEIGHT = 26;
	private static final int HOTBAR_SLOTS = 9;
	private static final int HOTBAR_INSET = 3;
	private static final int HOTBAR_GAP = 2;
	private static final int CHOSEN_SLOT = 2;
	private static final int HUD_GAP = 6;
	private static final int BAR_TILE = 10;
	private static final int BAR_PAD = 8;
	private static final String BAR_TEXT = "Your song · 14:32";
	/** How far the sample slider is filled. */
	private static final float SLIDER = 0.55f;

	@Override
	public String note() {
		return NOTE;
	}

	@Override
	public boolean shownOn(String tab) {
		return !MenuFeature.NO_PREVIEW.contains(tab);
	}

	@Override
	public boolean tall() {
		return true;
	}

	@Override
	public void draw(Ui ui, int x, int y, int width, int height) {
		if (!Glass.world(ui, x, y, width, height, Radius.LG)) {
			// without the shader nothing can look through the window: a painted scene stands in for the world
			FeaturePreview.backdrop(ui, x, y, width, height, Radius.LG);
		}
		int inner = width - 2 * SIDE;
		drawCard(ui, x + SIDE, y + SIDE, inner);
		drawHud(ui, x + SIDE, y + height - SIDE - HOTBAR_HEIGHT - HUD_GAP - BAR_HEIGHT, inner);
	}

	/** The HUD as the game draws it, in its own theme: an info bar and a hotbar. */
	private static void drawHud(Ui ui, int left, int top, int width) {
		HudStyle.setPanelTheme(ModFeatures.MENU.hudTheme());
		try {
			HudStyle.panel(ui, left, top, width, BAR_HEIGHT, Radius.box(BAR_HEIGHT), HudStyle.opacity(), UiGlow.Target.HUD, 1f);
			int middle = top + BAR_HEIGHT / 2;
			ui.rounded(left + BAR_PAD, middle - BAR_TILE / 2, BAR_TILE, BAR_TILE, Radius.XS, ui.accent);
			ui.textMiddle(BAR_TEXT, left + BAR_PAD + BAR_TILE + BAR_PAD / 2, middle, HudStyle.text());
			int barTop = top + BAR_HEIGHT + HUD_GAP;
			HudStyle.panel(ui, left, barTop, width, HOTBAR_HEIGHT, Radius.MD, HudStyle.opacity(), UiGlow.Target.HUD, 1f);
			int slotWidth = (width - 2 * HOTBAR_INSET - (HOTBAR_SLOTS - 1) * HOTBAR_GAP) / HOTBAR_SLOTS;
			int slotHeight = HOTBAR_HEIGHT - 2 * HOTBAR_INSET;
			for (int slot = 0; slot < HOTBAR_SLOTS; slot++) {
				int slotX = left + HOTBAR_INSET + slot * (slotWidth + HOTBAR_GAP);
				ui.rounded(slotX, barTop + HOTBAR_INSET, slotWidth, slotHeight, Radius.XS, HudStyle.slot());
				if (slot == CHOSEN_SLOT) {
					ui.ring(slotX, barTop + HOTBAR_INSET, slotWidth, slotHeight, Radius.XS, 1, ui.accent);
				}
			}
		} finally {
			HudStyle.setPanelTheme(null);
		}
	}

	/** Draws a card of the menu, large across the preview: a setting with its switch, a slider and a button. */
	private static void drawCard(Ui ui, int panelX, int panelY, int panelWidth) {
		HudStyle.panel(ui, panelX, panelY, panelWidth, CARD_HEIGHT, Radius.XL, HudStyle.opacity(), UiGlow.Target.MENU, 1f);
		Palette palette = HudStyle.palette();
		int left = panelX + PAD;
		int right = panelX + panelWidth - PAD;
		// a setting with its switch
		int settingY = panelY + PAD + ROW / 2;
		ui.rounded(left, settingY - TILE / 2, TILE, TILE, Radius.XS, ui.accent);
		ui.textMiddle("A setting", left + TILE + 7, settingY, palette.text());
		SwitchControl.draw(ui, right - SwitchControl.TRACK_WIDTH, settingY - SwitchControl.TRACK_HEIGHT / 2, 1f, 0f, 0f);
		// a slider
		int sliderY = settingY + ROW;
		ui.textMiddle("Size", left, sliderY, palette.textSecondary());
		int trackX = left + 34;
		int trackWidth = right - trackX;
		ui.rounded(trackX, sliderY - 2, trackWidth, 4, Radius.pill(4), palette.trackOff());
		int filled = Math.round(trackWidth * SLIDER);
		ui.rounded(trackX, sliderY - 2, filled, 4, Radius.pill(4), ui.accent);
		ui.roundedSmooth(trackX + filled - 6f, sliderY - 6f, 12f, 12f, 6f, palette.knob());
		// a button in the accent color
		int buttonY = sliderY + ROW - BUTTON_HEIGHT / 2;
		ui.rounded(left, buttonY, right - left, BUTTON_HEIGHT, Radius.SM, ui.accent);
		ui.textCentered("Button", (left + right) / 2, buttonY + BUTTON_HEIGHT / 2, 0xFFFFFFFF);
	}
}
