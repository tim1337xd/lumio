package dev.tim1337.lumio.features.visual.hud;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.experimental.draw.BoldText;
import dev.tim1337.lumio.api.experimental.draw.SystemColors;
import dev.tim1337.lumio.api.experimental.draw.TextMeasures;
import dev.tim1337.lumio.api.experimental.motion.AnimClock;
import dev.tim1337.lumio.api.experimental.motion.Spring;
import dev.tim1337.lumio.features.music.MusicFeature;
import dev.tim1337.lumio.ui.HudStyle;
import dev.tim1337.lumio.ui.Ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Draws the info bar in its style. Segments slide in and out with the box resizing smoothly, warning colors fade, and the server speed pulses
 * once when it drops. Everything moves on real elapsed time with a clamped step, and texts are measured only when they change; nothing is
 * allocated per frame.
 */
final class InfoBarRenderer {
	// Sizes in GUI pixels at size 1, from the mockups at about 0.63 of their pixels.
	private static final int HEIGHT = 24;
	private static final float PAD = InfoBarLayout.PAD;
	private static final float GAP = InfoBarLayout.GAP;
	private static final float DIVIDER_HEIGHT = 10f;
	private static final float BOX_RADIUS = 6f;
	private static final int ICON = InfoBarLayout.ICON;
	private static final float ICON_GAP = InfoBarLayout.ICON_GAP;
	/** The value's top above the middle of the bar. */
	private static final float TEXT_RISE = 4f;
	private static final float UNIT_SCALE = InfoBarLayout.UNIT_SCALE;
	private static final float UNIT_GAP = InfoBarLayout.UNIT_GAP;
	private static final int COVER = InfoBarLayout.COVER;
	private static final float COVER_GAP = InfoBarLayout.COVER_GAP;
	private static final float SONG_BAR = 1.5f;
	private static final float SONG_BAR_GAP = 1.2f;
	private static final float SONG_BAR_HEIGHT = 7.5f;
	private static final float CHIP_HEIGHT = 20f;
	private static final float CHIP_PAD = InfoBarLayout.CHIP_PAD;
	private static final float CHIP_GAP = InfoBarLayout.CHIP_GAP;
	private static final float MINIMAL_GAP = InfoBarLayout.MINIMAL_GAP;
	/** The haze behind the minimal bar: how dark at its middle, and how far past a segment it fades out. */
	private static final float HAZE = 0.55f;
	private static final float HAZE_SIDE = 28f;
	private static final float HAZE_HEIGHT = 6f;
	private static final float STACK_ROW = 16f;
	private static final float STACK_SONG_ROW = 18f;
	private static final float STACK_PAD_X = InfoBarLayout.STACK_PAD_X;
	private static final float STACK_PAD_Y = 5f;
	private static final float STACK_ICON_COLUMN = InfoBarLayout.STACK_ICON_COLUMN;
	private static final float STACK_LABEL_GAP = InfoBarLayout.STACK_LABEL_GAP;
	private static final float STACK_DIVIDER = 5f;
	private static final int STACK_COVER = InfoBarLayout.STACK_COVER;
	private static final float STACK_LABEL_SCALE = InfoBarLayout.STACK_LABEL_SCALE;
	/** Margin the bar at its widest leaves at both sides of the screen: beyond that its elements give way. */
	private static final float SCREEN_MARGIN = 4f;
	private static final float PREVIEW_MARGIN = 10f;

	/** Warning colors fade over this time; the server speed pulse is one soft swell this long. */
	private static final float COLOR_SECONDS = 0.25f;
	private static final float PULSE_SECONDS = 1.2f;
	private static final float SONG_FADE_SECONDS = 0.25f;
	/** A changed number rolls in: its changed digits come up from below while the old ones leave upwards, over this time and distance. */
	private static final float ROLL_SECONDS = 0.25f;
	private static final float ROLL_DISTANCE = 4f;
	/** The top of the frame rate line follows the highest value slowly, so the line does not jump. */
	private static final float LINE_SCALE_RATE = 2f;
	private static final float DIVIDER_ALPHA = 0.14f;
	private static final float UNIT_ALPHA = 0.5f;
	private static final float ICON_ALPHA = 0.7f;
	/** A segment this much narrower than its content is still growing. */
	private static final float GROWING = 0.5f;
	private static final float LABEL_ALPHA = 0.62f;
	private static final int SHADOW = 0x8C000000;

	private static final int SONG = InfoBarSegment.SONG.ordinal();
	/** Single characters as strings, so numbers can be drawn digit by digit in fixed cells without building strings. */
	private static final String[] CHARS = new String[128];

	static {
		for (char c = 0; c < CHARS.length; c++) {
			CHARS[c] = String.valueOf(c);
		}
	}

	private final InfoBarFeature bar;
	private final InfoBarValues values;
	private final AnimClock clock = new AnimClock();
	private final Spring[] presence = new Spring[InfoBarSegment.MOST];
	private final Spring[] width = new Spring[InfoBarSegment.MOST];
	/** Shown warning state per segment, from 0 (fine) to 2 (bad), moving towards the value's state over {@link #COLOR_SECONDS}. */
	private final float[] shownLevel = new float[InfoBarSegment.MOST];
	private final InfoBarLayout layout = new InfoBarLayout();
	private final InfoBarLayout.Input input;
	/** Measured per segment by the layout: its content width, and the width its value keeps. */
	private final float[] contentWidth = layout.contentWidth;
	private final float[] valueWidth = layout.valueWidth;
	private final float[] unitWidth = layout.unitWidth;
	private final Spring stackWidth = Spring.smooth(InfoBarSlots.RESIZE_SECONDS);
	/** Per number: the text it had before its last change, where its characters were, and how far the change has rolled in (1 when done). */
	private final String[] rolledFrom = new String[InfoBarSegment.MOST];
	private final float[][] rolledFromX = new float[InfoBarSegment.MOST][];
	private final float[] roll = new float[InfoBarSegment.MOST];
	private final String[] measuredText = new String[InfoBarSegment.MOST];
	/** The places of a number's characters before it is laid out again, swapped with those it rolls from. */
	private final float[][] placesBefore = new float[InfoBarSegment.MOST][];
	private final String[] lowerUnit = new String[InfoBarSegment.MOST];
	/** The segments in the order of the list, and whether each is switched on. */
	private final int[] order;
	private final boolean[] on = new boolean[InfoBarSegment.MOST];
	private int orderCount;
	private int orderVersion = -1;
	private int measuredVersion = -1;
	private float measuredZoom = -1f;
	private float measuredSongWidth = -1f;
	private int measuredShown;
	private int measuredOrder = -1;
	private float measuredRoom = -1f;
	private int measuredGeneration = -1;
	/** The world the measured values are from: the widths held for another one's are forgotten. */
	private int measuredWorld;
	/** Where the song segment was drawn last, from its left to its right edge, in the bar's units; NaN when it was not. */
	private float songLeft = Float.NaN;
	private float songRight = Float.NaN;
	private int measuredOptions = -1;
	private InfoBarFeature.Style measuredStyle;
	private float lineTop = 60f;
	private String songPrevious = "";
	private String songShown = "";
	private float songFade = 1f;
	private int lastTpsLevel;
	private float pulse = 1f;
	private final int[] bounds = new int[4];
	private float radius = BOX_RADIUS;

	InfoBarRenderer(InfoBarFeature bar, InfoBarValues values) {
		this.bar = bar;
		this.values = values;
		input = new InfoBarLayout.Input(values.text, values.unit);
		order = input.order;
		for (int i = 0; i < InfoBarSegment.MOST; i++) {
			presence[i] = Spring.smooth(Spring.DEFAULT);
			width[i] = Spring.smooth(InfoBarSlots.RESIZE_SECONDS);
			lowerUnit[i] = "";
			rolledFrom[i] = "";
			measuredText[i] = "";
			roll[i] = 1f;
		}
	}

	/** @return the x on screen of the song segment's right edge as last drawn in game, or NaN when it was not drawn */
	float songEdgeX() {
		return Float.isNaN(songRight) ? Float.NaN : bounds[0] + songRight * bar.scale();
	}

	/** @return the width the song segment would have with its right edge at an x on screen, in the bar's own GUI pixels */
	float songWidthTo(float x) {
		return Float.isNaN(songLeft) ? 0f : (x - bounds[0]) / Math.max(0.01f, bar.scale()) - songLeft;
	}

	int[] bounds() {
		return bounds;
	}

	float radius() {
		return radius;
	}

	// ----------------------------------------------------------------------------------------------------------- frame

	/** Draws the bar with its top centered at the point, at its size. @param hud whether this is the bar in game, which sets its bounds */
	void render(GuiGraphicsExtractor graphics, float centerX, float top, boolean hud) {
		float s = bar.scale();
		float zoom = Ui.zoom();
		Ui.setZoom(zoom * s);
		try {
			Ui ui = new Ui(graphics, Minecraft.getInstance().font, HudStyle.palette(), SystemColors.GREEN, 0f, false);
			float[] size = advance(ui);
			float w = size[0];
			float h = size[1];
			if (w <= 0.5f) {
				if (hud) {
					bounds[2] = 0;
					bounds[3] = 0;
				}
				return;
			}
			// where the player placed it: it grows from its middle, also past the screen's edge
			float left = centerX - w * s / 2f;
			if (hud) {
				bounds[0] = Math.round(left);
				bounds[1] = Math.round(top);
				bounds[2] = Math.round(w * s);
				bounds[3] = Math.round(h * s);
				radius = radiusOf(bar.style(), h) * s;
			}
			var pose = graphics.pose();
			pose.pushMatrix();
			try {
				pose.translate(left, top);
				pose.scale(s, s);
				draw(ui, w, h);
			} finally {
				pose.popMatrix();
			}
		} finally {
			Ui.setZoom(zoom);
		}
	}

	/** Draws the bar centered in a rectangle of the menu, at its size in game or smaller if it does not fit. */
	void renderFitted(GuiGraphicsExtractor graphics, int x, int y, int areaWidth, int areaHeight) {
		float zoom = Ui.zoom();
		Ui ui = new Ui(graphics, Minecraft.getInstance().font, HudStyle.palette(), SystemColors.GREEN, 0f, false);
		float[] size = advance(ui);
		float w = size[0];
		float h = size[1];
		if (w <= 0.5f) {
			return;
		}
		float s = Math.min(bar.scale(), Math.min((areaWidth - 2 * PREVIEW_MARGIN) / w, (areaHeight - 2 * PREVIEW_MARGIN) / h));
		var pose = graphics.pose();
		pose.pushMatrix();
		Ui.setZoom(zoom * s);
		try {
			pose.translate(x + (areaWidth - w * s) / 2f, y + (areaHeight - h * s) / 2f);
			pose.scale(s, s);
			draw(ui, w, h);
		} finally {
			Ui.setZoom(zoom);
			pose.popMatrix();
		}
	}

	private final float[] size = new float[2];

	/** Advances the animations by the time since the last frame and measures what changed. @return the bar's width and height */
	private float[] advance(Ui ui) {
		ModFeatures.MUSIC.tickHud();
		float dt = clock.tick();
		boolean animated = ModFeatures.MENU.animations();
		readOrder();
		measure(ui);
		InfoBarFeature.Style style = bar.style();
		songWidthNow(ui, style);
		stackWidth.follow(layout.stackWidth, dt);
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			float target = input.shown[i] && !layout.crowdedOut(i) ? 1f : 0f;
			if (animated) {
				presence[i].step(target, dt);
				width[i].step(shownWidth(i), dt);
				float wanted = values.level[i];
				float step = dt / COLOR_SECONDS;
				shownLevel[i] = shownLevel[i] < wanted ? Math.min(wanted, shownLevel[i] + step) : Math.max(wanted, shownLevel[i] - step);
			} else {
				presence[i].snap(target);
				width[i].snap(shownWidth(i));
				shownLevel[i] = values.level[i];
			}
		}
		// the server speed swells once when it drops below the orange mark
		int tpsLevel = values.level[InfoBarSegment.TPS.ordinal()];
		if (tpsLevel == InfoBarValues.BAD && lastTpsLevel != InfoBarValues.BAD && animated) {
			pulse = 0f;
		}
		lastTpsLevel = tpsLevel;
		pulse = animated ? Math.min(1f, pulse + dt / PULSE_SECONDS) : 1f;
		songFade = animated ? Math.min(1f, songFade + dt / SONG_FADE_SECONDS) : 1f;
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			roll[i] = animated ? Math.min(1f, roll[i] + dt / ROLL_SECONDS) : 1f;
		}
		float maxFps = 0f;
		for (int k = 0; k < values.historyCount; k++) {
			maxFps = Math.max(maxFps, values.historyAt(k));
		}
		float wantedTop = Math.max(Math.max(maxFps, values.fpsNow()) * 1.2f, bar.fpsYellow() * 1.2f);
		lineTop += (wantedTop - lineTop) * (1f - (float) Math.exp(-dt * LINE_SCALE_RATE));

		if (style == InfoBarFeature.Style.STACKED) {
			float h = STACK_PAD_Y * 2;
			for (int k = 0; k < orderCount; k++) {
				int i = order[k];
				h += (i == SONG ? STACK_SONG_ROW + STACK_DIVIDER : STACK_ROW) * presence[i].value();
			}
			size[0] = anyShown() ? stackWidth.value() : 0f;
			size[1] = h;
			return size;
		}
		float gap = InfoBarLayout.gap(style);
		float pad = InfoBarLayout.pad(style);
		float chipPad = InfoBarLayout.chipPad(style);
		float total = 0f;
		float shown = 0f;
		for (int k = 0; k < orderCount; k++) {
			int i = order[k];
			float p = presence[i].value();
			total += (width[i].value() + chipPad + gap) * p;
			shown += p;
		}
		size[0] = shown < 0.001f ? 0f : total - gap * Math.min(1f, shown) + 2 * pad;
		size[1] = style == InfoBarFeature.Style.CHIPS ? CHIP_HEIGHT : HEIGHT;
		return size;
	}

	/** @return the width a segment is drawn at: its content's, the song's no more than the others leave it */
	private float shownWidth(int i) {
		return i == SONG ? Math.min(contentWidth[i], layout.songMost) : contentWidth[i];
	}

	private boolean anyShown() {
		for (int k = 0; k < orderCount; k++) {
			if (presence[order[k]].value() > 0.001f) {
				return true;
			}
		}
		return false;
	}

	private static float radiusOf(InfoBarFeature.Style style, float height) {
		return switch (style) {
			case PILL, CHIPS -> height / 2f;
			case MINIMAL -> 4f;
			default -> BOX_RADIUS;
		};
	}

	/** Reads the order of the segments again after the list changed. */
	private void readOrder() {
		int version = bar.segmentsVersion();
		if (version == orderVersion) {
			return;
		}
		orderVersion = version;
		orderCount = 0;
		Arrays.fill(on, false);
		List<String> enabled = bar.enabledSegments();
		for (String id : enabled) {
			InfoBarSegment segment = InfoBarSegment.byId(id);
			if (segment != null) {
				on[segment.ordinal()] = true;
			}
		}
		// all segments in the list's order, so one switched off slides out where it was; the ones not listed (none) follow
		for (String id : bar.segmentRows()) {
			InfoBarSegment segment = InfoBarSegment.byId(id);
			if (segment != null && orderCount < InfoBarSegment.count()) {
				order[orderCount++] = segment.ordinal();
			}
		}
	}

	// ----------------------------------------------------------------------------------------------------------- measuring

	/** @return a number that changes with the options that change a segment's width */
	private int optionsKey() {
		return (bar.fpsLine() ? 1 : 0) | (bar.pingBars() ? 2 : 0) | (bar.pingNumber() ? 4 : 0) | (bar.facing() ? 8 : 0) | (bar.coordsWithY() ? 16 : 0)
			| (ModFeatures.MUSIC.barLyricsShown() ? 32 : 0);
	}

	/** Lays the bar out again when something it depends on changed: a value, what is shown, the room, the font or size, or when a held slot may narrow. */
	private void measure(Ui ui) {
		InfoBarFeature.Style style = bar.style();
		int options = optionsKey();
		float zoom = Ui.zoom();
		long now = System.currentTimeMillis();
		float room = (Minecraft.getInstance().getWindow().getGuiScaledWidth() - 2 * SCREEN_MARGIN) / Math.max(0.01f, bar.scale());
		int shown = 0;
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			input.shown[i] = on[i] && values.available[i];
			shown |= input.shown[i] ? 1 << i : 0;
		}
		boolean sameLook = zoom == measuredZoom && style == measuredStyle && options == measuredOptions && bar.songWidth() == measuredSongWidth
			&& TextMeasures.generation() == measuredGeneration && values.world == measuredWorld;
		if (values.textVersion == measuredVersion && sameLook && shown == measuredShown && room == measuredRoom && orderVersion == measuredOrder
			&& now < layout.nextChange()) {
			return;
		}
		if (!sameLook) {
			layout.reset();
		}
		measuredVersion = values.textVersion;
		measuredZoom = zoom;
		measuredStyle = style;
		measuredOptions = options;
		measuredSongWidth = bar.songWidth();
		measuredGeneration = TextMeasures.generation();
		measuredWorld = values.world;
		measuredShown = shown;
		measuredRoom = room;
		measuredOrder = orderVersion;
		input.orderCount = orderCount;
		input.style = style;
		input.fpsLine = bar.fpsLine();
		input.pingBars = bar.pingBars();
		input.pingNumber = bar.pingNumber();
		input.lyricRoom = ModFeatures.MUSIC.barLyricsShown() ? barTextRoom(style) : -1f;
		input.levelBars = MusicFeature.levelBarsWidth(SONG_BAR, SONG_BAR_GAP);
		input.room = room;
		rememberPlaces();
		layout.layOut((text, scale, bold) -> bold ? ui.boldWidthScaled(text, scale) : ui.widthScaled(text, scale), input, now);
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			lowerUnit[i] = values.unit[i].toLowerCase(Locale.ROOT);
			if (InfoBarLayout.tabular(InfoBarSegment.of(i))) {
				startRoll(i);
			}
		}
		if (input.lyricRoom < 0f && !layout.text[SONG].equals(songShown)) {
			songPrevious = songShown;
			songShown = layout.text[SONG];
			songFade = songPrevious.isEmpty() ? 1f : 0f;
		}
	}

	/** @return the room of the song's text with the lyrics in the bar: the set width less the cover and the level bars beside it */
	private float barTextRoom(InfoBarFeature.Style style) {
		float fixed = bar.songWidth();
		return style == InfoBarFeature.Style.MINIMAL ? fixed : fixed - COVER - 2 * COVER_GAP - MusicFeature.levelBarsWidth(SONG_BAR, SONG_BAR_GAP);
	}

	/**
	 * With the lyrics in the bar, the song segment is as wide as the lyrics while a line is sung, and otherwise only as wide as the song: asked every
	 * frame, and the segment's width eases between the two like any other.
	 */
	private void songWidthNow(Ui ui, InfoBarFeature.Style style) {
		if (style == InfoBarFeature.Style.STACKED || !ModFeatures.MUSIC.barLyricsShown()) {
			return;
		}
		float full = barTextRoom(style);
		valueWidth[SONG] = ModFeatures.MUSIC.barLyrics().wantedRoom(ui, full);
		contentWidth[SONG] = layout.content(input, SONG, valueWidth[SONG]);
	}

	/** @return the room of the song's text as drawn: less what the segment gives up on a narrow screen, and while it grows or shrinks, what it has so far */
	private float songRoom() {
		float room = valueWidth[SONG] - Math.max(0f, contentWidth[SONG] - shownWidth(SONG));
		if (bar.style() != InfoBarFeature.Style.STACKED && ModFeatures.MUSIC.barLyricsShown()) {
			room = Math.min(room, width[SONG].value() - (contentWidth[SONG] - valueWidth[SONG]));
		}
		return Math.max(0f, room);
	}

	/** Keeps where the characters of the numbers are before they are laid out again, so a change can roll in. The arrays are made once and reused. */
	private void rememberPlaces() {
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			float[] at = layout.charX[i];
			if (at == null) {
				continue;
			}
			if (placesBefore[i] == null || placesBefore[i].length < at.length) {
				placesBefore[i] = new float[at.length];
			}
			System.arraycopy(at, 0, placesBefore[i], 0, at.length);
		}
	}

	/** After a number is laid out again: if its text changed, the old one rolls out from where its characters were. */
	private void startRoll(int i) {
		String before = measuredText[i];
		String text = layout.text[i];
		measuredText[i] = text;
		if (before.isEmpty() || before.equals(text) || placesBefore[i] == null || !ModFeatures.MENU.animations()) {
			return;
		}
		float[] free = rolledFromX[i];
		rolledFromX[i] = placesBefore[i];
		placesBefore[i] = free;
		rolledFrom[i] = before;
		roll[i] = 0f;
	}

	// ----------------------------------------------------------------------------------------------------------- drawing

	private void draw(Ui ui, float w, float h) {
		songLeft = Float.NaN;
		songRight = Float.NaN;
		switch (bar.style()) {
			case STACKED -> drawStacked(ui, w, h);
			case CHIPS -> drawChips(ui, h);
			case MINIMAL -> drawMinimal(ui, w, h);
			default -> drawBox(ui, w, h);
		}
	}

	private void drawBox(Ui ui, float w, float h) {
		float r = radiusOf(bar.style(), h);
		if (bar.background()) {
			HudStyle.panel(ui, 0, 0, Math.round(w), Math.round(h), r, HudStyle.opacity(), bar.glow());
		}
		InfoBarSigns.pulse(ui, 0f, 0f, w, h, r, pulse);
		float middle = h / 2f;
		float cursor = PAD;
		float before = 0f;
		for (int k = 0; k < orderCount; k++) {
			int i = order[k];
			float p = presence[i].value();
			if (p <= 0.001f) {
				continue;
			}
			float slot = width[i].value();
			if (before > 0f) {
				// a thin divider in the middle of the gap, as visible as the fainter of its two neighbors
				float divider = Math.min(before, p);
				ui.roundedSmooth(cursor - GAP / 2f - 0.5f, middle - DIVIDER_HEIGHT / 2f, 1f, DIVIDER_HEIGHT, 0.5f,
					HudStyle.line(DIVIDER_ALPHA * divider));
			}
			if (i == SONG) {
				songLeft = cursor;
				songRight = cursor + slot * p;
			}
			drawClipped(ui, InfoBarSegment.of(i), i, cursor, middle, slot * p, p, h);
			cursor += (slot + GAP) * p;
			before = p;
		}
	}

	private void drawChips(Ui ui, float h) {
		float cursor = 0f;
		float r = h / 2f;
		for (int k = 0; k < orderCount; k++) {
			int i = order[k];
			float p = presence[i].value();
			if (p <= 0.001f) {
				continue;
			}
			float chip = (width[i].value() + 2 * CHIP_PAD) * p;
			if (bar.background()) {
				HudStyle.panel(ui, Math.round(cursor), 0, Math.max(1, Math.round(chip)), Math.round(h), r, HudStyle.opacity() * p, bar.glow());
			}
			if (i == InfoBarSegment.TPS.ordinal()) {
				InfoBarSigns.pulse(ui, cursor, 0f, chip, h, r, pulse);
			}
			if (i == SONG) {
				songLeft = cursor + CHIP_PAD * p;
				songRight = songLeft + width[i].value() * p;
			}
			drawClipped(ui, InfoBarSegment.of(i), i, cursor + CHIP_PAD * p, h / 2f, width[i].value() * p, p, h);
			cursor += chip + CHIP_GAP * p;
		}
	}

	private void drawMinimal(Ui ui, float w, float h) {
		float middle = h / 2f;
		drawHaze(ui, h, middle);
		float cursor = 0f;
		float before = 0f;
		for (int k = 0; k < orderCount; k++) {
			int i = order[k];
			float p = presence[i].value();
			if (p <= 0.001f) {
				continue;
			}
			if (before > 0f) {
				float dot = Math.min(before, p);
				String separator = "·";
				float sx = cursor - MINIMAL_GAP / 2f - ui.boldWidthScaled(separator, UNIT_SCALE) / 2f;
				float sy = Ui.unitTop(middle - TEXT_RISE, 1f, UNIT_SCALE);
				ui.textAtScaledBold(separator, sx, sy, UNIT_SCALE, Ui.withOpacity(0xFFFFFFFF, 0.6f * dot));
			}
			float slot = width[i].value();
			ui.graphics.enableScissor(Math.round(cursor) - 1, 0, Math.round(cursor + slot * p) + 2, Math.round(h));
			if (i == SONG) {
				songLeft = cursor;
				songRight = cursor + slot * p;
			}
			InfoBarSegment segment = InfoBarSegment.of(i);
			float alpha = p * p;
			float x = cursor;
			float valueTop = middle - TEXT_RISE;
			int color = valueColor(i, 0xFFFFFFFF);
			if (segment == InfoBarSegment.SONG) {
				drawSongTitle(ui, x, valueTop, songRoom(), alpha, 0xFFFFFFFF, true);
			} else {
				drawValue(ui, i, x, valueTop, Ui.withOpacity(color, alpha), true);
				float unit = unitWidth[i];
				if (unit > 0f) {
					float ux = x + layout.unitX[i] + UNIT_GAP;
					float uy = Ui.unitTop(valueTop, 1f, UNIT_SCALE);
					BoldText.shadow(ui, lowerUnit[i], ux + 0.5f, uy + 0.7f, UNIT_SCALE, Ui.withOpacity(SHADOW, alpha), Ui.withOpacity(0xFFFFFFFF, 0.6f * alpha));
					ui.textAtScaledBold(lowerUnit[i], ux, uy, UNIT_SCALE, Ui.withOpacity(0xFFFFFFFF, 0.6f * alpha));
				}
			}
			ui.graphics.disableScissor();
			cursor += (slot + MINIMAL_GAP) * p;
			before = p;
		}
	}

	/**
	 * A soft dark haze behind each segment, as long as it, so the ends of a long bar are as readable as its middle. It is only as strong as the world
	 * needs by itself: over a dark world it disappears, over a bright one it darkens down to where white text reads.
	 */
	private void drawHaze(Ui ui, float h, float middle) {
		float cursor = 0f;
		for (int k = 0; k < orderCount; k++) {
			int i = order[k];
			float p = presence[i].value();
			if (p <= 0.001f) {
				continue;
			}
			float slot = width[i].value() * p;
			ui.wash(cursor + slot / 2f, middle, slot / 2f + HAZE_SIDE, h / 2f + HAZE_HEIGHT, Ui.withOpacity(0xFF000000, HAZE * p));
			cursor += (width[i].value() + MINIMAL_GAP) * p;
		}
	}

	private void drawStacked(Ui ui, float w, float h) {
		if (bar.background()) {
			HudStyle.panel(ui, 0, 0, Math.round(w), Math.round(h), BOX_RADIUS, HudStyle.opacity(), bar.glow());
		}
		InfoBarSigns.pulse(ui, 0f, 0f, w, h, BOX_RADIUS, pulse);
		float rowTop = STACK_PAD_Y;
		for (int k = 0; k < orderCount; k++) {
			int i = order[k];
			float p = presence[i].value();
			if (p <= 0.001f) {
				continue;
			}
			InfoBarSegment segment = InfoBarSegment.of(i);
			float rowHeight = (segment == InfoBarSegment.SONG ? STACK_SONG_ROW + STACK_DIVIDER : STACK_ROW) * p;
			ui.graphics.enableScissor(0, Math.round(rowTop), Math.round(w), Math.round(rowTop + rowHeight));
			float alpha = p * p;
			if (segment == InfoBarSegment.SONG) {
				ui.roundedSmooth(STACK_PAD_X, rowTop + STACK_DIVIDER / 2f - 0.5f, w - 2 * STACK_PAD_X, 1f, 0.5f,
					HudStyle.line(0.1f * alpha));
				float middle = rowTop + STACK_DIVIDER + STACK_SONG_ROW / 2f;
				MusicFeature music = ModFeatures.MUSIC;
				music.drawCoverArt(ui, Math.round(STACK_PAD_X), Math.round(middle - STACK_COVER / 2f), STACK_COVER, alpha);
				float barsWidth = MusicFeature.levelBarsWidth(SONG_BAR, SONG_BAR_GAP);
				music.drawLevelBars(ui, w - STACK_PAD_X - barsWidth, middle, SONG_BAR, SONG_BAR_GAP, SONG_BAR_HEIGHT, music.accentColor(), alpha);
				float textX = STACK_PAD_X + STACK_COVER + STACK_LABEL_GAP;
				drawSongTitle(ui, textX, middle - TEXT_RISE * STACK_LABEL_SCALE, valueWidth[i], alpha, HudStyle.text(), false);
			} else {
				float middle = rowTop + STACK_ROW / 2f;
				float iconCenter = STACK_PAD_X + STACK_ICON_COLUMN / 2f;
				drawIndicator(ui, segment, i, iconCenter, middle, alpha);
				float labelTop = middle - TEXT_RISE * STACK_LABEL_SCALE;
				ui.textAtScaled(segment.label, STACK_PAD_X + STACK_ICON_COLUMN + STACK_LABEL_GAP, labelTop, STACK_LABEL_SCALE,
					Ui.withOpacity(HudStyle.text(), LABEL_ALPHA * alpha));
				boolean ping = segment == InfoBarSegment.PING;
				String unit = ping ? lowerUnit[i] : segment == InfoBarSegment.COORDS ? values.unit[i] : "";
				float unitRoom = unitWidth[i] > 0f ? UNIT_GAP + unitWidth[i] : 0f;
				float right = w - STACK_PAD_X;
				float valueX = right - unitRoom - valueWidth[i] * STACK_LABEL_SCALE;
				var pose = ui.graphics.pose();
				pose.pushMatrix();
				pose.translate(valueX, labelTop);
				pose.scale(STACK_LABEL_SCALE, STACK_LABEL_SCALE);
				drawValue(ui, i, 0f, 0f, Ui.withOpacity(valueColor(i, HudStyle.text()), alpha), false);
				pose.popMatrix();
				if (!unit.isEmpty()) {
					ui.textAtScaledBold(unit, right - unitRoom + UNIT_GAP, labelTop, STACK_LABEL_SCALE, Ui.withOpacity(HudStyle.text(), alpha));
				}
			}
			ui.graphics.disableScissor();
			rowTop += rowHeight;
		}
	}

	/** Draws a segment of a horizontal style, clipped to its current width while it slides in or out, or is still growing to a longer text. */
	private void drawClipped(Ui ui, InfoBarSegment segment, int i, float x, float middle, float slot, float p, float h) {
		boolean clip = p < 0.999f || width[i].value() < shownWidth(i) - GROWING;
		if (clip) {
			ui.graphics.enableScissor(Math.round(x) - 1, 0, Math.round(x + slot) + 1, Math.round(h));
		}
		drawSegment(ui, segment, i, x, middle, p * p);
		if (clip) {
			ui.graphics.disableScissor();
		}
	}

	/** Draws a segment's content in a row, from its left edge, centered on the middle line. */
	private void drawSegment(Ui ui, InfoBarSegment segment, int i, float x, float middle, float alpha) {
		float valueTop = middle - TEXT_RISE;
		int text = HudStyle.text();
		switch (segment.kind) {
			case FPS -> {
				drawValue(ui, i, x, valueTop, Ui.withOpacity(valueColor(i, text), alpha), false);
				float after = drawUnit(ui, i, x, valueTop, alpha);
				if (layout.fpsLine) {
					InfoBarSigns.fpsLine(ui, values, after + InfoBarSigns.LINE_GAP, middle, lineTop, Ui.withOpacity(indicatorColor(i), alpha));
				}
			}
			case PING -> {
				float cursor = x;
				if (bar.pingBars()) {
					InfoBarSigns.signal(ui, cursor, middle, values.level[i], indicatorColor(i), alpha);
					cursor += InfoBarSigns.SIGNALS_WIDTH + (bar.pingNumber() ? ICON_GAP : 0f);
				}
				if (bar.pingNumber()) {
					drawValue(ui, i, cursor, valueTop, Ui.withOpacity(valueColor(i, text), alpha), false);
					drawUnit(ui, i, cursor, valueTop, alpha);
				}
			}
			case TPS -> {
				InfoBarSigns.dot(ui, x + InfoBarSigns.DOT / 2f, middle, indicatorColor(i), alpha);
				float cursor = x + InfoBarSigns.DOT + ICON_GAP;
				drawValue(ui, i, cursor, valueTop, Ui.withOpacity(valueColor(i, text), alpha), false);
				drawUnit(ui, i, cursor, valueTop, alpha);
			}
			case SONG -> {
				MusicFeature music = ModFeatures.MUSIC;
				music.drawCoverArt(ui, Math.round(x), Math.round(middle - COVER / 2f), COVER, alpha);
				float textX = x + COVER + COVER_GAP;
				drawSongTitle(ui, textX, valueTop, songRoom(), alpha, text, false);
				music.drawLevelBars(ui, textX + songRoom() + COVER_GAP, middle, SONG_BAR, SONG_BAR_GAP, SONG_BAR_HEIGHT, music.accentColor(), alpha);
			}
			case MEMORY, CPS -> {
				drawValue(ui, i, x, valueTop, Ui.withOpacity(text, alpha), false);
				drawUnit(ui, i, x, valueTop, alpha);
			}
			default -> {
				drawIndicator(ui, segment, i, x + ICON / 2f, middle, alpha);
				float cursor = x + ICON + ICON_GAP;
				drawValue(ui, i, cursor, valueTop, Ui.withOpacity(text, alpha), false);
				drawUnit(ui, i, cursor, valueTop, alpha);
			}
		}
	}

	/** Draws a segment's sign: its icon, or the signal bars, the dot or a short frame rate line, centered on the point. */
	private void drawIndicator(Ui ui, InfoBarSegment segment, int i, float centerX, float middle, float alpha) {
		switch (segment.kind) {
			case PING -> InfoBarSigns.signal(ui, centerX - InfoBarSigns.SIGNALS_WIDTH / 2f, middle, values.level[i], indicatorColor(i), alpha);
			case TPS -> InfoBarSigns.dot(ui, centerX, middle, indicatorColor(i), alpha);
			default -> {
				// the icon by its drawing, as tall as the letters of the line around it (0.9 of the text's height), centered on its room
				float height = Ui.inlineIconHeight(Ui.TEXT_HEIGHT);
				ui.inlineIcon(segment.icon, centerX - ui.iconShapeWidth(segment.icon, height) / 2f, middle, Ui.TEXT_HEIGHT, Ui.withOpacity(iconColor(segment), alpha));
			}
		}
	}

	private static int iconColor(InfoBarSegment segment) {
		return switch (segment.kind) {
			case AREA -> SystemColors.TEAL;
			default -> segment.iconColor != 0 ? HudStyle.readable(segment.iconColor) : Ui.withOpacity(HudStyle.text(), ICON_ALPHA);
		};
	}

	/** Draws the value, a number with its digits in equal cells; with a shadow in the minimal style. */
	private void drawValue(Ui ui, int i, float x, float top, int color, boolean shadow) {
		if (!InfoBarLayout.tabular(InfoBarSegment.of(i))) {
			drawPieces(ui, i, x, top, color, shadow);
			return;
		}
		String text = layout.text[i];
		float[] at = layout.charX[i];
		if (at == null) {
			return;
		}
		// while a change rolls in, the characters that changed come up from below and the old ones leave upwards; a number that got longer or
		// shorter moves as a whole, so all of it rolls
		// in the game's font the new number is there at once: two half-shown numbers over each other smear with a pixel font
		// and in the Plain style (2026-11-29): each outlined digit leaving or coming stood as a ghost over a bright sky, and the FPS changes all the time
		float in = roll[i] >= 1f || Ui.pixelFont() || HudStyle.plain() ? 1f : 1f - (1f - roll[i]) * (1f - roll[i]) * (1f - roll[i]);
		String before = rolledFrom[i];
		boolean sameLength = before.length() == text.length();
		if (in < 1f && rolledFromX[i] != null) {
			for (int c = 0; c < before.length() && c < rolledFromX[i].length; c++) {
				if (!sameLength || c >= text.length() || before.charAt(c) != text.charAt(c)) {
					drawChar(ui, before.charAt(c), x + rolledFromX[i][c], top - ROLL_DISTANCE * in, Ui.withOpacity(color, 1f - in), shadow);
				}
			}
		}
		for (int c = 0; c < text.length() && c < at.length; c++) {
			char ch = text.charAt(c);
			boolean changed = in < 1f && (!sameLength || c >= before.length() || before.charAt(c) != ch);
			drawChar(ui, ch, x + at[c], changed ? top + ROLL_DISTANCE * (1f - in) : top, changed ? Ui.withOpacity(color, in) : color, shadow);
		}
	}

	/** Draws a text by its words, with its digits in equal cells, so a time in it keeps its width. */
	private void drawPieces(Ui ui, int i, float x, float top, int color, boolean shadow) {
		String[] pieces = layout.piece[i];
		if (pieces == null) {
			return;
		}
		for (int p = 0; p < pieces.length; p++) {
			String piece = pieces[p];
			if (InfoBarSlots.isDigit(piece.charAt(0))) {
				drawChar(ui, piece.charAt(0), x + layout.pieceX[i][p], top, color, shadow);
				continue;
			}
			if (shadow) {
				BoldText.shadow(ui, piece, x + layout.pieceX[i][p] + 0.5f, top + 0.7f, 1f, Ui.withOpacity(SHADOW, (color >>> 24) / 255f), color);
			}
			ui.textAtScaledBold(piece, x + layout.pieceX[i][p], top, 1f, color);
		}
	}

	/** Draws one character of a number at its cell's left edge; a digit sits in the middle of its cell. */
	private void drawChar(Ui ui, char ch, float x, float top, int color, boolean shadow) {
		if (ch == ' ' || ch >= CHARS.length) {
			return;
		}
		String glyph = CHARS[ch];
		float cx = x + (InfoBarSlots.isDigit(ch) ? (layout.digitWidth - ui.boldWidthScaled(glyph, 1f)) / 2f : 0f);
		if (shadow) {
			BoldText.shadow(ui, glyph, cx + 0.5f, top + 0.7f, 1f, Ui.withOpacity(SHADOW, (color >>> 24) / 255f), color);
		}
		ui.textAtScaledBold(glyph, cx, top, 1f, color);
	}

	/** Draws the small label after a value ("FPS") that starts at the x. @return the x after both */
	private float drawUnit(Ui ui, int i, float x, float valueTop, float alpha) {
		if (unitWidth[i] <= 0f) {
			return x + valueWidth[i];
		}
		float ux = x + layout.unitX[i] + UNIT_GAP;
		ui.textAtScaledBold(values.unit[i], ux, Ui.unitTop(valueTop, 1f, UNIT_SCALE), UNIT_SCALE, Ui.withOpacity(HudStyle.text(), UNIT_ALPHA * alpha));
		return ux + unitWidth[i];
	}

	/**
	 * Draws the song title, cross-fading from the previous song's after a song change; with the lyrics in the bar, the song and its lines in
	 * the segment's fixed room.
	 */
	private void drawSongTitle(Ui ui, float x, float top, float room, float alpha, int color, boolean shadow) {
		if (ModFeatures.MUSIC.barLyricsShown()) {
			ModFeatures.MUSIC.barLyrics().draw(ui, x, top, room, alpha, color, shadow);
			return;
		}
		float in = songFade * songFade * (3f - 2f * songFade);
		if (in < 1f && !songPrevious.isEmpty()) {
			if (shadow) {
				BoldText.shadow(ui, songPrevious, x + 0.5f, top + 0.7f, 1f, Ui.withOpacity(SHADOW, alpha * (1f - in)), Ui.withOpacity(color, alpha * (1f - in)));
			}
			ui.textAtScaledBold(songPrevious, x, top, 1f, Ui.withOpacity(color, alpha * (1f - in)));
		}
		if (shadow) {
			BoldText.shadow(ui, songShown, x + 0.5f, top + 0.7f, 1f, Ui.withOpacity(SHADOW, alpha * in), Ui.withOpacity(color, alpha * in));
		}
		ui.textAtScaledBold(songShown, x, top, 1f, Ui.withOpacity(color, alpha * in));
	}

	// ----------------------------------------------------------------------------------------------------------- colors

	/** @return the value color: the normal one while fine, yellow on a warning, red (orange for the server speed) when bad, fading between them */
	private int valueColor(int i, int fine) {
		return levelColor(i, fine);
	}

	/** @return the color of the signs (line, bars, dot): green while fine, otherwise like the value */
	private int indicatorColor(int i) {
		return levelColor(i, SystemColors.GREEN);
	}

	private int levelColor(int i, int fine) {
		float level = shownLevel[i];
		int warn = HudStyle.readable(SystemColors.YELLOW);
		int bad = HudStyle.readable(i == InfoBarSegment.TPS.ordinal() ? SystemColors.ORANGE : SystemColors.RED);
		return level <= 1f ? Ui.mix(fine, warn, level) : Ui.mix(warn, bad, level - 1f);
	}
}
