package dev.tim1337.lumio.hud;

import dev.tim1337.lumio.api.draw.Canvas;
import dev.tim1337.lumio.api.experimental.draw.PanelKit;
import dev.tim1337.lumio.api.setting.Choice;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.EnumSetting;
import dev.tim1337.lumio.ui.HudEditScreen;
import dev.tim1337.lumio.ui.HudParts;
import dev.tim1337.lumio.ui.Ui;

import java.util.List;

/**
 * The family header of a HUD panel ({@link PanelKit#header}): its two parts that can each be hidden, the icon tile with the panel's name (Title)
 * and the quiet value on the right (Status), and the panel's modes, which the HUD editor offers in the header of the selected panel.
 */
final class PanelHeader {
	private final HudPanelFeature panel;
	/** The panel's modes (a rich and a simple look), chosen with picture tiles in its settings card and, in the HUD editor, in its header. */
	private EnumSetting<?> modeSetting;
	private String[] modeLabels = new String[0];
	private float[][] modeBoxes = new float[0][];
	/** The switches of the two parts; null for a panel without the header. */
	private BooleanSetting title;
	private BooleanSetting status;
	private boolean none;

	PanelHeader(HudPanelFeature panel) {
		this.panel = panel;
	}

	/** Gives the panel modes; their names come from the setting's choices. */
	<E extends Enum<E>> void offerModes(Choice<E> setting) {
		modeSetting = (EnumSetting<E>) setting;
		List<E> choices = setting.choices();
		modeLabels = new String[choices.size()];
		modeBoxes = new float[choices.size()][4];
		for (int i = 0; i < choices.size(); i++) {
			modeLabels[i] = setting.nameOf(choices.get(i)).getString();
		}
	}

	/** Marks a panel that draws no family header, so it gets no Title and Status switches. */
	void none() {
		none = true;
	}

	/** @return whether the panel takes the switches of the two parts: it has a header and has none yet */
	boolean wantsSwitches() {
		return !none && title == null;
	}

	void switches(BooleanSetting title, BooleanSetting status) {
		this.title = title;
		this.status = status;
	}

	/** @return the Title switch, or null for a panel without them */
	BooleanSetting title() {
		return title;
	}

	/** @return the Status switch, or null for a panel without them */
	BooleanSetting status() {
		return status;
	}

	/** @return whether the header row is there: with any of its parts shown, and always in the HUD editor (hidden parts faded there) */
	boolean shown() {
		return title == null || title.get() || status.get() || HudEditScreen.isOpen();
	}

	/** Draws the header; on the panel selected in the HUD editor the mode switch takes the place of the value on the right. */
	void draw(Canvas ui, int width, String icon, int[] tile, String text, String meta, int metaColor, boolean dot) {
		boolean modes = modeSetting != null && HudEditScreen.isSelected(panel);
		float room = modes ? PanelKit.modeSwitchWidth(ui, modeLabels) + 4f : 0f;
		if (title == null) {
			PanelKit.header(ui, width, icon, tile, text, meta, metaColor, dot, room);
		} else {
			boolean editing = HudEditScreen.isOpen();
			float before = Ui.alpha();
			float right = width - PanelKit.PAD - room;
			// each part keeps its place when the other is hidden; the title takes the whole row without the status
			if (!modes && meta != null && !meta.isEmpty() && (status.get() || editing)) {
				Ui.setAlpha(before * HudParts.alpha(status.get()));
				// beside the title it gives way to: whole, its dot alone, or not there
				float titleEnd = title.get() || editing ? PanelKit.headerTitleEnd(ui, text) : 0f;
				float left = PanelKit.headerStatus(ui, right, titleEnd, meta, metaColor, dot);
				Ui.setAlpha(before);
				panel.part("Status", status, left, PanelKit.TOP, right - left, PanelKit.TILE);
				if (status.get()) {
					right = left;
				}
			}
			if (title.get() || editing) {
				Ui.setAlpha(before * HudParts.alpha(title.get()));
				float end = PanelKit.headerTitle(ui, icon, tile, text, right);
				Ui.setAlpha(before);
				panel.part("Title", title, PanelKit.PAD, PanelKit.TOP, end - PanelKit.PAD, PanelKit.TILE);
			}
		}
		if (modes) {
			PanelKit.modeSwitch(ui, width - PanelKit.PAD, modeLabels, modeSetting.get().ordinal(), modeBoxes);
			for (int i = 0; i < modeLabels.length; i++) {
				panel.modePart(modeLabels[i], modeSetting, i, modeBoxes[i]);
			}
		}
	}
}
