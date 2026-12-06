package dev.tim1337.lumio.features.visual.hud;

import dev.tim1337.lumio.api.experimental.util.InfoShortForms;

import java.util.Arrays;
import java.util.Locale;

/**
 * How wide each of the info bar's elements is and what it shows there, so that the bar holds still while its values change and nothing ever stands past
 * its edge. Every value keeps a slot for what it usually shows at its longest ({@link InfoBarSlots}). The bar wraps its elements up to the room it has;
 * beyond that they give way in a fixed order, only as far as needed:
 * <ol>
 * <li>the song with its lyrics, down to {@link #SONG_LEAST};</li>
 * <li>texts with shorter forms ({@link InfoShortForms}: the SkyBlock date, the coins), one form each, then the next, from the end of the bar;</li>
 * <li>the other texts (the island, the mayor) are cut with "...", from the end of the bar, down to {@link #TEXT_LEAST};</li>
 * <li>the line of the frame rate;</li>
 * <li>whole elements, from the end of the bar.</li>
 * </ol>
 * What gives way does not depend on how much the song takes at the moment, so a sung line moves no other element's text. Laid out only when something
 * changed; plain numbers, so it is unit tested.
 */
final class InfoBarLayout {
	// Sizes in GUI pixels at size 1, from the mockups at about 0.63 of their pixels.
	static final float PAD = 9f;
	/** Between two segments, with a thin divider in its middle. */
	static final float GAP = 8f;
	static final int ICON = 8;
	static final float ICON_GAP = 4f;
	static final float UNIT_SCALE = 0.72f;
	static final float UNIT_GAP = 3f;
	static final int COVER = 13;
	static final float COVER_GAP = 5f;
	static final float CHIP_PAD = 7f;
	static final float CHIP_GAP = 5f;
	static final float MINIMAL_GAP = 12f;
	static final float STACK_WIDTH = 132f;
	/** A stacked bar grows with its longest value up to this width; beyond it the texts give way. */
	static final float STACK_MOST = 220f;
	static final float STACK_PAD_X = 8f;
	static final float STACK_ICON_COLUMN = 10f;
	static final float STACK_LABEL_GAP = 6f;
	static final int STACK_COVER = 14;
	static final float STACK_LABEL_SCALE = 0.9f;

	/** The widest a song's title is without the lyrics beside it. */
	static final float SONG_MAX = 96f;
	/** The song element with its cover, when the bar has no more room for it. */
	static final float SONG_LEAST = 60f;
	/** The widest the place is: the longest island in either font, and cut beyond, as a server's address can be any length. */
	static final float AREA_MAX = 140f;
	/** A text cut for want of room keeps this much. */
	static final float TEXT_LEAST = 36f;
	/** A text and its shorter forms. */
	static final int MOST_FORMS = 4;

	private static final String CUT = "...";
	private static final int SONG = InfoBarSegment.SONG.ordinal();
	/** Rounding of two sums of the same widths. */
	private static final float ROUNDING = 0.01f;

	/** Measures texts in the font the bar is drawn in. */
	interface Measure {
		float width(String text, float scale, boolean bold);
	}

	/** What the bar shows and the room it has. */
	static final class Input {
		final String[] text;
		final String[] unit;
		/** The elements that are on and have a value. */
		final boolean[] shown = new boolean[InfoBarSegment.MOST];
		/** All elements in the list's order. */
		final int[] order = new int[InfoBarSegment.MOST];
		int orderCount;
		InfoBarFeature.Style style = InfoBarFeature.Style.BOX;
		boolean fpsLine;
		boolean pingBars;
		boolean pingNumber;
		/** The room of the song's text with the lyrics in the bar; below 0 without them. */
		float lyricRoom = -1f;
		/** The song's music bars. */
		float levelBars;
		/** The widest the bar may be. */
		float room;

		Input(String[] text, String[] unit) {
			this.text = text;
			this.unit = unit;
		}
	}

	private final InfoBarSlots slots = new InfoBarSlots(InfoBarSegment.MOST * MOST_FORMS);
	private final String[][] forms = new String[InfoBarSegment.MOST][MOST_FORMS];
	private final float[][] formWidth = new float[InfoBarSegment.MOST][MOST_FORMS];
	private final int[] formCount = new int[InfoBarSegment.MOST];
	private final int[] form = new int[InfoBarSegment.MOST];
	/** The most room a value has, in which its text is cut. */
	private final float[] most = new float[InfoBarSegment.MOST];
	private final boolean[] crowded = new boolean[InfoBarSegment.MOST];

	/** Per element: the text it shows, the width its value keeps, its unit's width and place from the value's left, and the element's whole width. */
	final String[] text = new String[InfoBarSegment.MOST];
	final float[] valueWidth = new float[InfoBarSegment.MOST];
	final float[] unitWidth = new float[InfoBarSegment.MOST];
	final float[] unitX = new float[InfoBarSegment.MOST];
	final float[] contentWidth = new float[InfoBarSegment.MOST];
	/** How wide the text itself is, less than its slot: for the unit tests and the fit. */
	final float[] textWidth = new float[InfoBarSegment.MOST];
	/** Where each character of a number is from the value's left. */
	final float[][] charX = new float[InfoBarSegment.MOST][];
	/** A text as its words and single digits, and where each is from the value's left. */
	final String[][] piece = new String[InfoBarSegment.MOST][];
	final float[][] pieceX = new float[InfoBarSegment.MOST][];
	/** Whether the frame rate has its line. */
	boolean fpsLine;
	/** The widest the song element may be now. */
	float songMost = Float.MAX_VALUE;
	float stackWidth = STACK_WIDTH;
	/** The cell of every digit: the widest one. */
	float digitWidth;
	private long nextChange = Long.MAX_VALUE;

	InfoBarLayout() {
		Arrays.fill(text, "");
		Arrays.fill(most, Float.MAX_VALUE);
	}

	/** Forgets the widths the values had: another font, size or style. */
	void reset() {
		slots.reset();
	}

	/** @return when a slot may narrow next, so the bar is laid out again then */
	long nextChange() {
		return nextChange;
	}

	/** @return whether an element has left the bar for want of room */
	boolean crowdedOut(int i) {
		return crowded[i];
	}

	/** @return whether the segment's value is a number drawn character by character, each digit rolling when it changes */
	static boolean tabular(InfoBarSegment segment) {
		return switch (segment.kind) {
			case CLOCK, FPS, PING, TPS, COORDS, MEMORY, CPS -> true;
			default -> segment.digits;
		};
	}

	/** @return the space between two elements of a style */
	static float gap(InfoBarFeature.Style style) {
		return style == InfoBarFeature.Style.CHIPS ? CHIP_GAP : style == InfoBarFeature.Style.MINIMAL ? MINIMAL_GAP : GAP;
	}

	/** @return the space at each end of the bar */
	static float pad(InfoBarFeature.Style style) {
		return style == InfoBarFeature.Style.BOX || style == InfoBarFeature.Style.PILL ? PAD : 0f;
	}

	/** @return the space a chip has around its element, both sides together */
	static float chipPad(InfoBarFeature.Style style) {
		return style == InfoBarFeature.Style.CHIPS ? 2 * CHIP_PAD : 0f;
	}

	/** Lays the bar out for what it shows now. */
	void layOut(Measure measure, Input in, long nowMillis) {
		digitWidth = 0f;
		for (char c = '0'; c <= '9'; c++) {
			digitWidth = Math.max(digitWidth, measure.width(String.valueOf(c), 1f, true));
		}
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			measureForms(measure, in, i, nowMillis);
			unitWidth[i] = unitWidth(measure, in, i);
		}
		nextChange = slots.nextChange();
		if (in.style == InfoBarFeature.Style.STACKED) {
			stack(measure, in);
		} else {
			fitRow(in);
		}
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			place(measure, in, i);
		}
	}

	private void measureForms(Measure measure, Input in, int i, long nowMillis) {
		InfoBarSegment segment = InfoBarSegment.of(i);
		long patience = tabular(segment) ? InfoBarSlots.NUMBER_SHRINK_AFTER_MILLIS : InfoBarSlots.SHRINK_AFTER_MILLIS;
		int count = 0;
		String next = in.text[i];
		while (next != null && count < MOST_FORMS) {
			forms[i][count] = next;
			float width = width(measure, segment, next);
			if (i != SONG) {
				String template = InfoBarSlots.template(segment.kind, next);
				width = Math.max(width, width(measure, segment, template));
				String otherHalf = InfoBarSlots.otherHalfOfDay(template);
				width = otherHalf == null ? width : Math.max(width, width(measure, segment, otherHalf));
			}
			formWidth[i][count] = slots.hold(i * MOST_FORMS + count, width, nowMillis, patience);
			count++;
			next = segment.kind == InfoBarSegment.Kind.TEXT ? InfoShortForms.shorter(segment.id, next) : null;
		}
		for (int rest = count; rest < MOST_FORMS; rest++) {
			slots.release(i * MOST_FORMS + rest);
		}
		formCount[i] = count;
		form[i] = Math.min(form[i], count - 1);
	}

	/** @return the room of an element's unit; the direction's is the widest of all eight, so turning around moves nothing */
	private static float unitWidth(Measure measure, Input in, int i) {
		String unit = in.unit[i];
		boolean stacked = in.style == InfoBarFeature.Style.STACKED;
		boolean ping = i == InfoBarSegment.PING.ordinal();
		boolean coords = i == InfoBarSegment.COORDS.ordinal();
		if (unit.isEmpty() || stacked && !ping && !coords || !stacked && ping && !in.pingNumber) {
			return 0f;
		}
		boolean lower = in.style == InfoBarFeature.Style.MINIMAL || stacked && ping;
		float scale = stacked ? STACK_LABEL_SCALE : UNIT_SCALE;
		float width = measure.width(lower ? unit.toLowerCase(Locale.ROOT) : unit, scale, true);
		if (coords) {
			for (String facing : InfoBarValues.FACINGS) {
				width = Math.max(width, measure.width(lower ? facing.toLowerCase(Locale.ROOT) : facing, scale, true));
			}
		}
		return width;
	}

	/** @return the most room an element's value ever has */
	private static float widest(InfoBarSegment segment) {
		return switch (segment.kind) {
			case AREA -> AREA_MAX;
			case SONG -> SONG_MAX;
			case TEXT -> segment.widest;
			default -> Float.MAX_VALUE;
		};
	}

	// ------------------------------------------------------------------------------------------------------ the row

	private void fitRow(Input in) {
		Arrays.fill(crowded, false);
		while (!fit(in) && dropLast(in)) {
			// the elements left get their whole texts again, as far as there is room now
		}
	}

	/** Gives every element its whole text, and then takes back as much as needed, in the fixed order. @return whether the bar fits its room now */
	private boolean fit(Input in) {
		fpsLine = in.fpsLine;
		float perElement = gap(in.style) + chipPad(in.style);
		float total = 2 * pad(in.style) - gap(in.style);
		for (int k = 0; k < in.orderCount; k++) {
			int i = in.order[k];
			if (!in.shown[i] || crowded[i]) {
				continue;
			}
			most[i] = widest(InfoBarSegment.of(i));
			form[i] = 0;
			while (form[i] < formCount[i] - 1 && formWidth[i][form[i]] > most[i]) {
				form[i]++;
			}
			// the song counts with what it keeps at least: it gives way first, and the other elements' texts never depend on the line sung now
			total += perElement + (i == SONG ? songLeast(in) : content(in, i, value(i)));
		}
		total = shorten(in, total);
		total = cut(in, total);
		int fps = InfoBarSegment.FPS.ordinal();
		if (total > in.room + ROUNDING && fpsLine && in.shown[fps] && !crowded[fps] && in.style != InfoBarFeature.Style.MINIMAL) {
			fpsLine = false;
			total -= InfoBarSigns.LINE_GAP + InfoBarSigns.LINE_WIDTH;
		}
		songMost = Math.max(0f, in.room - total) + songLeast(in);
		return total <= in.room + ROUNDING;
	}

	private float songLeast(Input in) {
		float whole = in.lyricRoom >= 0f ? Float.MAX_VALUE : content(in, SONG, value(SONG));
		return Math.min(SONG_LEAST, whole);
	}

	/** Texts go to their next shorter form, the last one in the bar first, and only when all did to the one after. @return the bar's width then */
	private float shorten(Input in, float total) {
		for (int step = 1; step < MOST_FORMS; step++) {
			for (int k = in.orderCount - 1; k >= 0 && total > in.room + ROUNDING; k--) {
				int i = in.order[k];
				if (in.shown[i] && !crowded[i] && form[i] < formCount[i] - 1) {
					total -= value(i);
					form[i]++;
					total += value(i);
				}
			}
		}
		return total;
	}

	/** Texts without a shorter form are cut, the last one in the bar first. @return the bar's width then */
	private float cut(Input in, float total) {
		for (int k = in.orderCount - 1; k >= 0 && total > in.room + ROUNDING; k--) {
			int i = in.order[k];
			InfoBarSegment.Kind kind = InfoBarSegment.of(i).kind;
			if (!in.shown[i] || crowded[i] || formCount[i] > 1 || InfoBarSegment.of(i).digits || kind != InfoBarSegment.Kind.AREA && kind != InfoBarSegment.Kind.TEXT) {
				continue;
			}
			float whole = value(i);
			most[i] = Math.max(Math.min(whole, TEXT_LEAST), whole - (total - in.room));
			total -= whole - value(i);
		}
		return total;
	}

	/** Takes the last element out of the bar, never the only one. @return whether one could go */
	private boolean dropLast(Input in) {
		int last = -1;
		int left = 0;
		for (int k = 0; k < in.orderCount; k++) {
			int i = in.order[k];
			if (in.shown[i] && !crowded[i]) {
				last = i;
				left++;
			}
		}
		if (left <= 1) {
			return false;
		}
		crowded[last] = true;
		return true;
	}

	/** @return the width an element's value keeps */
	private float value(int i) {
		return Math.min(formWidth[i][form[i]], most[i]);
	}

	/** @return an element's whole width around its value: its icon or sign, its unit, and the frame rate's line */
	float content(Input in, int i, float value) {
		float unit = unitWidth[i] > 0f ? UNIT_GAP + unitWidth[i] : 0f;
		if (in.style == InfoBarFeature.Style.MINIMAL) {
			return value + unit;
		}
		return switch (InfoBarSegment.of(i).kind) {
			case FPS -> value + unit + (fpsLine ? InfoBarSigns.LINE_GAP + InfoBarSigns.LINE_WIDTH : 0f);
			case PING -> (in.pingBars ? InfoBarSigns.SIGNALS_WIDTH : 0f) + (in.pingBars && in.pingNumber ? ICON_GAP : 0f) + (in.pingNumber ? value + unit : 0f);
			case TPS -> InfoBarSigns.DOT + ICON_GAP + value + unit;
			case SONG -> COVER + COVER_GAP + value + COVER_GAP + in.levelBars;
			case MEMORY, CPS -> value + unit;
			default -> ICON + ICON_GAP + value + unit;
		};
	}

	// ------------------------------------------------------------------------------------------------------ the stack

	/** A stacked bar is as wide as its longest value needs, the song aside, within limits; texts with no room in that take a shorter form or are cut. */
	private void stack(Measure measure, Input in) {
		Arrays.fill(crowded, false);
		fpsLine = in.fpsLine;
		float widest = STACK_WIDTH;
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			most[i] = Float.MAX_VALUE;
			form[i] = 0;
			if (in.shown[i] && i != SONG) {
				float value = Math.min(formWidth[i][0], widest(InfoBarSegment.of(i)));
				widest = Math.max(widest, STACK_WIDTH + (value - stackRoom(measure, in, i, STACK_WIDTH)) * STACK_LABEL_SCALE);
			}
		}
		stackWidth = Math.min(STACK_MOST, (float) Math.ceil(widest));
		for (int i = 0; i < InfoBarSegment.count(); i++) {
			most[i] = Math.max(0f, stackRoom(measure, in, i, stackWidth));
			while (form[i] < formCount[i] - 1 && formWidth[i][form[i]] > most[i]) {
				form[i]++;
			}
		}
	}

	/** @return the room of a value in a row of a stacked bar, at the value's own size: beside its icon, label and unit, or the cover and the music bars */
	private float stackRoom(Measure measure, Input in, int i, float width) {
		float inner = width - 2 * STACK_PAD_X;
		if (i == SONG) {
			return inner - STACK_COVER - STACK_LABEL_GAP - in.levelBars - STACK_LABEL_GAP;
		}
		float label = measure.width(InfoBarSegment.of(i).label, STACK_LABEL_SCALE, false);
		float unit = unitWidth[i] > 0f ? UNIT_GAP + unitWidth[i] : 0f;
		return (inner - STACK_ICON_COLUMN - 2 * STACK_LABEL_GAP - label - unit) / STACK_LABEL_SCALE;
	}

	// ------------------------------------------------------------------------------------------------------ each text

	/** Cuts an element's text to its room and gives every letter its place in it. */
	private void place(Measure measure, Input in, int i) {
		InfoBarSegment segment = InfoBarSegment.of(i);
		boolean stacked = in.style == InfoBarFeature.Style.STACKED;
		float value = value(i);
		if (i == SONG) {
			if (in.lyricRoom >= 0f) {
				// the song and its lines share one room, whose width the lyrics ask for every frame
				value = stacked ? most[i] : in.lyricRoom;
			} else if (!stacked) {
				value = Math.min(value, Math.max(0f, songMost - content(in, SONG, 0f)));
			}
		}
		String shown = forms[i][form[i]];
		float width = width(measure, segment, shown);
		if (width > value + ROUNDING) {
			shown = cut(measure, segment, shown, value);
			width = width(measure, segment, shown);
		}
		text[i] = shown;
		textWidth[i] = width;
		valueWidth[i] = value;
		contentWidth[i] = stacked ? 0f : content(in, i, value);
		// a number with its unit beside it, or at the right edge of a stacked bar, has its spare room in front; all others behind, so there is no gap
		// after the icon and the direction stands right after the coordinates
		boolean rightAligned = stacked ? i != SONG : switch (segment.kind) {
			case FPS, PING, TPS, MEMORY, CPS -> true;
			default -> false;
		};
		float start = rightAligned ? Math.max(0f, value - width) : 0f;
		unitX[i] = rightAligned ? value : width;
		if (tabular(segment)) {
			placeCharacters(measure, i, shown, start);
		} else {
			placePieces(measure, i, shown, start);
		}
	}

	private void placeCharacters(Measure measure, int i, String shown, float start) {
		if (charX[i] == null || charX[i].length < shown.length()) {
			charX[i] = new float[Math.max(16, shown.length())];
		}
		float x = start;
		for (int c = 0; c < shown.length(); c++) {
			charX[i][c] = x;
			x += character(measure, shown, c);
		}
	}

	private void placePieces(Measure measure, int i, String shown, float start) {
		int count = 0;
		for (int from = 0; from < shown.length(); from = pieceEnd(shown, from)) {
			count++;
		}
		piece[i] = new String[count];
		pieceX[i] = new float[count];
		float x = start;
		int from = 0;
		for (int p = 0; p < count; p++) {
			int end = pieceEnd(shown, from);
			piece[i][p] = shown.substring(from, end);
			pieceX[i][p] = x;
			x += pieceWidth(measure, piece[i][p]);
			from = end;
		}
	}

	/** @return where the piece that starts here ends: a digit is one of its own, the words up to the next digit are one */
	private static int pieceEnd(String text, int from) {
		int end = from + 1;
		if (!InfoBarSlots.isDigit(text.charAt(from))) {
			while (end < text.length() && !InfoBarSlots.isDigit(text.charAt(end))) {
				end++;
			}
		}
		return end;
	}

	private float pieceWidth(Measure measure, String piece) {
		return InfoBarSlots.isDigit(piece.charAt(0)) ? digitWidth : measure.width(piece, 1f, true);
	}

	private float character(Measure measure, String text, int at) {
		return InfoBarSlots.isDigit(text.charAt(at)) ? digitWidth : measure.width(text.substring(at, at + 1), 1f, true);
	}

	/** @return the width of a value as it is drawn: every digit in a cell of the widest, a number letter by letter, a text's words as a whole */
	private float width(Measure measure, InfoBarSegment segment, String value) {
		float width = 0f;
		if (tabular(segment)) {
			for (int c = 0; c < value.length(); c++) {
				width += character(measure, value, c);
			}
			return width;
		}
		for (int from = 0; from < value.length(); ) {
			int end = pieceEnd(value, from);
			width += pieceWidth(measure, value.substring(from, end));
			from = end;
		}
		return width;
	}

	private String cut(Measure measure, InfoBarSegment segment, String value, float room) {
		int length = value.length();
		while (length > 0 && width(measure, segment, value.substring(0, length).stripTrailing() + CUT) > room) {
			length--;
		}
		return value.substring(0, length).stripTrailing() + CUT;
	}
}
