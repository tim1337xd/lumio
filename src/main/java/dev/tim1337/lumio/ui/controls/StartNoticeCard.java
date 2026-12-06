package dev.tim1337.lumio.ui.controls;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.ui.Palette;
import dev.tim1337.lumio.ui.Toasts;
import dev.tim1337.lumio.ui.Ui;
import dev.tim1337.lumio.ui.UiSounds;
import dev.tim1337.lumio.util.StartCrashCheck;

import net.minecraft.client.Minecraft;

import java.util.List;

/**
 * The card at the top of the home page that tells about the Minecraft 26.3 start crash and the launcher option that avoids it
 * ({@link StartCrashCheck}), with "Copy option" and "Don't show again". Shown only where the crash is known and the option is missing.
 */
final class StartNoticeCard {
	private static final String TEXT = "Minecraft 26.3 can crash while starting on some PCs. Adding " + StartCrashCheck.OPTION
		+ " to the Java arguments in your launcher avoids it.";
	private static final String COPY = "Copy option";
	private static final String HIDE = "Don't show again";
	private static final int PAD = 10;
	private static final int TILE = 20;
	private static final int TILE_ICON = 13;
	private static final int TEXT_GAP = 8;
	private static final int LINE = 11;
	private static final int MOST_LINES = 3;
	private static final int BUTTON_GAP = 8;
	private static final int BUTTON_HEIGHT = 16;
	private static final int BUTTON_PAD = 8;
	/** Room between the text and the buttons under it. */
	private static final int ROW_GAP = 6;
	/** The card's tint: the system's orange, as a caution, faint over the card. */
	private static final float TINT = 0.12f;

	private final Runnable onChanged;
	private List<String> lines = List.of(TEXT);
	private float copyHover;
	private float hideHover;
	// where the buttons were drawn in the last frame, for clicks
	private int copyX;
	private int hideX;
	private int buttonsY;
	private int copyWidth;
	private int hideWidth;

	StartNoticeCard(Runnable onChanged) {
		this.onChanged = onChanged;
	}

	/** @return whether the card shows: where the start crash is known, the option is missing and the player has not hidden it */
	boolean shown() {
		return StartCrashCheck.applies() && !ModFeatures.MENU.startNoticeHidden();
	}

	/** @return the card's height at a width, its text wrapped to it */
	int height(Ui ui, int width) {
		lines = ui.wrap(TEXT, textRoom(width), MOST_LINES);
		return PAD + lines.size() * LINE + ROW_GAP + BUTTON_HEIGHT + PAD;
	}

	private static int textRoom(int width) {
		return width - 2 * PAD - TILE - TEXT_GAP;
	}

	void draw(Ui ui, int mouseX, int mouseY, int x, int y, int width, int height) {
		Palette palette = ui.palette;
		int orange = 0xFF000000 | SystemColors.ORANGE_RGB;
		ui.rounded(x, y, width, height, Radius.LG, palette.card());
		ui.rounded(x, y, width, height, Radius.LG, Ui.withOpacity(orange, TINT));
		ui.ring(x, y, width, height, Radius.LG, 1, palette.cardBorder());
		ui.iconTile("warning", x + PAD, y + PAD, TILE, TILE_ICON, Radius.SM, orange, 0xFFFFFFFF);
		int textX = x + PAD + TILE + TEXT_GAP;
		for (int i = 0; i < lines.size(); i++) {
			ui.text(lines.get(i), textX, y + PAD + 1 + i * LINE, palette.text());
		}
		buttonsY = y + PAD + lines.size() * LINE + ROW_GAP;
		copyX = textX;
		copyWidth = ui.width(COPY) + 2 * BUTTON_PAD;
		hideX = copyX + copyWidth + BUTTON_GAP;
		hideWidth = ui.width(HIDE) + 2 * BUTTON_PAD;
		copyHover = ui.approach(copyHover, Ui.over(mouseX, mouseY, copyX, buttonsY, copyWidth, BUTTON_HEIGHT) ? 1f : 0f, Ui.HOVER_RATE);
		hideHover = ui.approach(hideHover, Ui.over(mouseX, mouseY, hideX, buttonsY, hideWidth, BUTTON_HEIGHT) ? 1f : 0f, Ui.HOVER_RATE);
		// Copy option is the button that does what the card asks; Don't show again is a quiet one
		ui.rounded(copyX, buttonsY, copyWidth, BUTTON_HEIGHT, Radius.SM, Ui.mix(palette.card(), palette.hover(), 0.5f + 0.5f * copyHover));
		ui.ring(copyX, buttonsY, copyWidth, BUTTON_HEIGHT, Radius.SM, 1, palette.cardBorder());
		ui.text(COPY, copyX + BUTTON_PAD, buttonsY + 4, palette.text());
		if (hideHover > 0.01f) {
			ui.rounded(hideX, buttonsY, hideWidth, BUTTON_HEIGHT, Radius.SM, Ui.withOpacity(palette.hover(), hideHover));
		}
		ui.text(HIDE, hideX + BUTTON_PAD, buttonsY + 4, Ui.mix(palette.textSecondary(), palette.text(), hideHover));
	}

	/** @return whether a click hit one of the buttons */
	boolean click(double mouseX, double mouseY) {
		if (Ui.over(mouseX, mouseY, copyX, buttonsY, copyWidth, BUTTON_HEIGHT)) {
			UiSounds.click();
			Minecraft.getInstance().keyboardHandler.setClipboard(StartCrashCheck.OPTION);
			Toasts.info("Copied", "Paste it into the Java arguments of your launcher.");
			return true;
		}
		if (Ui.over(mouseX, mouseY, hideX, buttonsY, hideWidth, BUTTON_HEIGHT)) {
			UiSounds.click();
			ModFeatures.MENU.hideStartNotice();
			onChanged.run();
			return true;
		}
		return false;
	}
}
