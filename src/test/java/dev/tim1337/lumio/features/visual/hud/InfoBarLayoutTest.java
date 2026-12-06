package dev.tim1337.lumio.features.visual.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.api.experimental.util.InfoShortForms;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The info bar holds still while its values change, has no more room than they need, and nothing of it ever stands past its edge: measured in both real
 * fonts at GUI scale 2 to 4 (the user's report of 2026-12-04: the bar moved with every value, the coordinates had a wide gap, the date stuck out).
 */
class InfoBarLayoutTest {
	private static final long TICK_MILLIS = 50L;
	private static final float MARGIN = 8f;
	/** The bar's own small rounding. */
	private static final float CLOSE = 0.02f;
	private static final int[] GUI_SCALES = {2, 3, 4};
	/** The order of the user's bar, with everything on. */
	private static final String[] ALL = {"clock", "fps", "ping", "tps", "area", "song", "coords", "test_coins", "test_mayor", "memory", "cps", "test_date"};
	/** The elements of the report's screenshot. */
	private static final String[] REPORTED = {"song", "coords", "memory", "cps", "test_date"};

	@BeforeAll
	static void addOnSegments() {
		if (InfoBarSegment.byId("test_date") == null) {
			InfoBarSegment.register("test_date", "Date", "Date", "sun", 190f, false, 0);
			InfoBarSegment.register("test_coins", "Coins", "Coins", "coins", InfoBarSegment.TEXT_MAX, true, 0);
			InfoBarSegment.register("test_mayor", "Mayor", "Mayor", "crown", InfoBarSegment.TEXT_MAX, false, 0);
		}
		InfoShortForms.of("test_date", text -> text.startsWith("Early ") || text.startsWith("Late ") ? text.substring(text.indexOf(' ') + 1)
			: text.contains(", ") ? text.substring(text.indexOf(", ") + 2) : null);
		InfoShortForms.of("test_coins", text -> text.length() > 8 ? "999.99M" : null);
	}

	/** A bar with a screen, a font and the elements switched on. */
	private static final class Bar {
		final InfoBarLayout layout = new InfoBarLayout();
		final String[] text = new String[InfoBarSegment.MOST];
		final String[] unit = new String[InfoBarSegment.MOST];
		final InfoBarLayout.Input in = new InfoBarLayout.Input(text, unit);
		final InfoBarLayout.Measure font;
		long now = 1_000L;

		Bar(InfoBarLayout.Measure font, float screenWidth, String... on) {
			this.font = font;
			java.util.Arrays.fill(text, "");
			java.util.Arrays.fill(unit, "");
			in.fpsLine = true;
			in.pingBars = true;
			in.pingNumber = true;
			in.levelBars = 14f;
			in.room = screenWidth - MARGIN;
			for (String id : on) {
				in.order[in.orderCount++] = at(id);
				in.shown[at(id)] = true;
			}
			unit[at("fps")] = "FPS";
			unit[at("ping")] = "MS";
			unit[at("tps")] = "TPS";
			unit[at("memory")] = "MEM";
			unit[at("cps")] = "CPS";
			unit[at("coords")] = "N";
			set("clock", "9:59 AM").set("fps", "60").set("ping", "9").set("tps", "20.0").set("area", "Hub").set("song", "Short song").set("coords", "-2 70 -69")
				.set("test_coins", "1,183,675").set("test_mayor", "Diaz").set("memory", "9%").set("cps", "0").set("test_date", "Spring 24th, 2:20pm");
		}

		Bar set(String id, String value) {
			text[at(id)] = value;
			return this;
		}

		/** Lays the bar out a tick later. @return its width with every motion at its end */
		float tick() {
			return after(TICK_MILLIS);
		}

		float after(long millis) {
			now += millis;
			layout.layOut(font, in, now);
			return width();
		}

		float width() {
			if (in.style == InfoBarFeature.Style.STACKED) {
				return layout.stackWidth;
			}
			float total = 2 * InfoBarLayout.pad(in.style) - InfoBarLayout.gap(in.style);
			for (int k = 0; k < in.orderCount; k++) {
				int i = in.order[k];
				if (in.shown[i] && !layout.crowdedOut(i)) {
					total += element(i) + InfoBarLayout.gap(in.style) + InfoBarLayout.chipPad(in.style);
				}
			}
			return total;
		}

		/** @return an element's width as drawn: the song's no more than the others leave it */
		float element(int i) {
			return i == at("song") ? Math.min(layout.contentWidth[i], layout.songMost) : layout.contentWidth[i];
		}

		float element(String id) {
			return element(at(id));
		}

		boolean shows(String id) {
			return in.shown[at(id)] && !layout.crowdedOut(at(id));
		}

		String shown(String id) {
			return layout.text[at(id)];
		}

		/** Checks that every element's letters and unit end inside the element, the element inside the bar, and the bar on the screen. */
		void assertInside(String where) {
			boolean stacked = in.style == InfoBarFeature.Style.STACKED;
			if (!stacked) {
				assertTrue(width() <= in.room + CLOSE, where + ": the bar is " + width() + " wide in " + in.room);
			}
			for (int k = 0; k < in.orderCount; k++) {
				int i = in.order[k];
				if (!in.shown[i] || layout.crowdedOut(i) || i == at("song") && in.lyricRoom >= 0f) {
					continue;
				}
				InfoBarSegment segment = InfoBarSegment.of(i);
				String what = where + ": " + segment.id + " \"" + layout.text[i] + "\"";
				float end = end(i, segment);
				assertTrue(end <= layout.valueWidth[i] + CLOSE, what + " ends at " + end + " in " + layout.valueWidth[i]);
				if (layout.unitWidth[i] > 0f && !stacked) {
					float unitEnd = layout.unitX[i] + InfoBarLayout.UNIT_GAP + font.width(in.style == InfoBarFeature.Style.MINIMAL ? unit[i].toLowerCase(Locale.ROOT) : unit[i], InfoBarLayout.UNIT_SCALE, true);
					assertTrue(layout.content(in, i, 0f) + layout.valueWidth[i] - element(i) < CLOSE, what + " is wider than its element");
					assertTrue(unitEnd <= layout.valueWidth[i] + InfoBarLayout.UNIT_GAP + layout.unitWidth[i] + CLOSE, what + ": its unit ends at " + unitEnd);
				}
			}
		}

		/** @return where the last letter of an element's value ends, from the value's left */
		private float end(int i, InfoBarSegment segment) {
			String shown = layout.text[i];
			if (InfoBarLayout.tabular(segment)) {
				int last = shown.length() - 1;
				return layout.charX[i][last] + letter(shown.substring(last));
			}
			int last = layout.piece[i].length - 1;
			return last < 0 ? 0f : layout.pieceX[i][last] + letter(layout.piece[i][last]);
		}

		private float letter(String text) {
			return InfoBarSlots.isDigit(text.charAt(0)) ? layout.digitWidth : font.width(text, 1f, true);
		}
	}

	private static int at(String id) {
		return InfoBarSegment.byId(id).ordinal();
	}

	private interface Scene {
		void run(InfoBarLayout.Measure font, int guiScale, String name);
	}

	private static void everyFontAndScale(Scene scene) {
		for (int gui : GUI_SCALES) {
			scene.run(BarFonts.inter(gui), gui, "Inter at GUI scale " + gui);
			scene.run(BarFonts.pixel(gui), gui, "Minecraft font at GUI scale " + gui);
		}
	}

	private static String time(int tenMinutes) {
		int hour = tenMinutes / 6 % 12;
		return (hour == 0 ? 12 : hour) + ":" + tenMinutes % 6 + "0" + (tenMinutes / 72 % 2 == 0 ? "am" : "pm");
	}

	/** Two hundred ticks of everyday play: every number walks through its shorter and longer values, the player turns around and walks through 0. */
	private static Set<Float> play(Bar bar, int ticks) {
		Set<Float> widths = new HashSet<>();
		for (int tick = 0; tick < ticks; tick++) {
			bar.set("clock", tick / 20 + 1 + ":0" + tick % 10 + (tick % 2 == 0 ? " AM" : " PM"));
			bar.set("fps", String.valueOf(40 + tick * 7 % 200)).set("ping", String.valueOf(5 + tick * 13 % 180));
			bar.set("tps", tick % 50 == 0 ? "--" : tick % 3 == 0 ? "9.8" : "20.0");
			bar.set("coords", tick - 100 + " " + (64 + tick % 30) + " " + (-304 + tick));
			bar.unit[at("coords")] = InfoBarValues.FACINGS[tick / 5 % 8];
			bar.set("memory", 5 + tick % 80 + "%").set("cps", String.valueOf(tick % 17)).set("test_coins", "1," + (183 + tick) + ",67" + tick % 10);
			bar.set("test_date", "Spring 24th, " + time(tick));
			widths.add(bar.tick());
		}
		return widths;
	}

	@Test
	void theBarHoldsStillWhileItsValuesChange() {
		everyFontAndScale((font, gui, name) -> {
			for (String[] elements : new String[][] {ALL, REPORTED}) {
				for (float lyrics : new float[] {-1f, 177f}) {
					for (InfoBarFeature.Style style : InfoBarFeature.Style.values()) {
						Bar bar = new Bar(font, 1920f / gui, elements);
						bar.in.lyricRoom = lyrics;
						bar.in.style = style;
						assertEquals(1, play(bar, 200).size(), name + ", " + style + ", " + elements.length + " elements, lyrics " + lyrics);
					}
				}
			}
		});
	}

	@Test
	void everyElementHoldsStillByItself() {
		everyFontAndScale((font, gui, name) -> {
			Bar bar = new Bar(font, 4000f, ALL);
			play(bar, 1);
			Map<String, Float> first = new HashMap<>();
			for (String id : ALL) {
				first.put(id, bar.element(id));
			}
			for (int ticks = 2; ticks <= 200; ticks += 11) {
				play(bar, ticks);
				for (String id : ALL) {
					assertEquals(first.get(id), bar.element(id), name + ": " + id);
				}
			}
		});
	}

	@Test
	void fromTwoToTwelveOClockMovesNothingNotEvenTheDateBeforeIt() {
		everyFontAndScale((font, gui, name) -> {
			Bar bar = new Bar(font, 1920f, REPORTED);
			float two = bar.set("test_date", "Spring 24th, 2:20pm").tick();
			float day = bar.layout.pieceX[at("test_date")][1];
			assertEquals(two, bar.set("test_date", "Spring 24th, 12:20pm").after(8_000L), name);
			assertEquals(day, bar.layout.pieceX[at("test_date")][1], name);
			assertEquals(two, bar.set("test_date", "Spring 24th, 1:00pm").after(8_000L), name);
		});
	}

	@Test
	void aValueThatGoesBackAndForthBetweenTwoLengthsKeepsTheLongerOne() {
		Bar bar = new Bar(BarFonts.inter(3), 1920f, REPORTED);
		bar.set("coords", "-128 99 -304").tick();
		float tall = bar.set("coords", "-128 100 -304").tick();
		for (int step = 0; step < 40; step++) {
			// over and under a hill, several seconds on each side
			assertEquals(tall, bar.set("coords", step % 2 == 0 ? "-128 98 -304" : "-128 101 -304").after(5_000L));
		}
		// only after a long time below does the room go, once
		bar.set("coords", "-128 98 -304").tick();
		assertEquals(tall, bar.after(InfoBarSlots.NUMBER_SHRINK_AFTER_MILLIS - 100L));
		assertTrue(bar.after(200L) < tall);
	}

	@Test
	void anotherWorldStartsWithWhatItNeeds() {
		Bar bar = new Bar(BarFonts.inter(3), 1920f, REPORTED);
		float far = bar.set("coords", "-12345 64 20480").tick();
		// the renderer forgets the widths with the world
		bar.layout.reset();
		float near = bar.set("coords", "-2 70 -69").tick();
		assertTrue(near < far - 30f, near + " after " + far);
		assertEquals(1, play(bar, 200).size());
	}

	@Test
	void theCoordinatesHaveNoGapBeforeNorInsideThem() {
		everyFontAndScale((font, gui, name) -> {
			Bar bar = new Bar(font, 1920f, REPORTED);
			bar.set("coords", "-2 70 -69").tick();
			int i = at("coords");
			assertEquals(0f, bar.layout.charX[i][0], name + ": the first letter stands right after the icon");
			assertEquals(bar.layout.textWidth[i], bar.layout.unitX[i], CLOSE, name + ": the direction stands right after the last number");
			// what is kept for longer values: one digit at most here
			assertTrue(bar.layout.valueWidth[i] - bar.layout.textWidth[i] <= bar.layout.digitWidth + CLOSE, name);
			bar.set("coords", "-128 72 -304").tick();
			assertEquals(bar.layout.valueWidth[i], bar.layout.textWidth[i], CLOSE, name + ": nothing is kept beyond the digits in use");
		});
	}

	private static Bar longest(InfoBarLayout.Measure font, float screen, String[] elements) {
		Bar bar = new Bar(font, screen, elements);
		bar.set("clock", "12:59 PM").set("fps", "1240").set("ping", "9999").set("tps", "20.0").set("area", "Glacite Mineshafts")
			.set("song", "A Very Long Song Title That Goes On And On Forever").set("coords", "-29999999 -64 -29999999").set("test_coins", "999,999,999,999")
			.set("test_mayor", "Technoblade").set("memory", "100%").set("cps", "64").set("test_date", "Early Autumn 31st, 12:50pm");
		bar.unit[at("coords")] = "NW";
		return bar;
	}

	@Test
	void nothingStandsPastTheBarsEdgeWithTheLongestValues() {
		everyFontAndScale((font, gui, name) -> {
			for (int screen : new int[] {1280, 1920, 2560, 3840}) {
				for (String[] elements : new String[][] {ALL, REPORTED, {"test_date"}, {"area"}, {"coords"}}) {
					for (float lyrics : new float[] {-1f, 337f}) {
						for (InfoBarFeature.Style style : InfoBarFeature.Style.values()) {
							Bar bar = longest(font, (float) screen / gui, elements);
							bar.in.style = style;
							bar.in.lyricRoom = lyrics;
							bar.tick();
							bar.assertInside(name + ", " + screen + ", " + style + ", " + elements.length + " elements, lyrics " + lyrics);
						}
					}
				}
			}
		});
	}

	@Test
	void theElementsGiveWayInTheirFixedOrder() {
		Bar wide = longest(BarFonts.inter(3), 4000f, ALL);
		wide.set("coords", "-128 72 -304");
		wide.in.lyricRoom = 177f;
		float whole = wide.tick();
		assertEquals("Early Autumn 31st, 12:50pm", wide.shown("test_date"));
		List<String> seen = new ArrayList<>();
		Bar bar = longest(BarFonts.inter(3), 4000f, ALL);
		bar.set("coords", "-128 72 -304");
		bar.in.lyricRoom = 177f;
		float song = wide.element("song");
		for (float room = whole; room > 120f; room -= 1f) {
			bar.in.room = room;
			bar.tick();
			bar.assertInside("room " + room);
			if (seen.size() < 2 && !bar.shown("test_date").startsWith("Early")) {
				assertEquals(InfoBarLayout.SONG_LEAST, song, 1f, "the song gave all it can before another text gave way");
			}
			song = bar.element("song");
			note(seen, "the song is shorter", bar.shows("song") && bar.element("song") < wide.element("song") - CLOSE);
			note(seen, "the date without its first word", bar.shown("test_date").equals("Autumn 31st, 12:50pm"));
			note(seen, "short coins", bar.shown("test_coins").equals("999.99M"));
			note(seen, "only the time", bar.shown("test_date").equals("12:50pm"));
			note(seen, "a text cut", bar.shown("test_mayor").endsWith("..."));
			note(seen, "the place cut", bar.shown("area").endsWith("..."));
			note(seen, "no line", !bar.layout.fpsLine);
			note(seen, "the last element left", !bar.shows("test_date"));
		}
		assertEquals(List.of("the song is shorter", "the date without its first word", "short coins", "only the time", "a text cut", "the place cut", "no line",
			"the last element left"), seen);
	}

	private static void note(List<String> seen, String what, boolean now) {
		if (now && !seen.contains(what)) {
			seen.add(what);
		}
	}

	@Test
	void aSungLineMovesNoOtherElementsText() {
		// a screen on which the whole bar has no room
		Bar bar = longest(BarFonts.inter(3), 640f, ALL);
		bar.in.lyricRoom = 177f;
		bar.tick();
		String date = bar.shown("test_date");
		float coords = bar.element("coords");
		bar.in.lyricRoom = 60f;
		bar.tick();
		assertEquals(date, bar.shown("test_date"));
		assertEquals(coords, bar.element("coords"));
	}

	@Test
	void theLongestTextsAreWholeWhereThereIsRoom() {
		everyFontAndScale((font, gui, name) -> {
			Bar bar = longest(font, 4000f, ALL);
			bar.tick();
			assertEquals("Early Autumn 31st, 12:50pm", bar.shown("test_date"), name);
			assertEquals("Glacite Mineshafts", bar.shown("area"), name);
			assertEquals("Technoblade", bar.shown("test_mayor"), name);
			assertEquals("999,999,999,999", bar.shown("test_coins"), name);
			assertFalse(bar.layout.crowdedOut(at("test_date")), name);
		});
	}

	@Test
	void aStackedBarGrowsWithItsLongestValue() {
		everyFontAndScale((font, gui, name) -> {
			Bar bar = new Bar(font, 1920f / gui, ALL);
			bar.in.style = InfoBarFeature.Style.STACKED;
			bar.set("test_date", "Late Spring 14th, 4:30pm").tick();
			assertEquals("Late Spring 14th, 4:30pm", bar.shown("test_date"), name);
			assertTrue(bar.width() > InfoBarLayout.STACK_WIDTH && bar.width() <= InfoBarLayout.STACK_MOST, name);
			Bar small = new Bar(font, 1920f / gui, "clock", "fps", "song");
			small.in.style = InfoBarFeature.Style.STACKED;
			assertEquals(InfoBarLayout.STACK_WIDTH, small.tick(), name);
		});
	}

	@Test
	void allDigitsAreEquallyWide() {
		for (int gui : GUI_SCALES) {
			for (char c = '0'; c <= '9'; c++) {
				assertEquals(BarFonts.pixel(gui).width("0", 1f, true), BarFonts.pixel(gui).width(String.valueOf(c), 1f, true), "Minecraft font " + c);
			}
			// Inter's 1 is narrower than its 0, so the bar draws every digit in a cell of the widest
			assertTrue(BarFonts.inter(gui).width("1", 1f, true) < BarFonts.inter(gui).width("0", 1f, true));
			Bar bar = new Bar(BarFonts.inter(gui), 1920f, REPORTED);
			bar.set("test_date", "Spring 11th, 11:11pm").tick();
			float ones = bar.layout.textWidth[at("test_date")];
			bar.set("test_date", "Spring 28th, 10:40pm").tick();
			assertEquals(ones, bar.layout.textWidth[at("test_date")], CLOSE);
		}
	}
}
