package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.features.music.CutoutWords.Piece;
import dev.tim1337.lumio.features.music.MusicService.Background;
import dev.tim1337.lumio.features.music.MusicService.LyricLine;
import dev.tim1337.lumio.features.music.MusicService.Word;
import dev.tim1337.lumio.render.CutoutInk;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Long Cut-out lines on a HUD full of panels, at GUI scale 2, 3 and 4: the block has room for the line in its rows (under the HUD where nothing else is
 * free), and no two words that show at the same time ever lie over each other, however small the room, whichever flow, and wherever in the song a column
 * starts anew. The words are measured by the font's own shapes and stand, come and go as the drawing has them.
 */
class CutoutCrowdedTest {
	private static final int COLUMNS = WorldLyricOpenSky.COLUMNS;
	private static final int ROWS = WorldLyricOpenSky.ROWS;
	private static final double HALF_FOV_Y = 35.0;
	private static final double ASPECT = 16.0 / 9.0;
	private static final double TAN = Math.tan(Math.toRadians(HALF_FOV_Y));
	/** The size of the clean letters, in text units; the room kept around an element of the HUD, in GUI pixels. */
	private static final float CLEAN_SIZE = 28.7f;
	private static final int HUD_MARGIN = 10;
	private static final float CUTOUT_EM = CLEAN_SIZE * CutoutLyrics.BIG * CutoutWords.SMALL;
	/** A full HUD: anchored across and down (0 at the left or top, 1 in the middle, 2 at the right or bottom), the offset from there and the size, in GUI pixels. */
	private static final int[][] HUD = {{1, 0, 0, 6, 560, 22}, {1, 0, -7, 41, 165, 20}, {0, 0, 9, 36, 180, 128}, {2, 0, 20, 36, 160, 92}, {2, 0, 206, 36, 130, 70},
		{2, 1, 12, 37, 135, 150}, {0, 2, 2, 26, 400, 130}, {0, 2, 404, 12, 20, 78}, {1, 2, 0, 4, 182, 58}, {1, 2, 0, 94, 200, 12}, {2, 2, 200, 11, 70, 18},
		{2, 2, 8, 108, 110, 30}, {2, 2, 8, 13, 160, 40}};
	private static final int[][] SCREENS = {{1920, 1080, 2}, {1920, 1080, 3}, {1920, 1080, 4}, {3840, 2160, 3}, {3840, 2160, 4}};
	private static final String[] TEXTS = {"somewhere beyond the silver mountains we are waiting for the morning light to come",
		"every window in the city keeps a little candle burning for the travellers tonight",
		"and nobody remembers anything about the yesterday we promised",
		"running faster than the thunder rolling over distant valleys until the rivers sing", "nothing left to say", "oh", "go go go",
		"carry me over the river tonight, carry me home to the valley of light",
		"wherever the lanterns are dancing together, I follow the echo of everything golden",
		"Wir fahren durch die Nacht und niemand weiß, wohin die Straßen uns noch tragen"};
	private static final String[] ADLIBS = {"oh yeah", "all the way to the other side of the water", "hey"};

	// ------------------------------------------------------------------------------------------------ the view

	/** @return a view with this HUD on it: open sky above the horizon and ground below, or a wall all around at a depth */
	private static LyricSpots.Ask ask(int[] screen, float wall, int lineRows) {
		LyricSpots.Ask ask = new LyricSpots.Ask();
		ask.columns = COLUMNS;
		ask.rows = ROWS;
		ask.depth = new float[COLUMNS * ROWS];
		ask.sky = new boolean[COLUMNS * ROWS];
		ask.light = new float[COLUMNS * ROWS];
		for (int r = 0; r < ROWS; r++) {
			for (int c = 0; c < COLUMNS; c++) {
				ask.sky[r * COLUMNS + c] = wall <= 0f && r < ROWS / 2;
				ask.depth[r * COLUMNS + c] = wall > 0f ? wall : r < ROWS / 2 ? 128f : 40f / (r - ROWS / 2f + 1f);
			}
		}
		Arrays.fill(ask.light, 0.3f);
		float perBlock = LyricReach.limited(LyricReach.placed(CUTOUT_EM, HALF_FOV_Y), CUTOUT_EM, CutoutLyrics.COLUMN, HALF_FOV_Y, ASPECT);
		ask.aspect = ASPECT;
		ask.halfWidth = CutoutLyrics.COLUMN * CutoutLyrics.ADLIB_ROOM / 2.0 * perBlock / (TAN * ASPECT);
		ask.rowHeight = CutoutLyrics.height(1) * perBlock / TAN;
		ask.wantedRows = Math.clamp((int) (LyricReach.MOST_BLOCK_HEIGHT * 2.0 / ask.rowHeight), 1, 6);
		ask.lineRows = lineRows;
		int width = screen[0] / screen[2];
		int height = screen[1] / screen[2];
		for (int[] box : HUD) {
			int x = place(box[0], box[2], box[4], width);
			int y = place(box[1], box[3], box[5], height);
			ask.cover((x - HUD_MARGIN) * 2.0 / width - 1.0, (x + box[4] + HUD_MARGIN) * 2.0 / width - 1.0, 1.0 - (y + box[5] + HUD_MARGIN) * 2.0 / height,
				1.0 - (y - HUD_MARGIN) * 2.0 / height);
		}
		// the hand
		ask.cover(0.3, 1.0, -1.0, -0.2);
		return ask;
	}

	private static int place(int anchor, int offset, int size, int screen) {
		return anchor == 0 ? offset : anchor == 1 ? screen / 2 - size / 2 + offset : screen - size - offset;
	}

	@Test
	void theBlockHasRoomForItsLineUnderTheHudRatherThanARowOrNothing() {
		LyricReach.use(LyricReach.Size.AUTO);
		LyricSpots.Spot spot = new LyricSpots.Spot();
		int under = 0;
		for (int[] screen : SCREENS) {
			for (float wall : new float[] {0f, 30f, 12f}) {
				for (int words : new int[] {2, 6, 14}) {
					LyricSpots.Ask ask = ask(screen, wall, words > 9 ? 4 : words > 3 ? 2 : 1);
					ask.scales = LyricReach.autoScales(words, false);
					String where = Arrays.toString(screen) + " wall " + wall + " words " + words;
					assertTrue(LyricSpots.choose(ask, spot), where + ": always somewhere");
					assertTrue(spot.rows >= Math.min(ask.wantedRows, LyricSpots.GOOD_ROWS), where + ": " + spot.rows + " rows");
					assertEquals(ask.scales[0], spot.scale, where + ": at its usual size, however full the HUD");
					assertTrue(LyricSpots.fromCrosshair(spot.x, spot.y, ask.halfWidth * spot.scale, spot.rows * ask.rowHeight * spot.scale / 2.0, 0, 0, ASPECT) >= spot.quiet - 1e-9,
						where + ": clear of the crosshair");
					under += spot.under > 0f ? 1 : 0;
				}
			}
		}
		assertTrue(under > 0, "on a full HUD some reach under it");
	}

	@Test
	void freeRoomIsTakenBeforeAnythingUnderTheHud() {
		LyricSpots.Ask ask = ask(new int[] {1920, 1080, 2}, 30f, 2);
		ask.coveringCount = 0;
		ask.scales = LyricReach.autoScales(12, false);
		// the HUD fills the view but for the upper left
		ask.cover(0.1, 1.0, -1.0, 1.0);
		ask.cover(-1.0, 1.0, -1.0, 0.0);
		ask.lastSide = 1;
		LyricSpots.Spot spot = new LyricSpots.Spot();
		assertTrue(LyricSpots.choose(ask, spot));
		assertEquals(0f, spot.under, "in the free part, though the song's side is the other one");
		assertTrue(spot.x < 0.0 && spot.y > 0.0);
		// with the rest taken as well it reaches under the HUD where that covers least, at its size and in its rows
		float scale = spot.scale;
		int rows = spot.rows;
		ask.cover(-1.0, 0.1, 0.5, 1.0);
		assertTrue(LyricSpots.choose(ask, spot));
		assertTrue(spot.under > 0f && spot.under < 0.5f, "a little under it: " + spot.under);
		assertEquals(scale, spot.scale);
		assertTrue(spot.rows >= Math.min(rows, LyricSpots.GOOD_ROWS));
	}

	@Test
	void atAWallItGetsSmallerBeforeItLosesRowsAndNeverUnderTheLeastSize() {
		LyricReach.use(LyricReach.Size.SMALL);
		LyricSpots.Spot spot = new LyricSpots.Spot();
		for (int[] screen : SCREENS) {
			for (float wall = 3.5f; wall < 10f; wall += 0.5f) {
				LyricSpots.Ask ask = ask(screen, wall, 3);
				assertTrue(LyricSpots.choose(ask, spot), "a wall at " + wall);
				assertTrue(spot.scale >= LyricSpots.LEAST_SCALE - 1e-4f);
				assertTrue(spot.rows >= 3 || spot.scale <= 1f);
			}
		}
		double least = LyricReach.targetCapShare() * LyricSpots.LEAST_SCALE * LyricReach.REFERENCE_HEIGHT;
		assertTrue(least >= 1.4 * LyricReach.SMALL_LEAST_PIXELS_AT_1080, "the smallest words of a block at Small, as small as it gets: " + least + " px at 1080p");
		LyricReach.use(LyricReach.Size.NORMAL);
	}

	// ------------------------------------------------------------------------------------------------ the words

	/** A line laid out: its pieces, its words' boxes and its rows' heights. */
	private record Laid(List<Piece> pieces, CutoutArrange.Box[] words, float[] heights) {
	}

	/** Lays a line out as the drawing does, from the font's own shapes. */
	private static Laid lay(CutoutRepeats repeats, LyricLine line, long endMs) {
		List<Piece> own = CutoutWords.pieces(line, line.words(), endMs, true, true);
		List<String> plain = new ArrayList<>();
		for (Piece piece : own) {
			plain.add(CutoutLexicon.plain(line.text().substring(piece.from(), piece.to())).toLowerCase(Locale.ROOT));
		}
		CutoutRepeats.Laid repeated = repeats.lay(repeats, line.text(), plain, own);
		List<Piece> pieces = repeated.pieces();
		CutoutArrange.Box[] words = new CutoutArrange.Box[pieces.size()];
		for (int i = 0; i < words.length; i++) {
			Piece piece = pieces.get(i);
			CutoutArrange.Box word = new CutoutArrange.Box();
			float[] ink = CutoutInk.bounds(line.text().substring(piece.from(), piece.to()));
			boolean symbol = piece.symbol() != CutoutLexicon.NO_SYMBOL;
			word.onTile = piece.tile();
			float natural = (ink[2] - ink[0]) * CLEAN_SIZE * CutoutLyrics.BIG;
			float room = CutoutLyrics.COLUMN - (symbol ? CutoutLyrics.ROW * CutoutLyrics.BIG * CutoutArrange.SYMBOL_SIZE + CutoutArrange.SYMBOL_GAP : 0f)
				- (word.onTile ? 2f * CutoutLyrics.TILE_PAD : 0f);
			word.size = CutoutWords.fitted(piece.size(), natural, room);
			word.width = natural * word.size;
			word.tall = CutoutLyrics.ROW * CutoutLyrics.BIG * word.size;
			float em = CLEAN_SIZE * CutoutLyrics.BIG * word.size;
			float middle = -CutoutLyrics.MIDDLE_ABOVE_BASELINE * CutoutLyrics.BIG * word.size;
			word.ink = new float[] {-word.width / 2f, ink[1] * em - middle, word.width / 2f, ink[3] * em - middle};
			word.tile = CutoutWords.tile(word.ink, CutoutLyrics.TILE_PAD * word.size);
			words[i] = word;
		}
		return new Laid(pieces, words, CutoutArrange.column(pieces, words, CutoutLyrics.COLUMN, CutoutLyrics.TILE_PAD, repeated.seed()));
	}

	private static CutoutLyrics.Measure measure(CutoutRepeats repeats, LyricLine line, long endMs) {
		Laid laid = lay(repeats, line, endMs);
		long[] starts = new long[laid.heights.length];
		for (int group = 0; group < starts.length; group++) {
			starts[group] = CutoutStack.groupStart(laid.pieces, group);
		}
		return new CutoutLyrics.Measure(laid.heights, starts, 0f, laid.words.length);
	}

	private static LyricLine timed(long startMs, String text, long wordMs) {
		List<Word> words = new ArrayList<>();
		long at = startMs;
		int from = -1;
		for (int i = 0; i <= text.length(); i++) {
			boolean letter = i < text.length() && text.charAt(i) != ' ';
			if (letter && from < 0) {
				from = i;
			} else if (!letter && from >= 0) {
				words.add(new Word(from, i, at, at + wordMs - 40L));
				at += wordMs;
				from = -1;
			}
		}
		return new LyricLine(startMs, text, words);
	}

	/** @return a song of long and short lines, about every second sung again right after itself, some timed by the word and some by the line only */
	private static List<LyricLine> song(Random random) {
		List<LyricLine> lines = new ArrayList<>();
		long at = 500L;
		String before = null;
		for (int i = 0; i < 24; i++) {
			String text = before != null && random.nextInt(3) == 0 ? before : TEXTS[random.nextInt(TEXTS.length)];
			int words = LyricTimes.words(text);
			long wordMs = 180L + random.nextInt(200);
			lines.add(random.nextBoolean() ? timed(at, text, wordMs) : new LyricLine(at, text));
			at += Math.max(700L, words * wordMs) + (random.nextInt(8) == 0 ? 7_000L : random.nextInt(900));
			before = text;
		}
		return lines;
	}

	/** A line standing in the world, as the column shows it. */
	private static final class Standing {
		int line;
		/** The occurrence it is sung as now: itself, or a later line with the same words that stands in its place. */
		int sungAs;
		Laid laid;
		CutoutLyrics.Part part;
		CutoutStack.Timing timing;
		CutoutScroll stack;
		float room;
	}

	/** @return the boxes of the words that show at a time (left, top, right, bottom, from the room's top), and what each is: its line, its row, its word */
	private static void words(Standing standing, List<LyricLine> song, long at, List<float[]> boxes, List<String> names, List<int[]> places) {
		float top = -standing.stack.at(at);
		// a line already sung dims where it stands, as the drawing has it, over a third of a second from when the next one starts
		long next = standing.sungAs + 1 < song.size() ? song.get(standing.sungAs + 1).timeMs() : Long.MAX_VALUE;
		float previous = next == Long.MAX_VALUE ? 0f : Math.clamp((at - next) / 350f, 0f, 1f);
		for (int i = 0; i < standing.laid.words.length; i++) {
			Piece piece = standing.laid.pieces.get(i);
			CutoutArrange.Box word = standing.laid.words[i];
			float middle = top + standing.part.tops()[piece.group()] + word.y;
			if (CutoutStack.light(i, at, standing.timing, previous) * CutoutLyrics.scrolled(middle, 0f, 36f) <= 0.02f) {
				continue;
			}
			boxes.add(new float[] {word.x + word.ink[0], middle + word.ink[1], word.x + word.ink[2], middle + word.ink[3]});
			names.add(song.get(standing.line).text().substring(piece.from(), piece.to()));
			places.add(new int[] {standing.line, piece.group(), i});
		}
	}

	private static CutoutStack.Timing timing(List<Piece> pieces, CutoutLyrics.Part part) {
		long[] appear = new long[pieces.size()];
		long[] goneFrom = new long[pieces.size()];
		long[] goneFor = new long[pieces.size()];
		for (int i = 0; i < appear.length; i++) {
			int group = pieces.get(i).group();
			appear[i] = part.appear()[group] == Long.MAX_VALUE ? Long.MAX_VALUE : Math.max(pieces.get(i).startMs(), part.appear()[group]);
			goneFrom[i] = part.goneFrom()[group];
			goneFor[i] = part.goneFor()[group];
		}
		return new CutoutStack.Timing(appear, goneFrom, goneFor);
	}

	/** Plays a song in a room from a line on; now and then a column starts anew at a line, as after a change of the flow or of the view. */
	private static void play(List<LyricLine> song, int from, float room, CutoutFlow.Mode setting, Random random, String where) {
		play(song, from, room, setting, random, where, false);
	}

	/** @param filmed as in the cinematic camera, which cuts in the middle of a line: its column then starts with the row being sung, the rows before never show */
	private static void play(List<LyricLine> song, int from, float room, CutoutFlow.Mode setting, Random random, String where, boolean filmed) {
		CutoutColumn column = new CutoutColumn();
		CutoutRepeats repeats = new CutoutRepeats();
		column.plan(song, (line, endMs) -> measure(repeats, line, endMs));
		CutoutFlow.Mode flow = setting == CutoutFlow.Mode.AUTO ? CutoutFlow.Mode.PAGES : setting;
		List<Standing> standing = new ArrayList<>();
		for (int line = from; line < song.size(); line++) {
			boolean anew = random.nextInt(4) == 0;
			if (setting == CutoutFlow.Mode.AUTO && random.nextInt(3) == 0) {
				flow = flow == CutoutFlow.Mode.PAGES ? CutoutFlow.Mode.SCROLL : CutoutFlow.Mode.PAGES;
				anew = true;
			}
			CutoutScroll now = standing.isEmpty() ? null : standing.getLast().stack;
			if (anew || !column.goesOn(now, line)) {
				// the column before has gone as the new one comes in
				standing.clear();
				column.start(new CutoutScroll(), line, column.firstRow(line), room, flow == CutoutFlow.Mode.PAGES);
			} else {
				column.ahead(line);
			}
			int copy = column.inPlace(line);
			if (copy >= 0) {
				// sung again: the one standing is the line sung now, and no second one comes
				Standing again = standing.stream().filter(each -> each.sungAs == copy).findFirst().orElseThrow(() -> new AssertionError(where + ": nothing stands in place of it"));
				again.sungAs = line;
			} else {
				standing.add(stand(column, repeats, song, line, column.firstRow(line), flow));
			}
			long next = line + 1 < song.size() ? song.get(line + 1).timeMs() : song.get(line).timeMs() + 4_000L;
			long cut = filmed && random.nextInt(2) == 0 ? song.get(line).timeMs() + random.nextLong(Math.max(1L, next - song.get(line).timeMs())) : Long.MAX_VALUE;
			for (long at = song.get(line).timeMs(); at < next; at += 60L) {
				if (at >= cut) {
					cut = Long.MAX_VALUE;
					standing.clear();
					int row = column.rowAt(line, at);
					column.start(new CutoutScroll(), line, row, room, flow == CutoutFlow.Mode.PAGES);
					standing.add(stand(column, repeats, song, line, row, flow));
				}
				check(song, standing, at, room, where + " line " + line);
			}
		}
	}

	private static Standing stand(CutoutColumn column, CutoutRepeats repeats, List<LyricLine> song, int line, int fromRow, CutoutFlow.Mode flow) {
		Standing fresh = new Standing();
		fresh.line = line;
		fresh.sungAs = line;
		fresh.laid = lay(repeats, song.get(line), LyricTimes.lineEnd(song, line));
		fresh.part = column.part(line, fromRow, flow == CutoutFlow.Mode.SCROLL);
		fresh.timing = timing(fresh.laid.pieces, fresh.part);
		fresh.stack = column.stack();
		return fresh;
	}

	private static void check(List<LyricLine> song, List<Standing> standing, long at, float room, String where) {
		List<float[]> boxes = new ArrayList<>();
		List<String> names = new ArrayList<>();
		List<int[]> places = new ArrayList<>();
		for (Standing each : standing) {
			words(each, song, at, boxes, names, places);
		}
		for (int a = 0; a < boxes.size(); a++) {
			for (int b = a + 1; b < boxes.size(); b++) {
				float[] one = boxes.get(a);
				float[] two = boxes.get(b);
				int first = a;
				int second = b;
				boolean over = Math.min(one[2], two[2]) - Math.max(one[0], two[0]) > 0.01f && Math.min(one[3], two[3]) - Math.max(one[1], two[1]) > 0.01f;
				assertFalse(over, () -> where + " in a room of " + room + " at " + at + " ms: " + describe(names.get(first), places.get(first), one) + " over " + describe(names.get(second), places.get(second), two));
			}
		}
	}

	private static String describe(String word, int[] place, float[] box) {
		return "\"" + word + "\" of line " + place[0] + " row " + place[1] + " " + Arrays.toString(box);
	}

	@Test
	void noWordEverLiesOverAnotherOnAFullHud() {
		LyricReach.use(LyricReach.Size.AUTO);
		LyricSpots.Spot spot = new LyricSpots.Spot();
		for (int[] screen : SCREENS) {
			for (CutoutFlow.Mode flow : CutoutFlow.Mode.values()) {
				for (int seed = 0; seed < 4; seed++) {
					Random random = new Random(seed * 31L + screen[2]);
					LyricSpots.Ask ask = ask(screen, seed % 2 == 0 ? 0f : 6f, 4);
					ask.scales = LyricReach.autoScales(12, false);
					assertTrue(LyricSpots.choose(ask, spot));
					play(song(random), random.nextInt(8), CutoutLyrics.height(spot.rows), flow, random, Arrays.toString(screen) + " " + flow + " seed " + seed);
				}
			}
		}
		LyricReach.use(LyricReach.Size.NORMAL);
	}

	@Test
	void noWordEverLiesOverAnotherInARoomOfAnySize() {
		for (int rows = 1; rows <= 6; rows++) {
			for (CutoutFlow.Mode flow : CutoutFlow.Mode.values()) {
				for (int seed = 0; seed < 6; seed++) {
					Random random = new Random(seed * 101L + rows);
					play(song(random), random.nextInt(8), CutoutLyrics.height(rows), flow, random, flow + " seed " + seed);
				}
			}
		}
	}

	/** The cinematic camera cuts on the beat, in the middle of a line: what was sung before the cut never comes back, also not once the line is over. */
	@Test
	void noWordEverLiesOverAnotherWhenTheCameraCutsInTheMiddleOfALine() {
		for (CutoutFlow.Mode flow : CutoutFlow.Mode.values()) {
			for (int rows = 2; rows <= 5; rows++) {
				for (int seed = 0; seed < 8; seed++) {
					Random random = new Random(seed * 17L + rows);
					play(song(random), random.nextInt(8), CutoutLyrics.height(rows), flow, random, "film " + flow + " seed " + seed, true);
				}
			}
		}
	}

	/** The bug as it was seen: the lyrics came on in the middle of a line sung several times, and all its rows stood on the first one. */
	@Test
	void aLineSungAgainThatStartsAColumnStandsInItsOwnRows() {
		String hook = "carry me over the river tonight, carry me home to the valley of light";
		List<LyricLine> song = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			song.add(new LyricLine(i * 4_000L, hook));
		}
		song.add(new LyricLine(16_000L, "nobody ever believed in the colours we painted"));
		CutoutColumn column = new CutoutColumn();
		CutoutRepeats repeats = new CutoutRepeats();
		column.plan(song, (line, endMs) -> measure(repeats, line, endMs));
		float room = CutoutLyrics.height(3);
		column.start(new CutoutScroll(), 1, column.firstRow(1), room, true);
		CutoutLyrics.Part second = column.part(1, column.firstRow(1), false);
		assertTrue(second.tops().length >= 3);
		for (int row = 1; row < second.tops().length; row++) {
			assertTrue(second.tops()[row] >= second.tops()[row - 1] + second.fit()[row - 1] - 1e-3f, "row " + row + " under the one before: " + Arrays.toString(second.tops()));
		}
		for (int line = 2; line < song.size(); line++) {
			column.ahead(line);
		}
		CutoutLyrics.Part last = column.part(4, column.firstRow(4), false);
		CutoutLyrics.Part before = column.part(3, column.firstRow(3), false);
		assertTrue(last.tops()[0] >= before.tops()[before.tops().length - 1] + before.fit()[before.fit().length - 1], "the next line under them");
		for (CutoutFlow.Mode flow : CutoutFlow.Mode.values()) {
			play(song, 1, room, flow, new Random(1), "hook " + flow);
		}
	}

	/** An ad-lib that stands on a row of its own under its line keeps that room: the next line starts below it. */
	@Test
	void theNextLineKeepsClearOfAnAdlibUnderTheLineBefore() {
		List<LyricLine> song = List.of(new LyricLine(0L, TEXTS[0], List.of(), List.of(new Background(ADLIBS[1], List.of(), 1_000L, 5_000L)), MusicService.SINGER_ONE),
			new LyricLine(4_000L, TEXTS[2]), new LyricLine(8_000L, TEXTS[2]));
		float under = 40f;
		CutoutColumn column = new CutoutColumn();
		column.plan(song, (line, endMs) -> {
			CutoutLyrics.Measure plain = measure(new CutoutRepeats(), line, endMs);
			return new CutoutLyrics.Measure(plain.heights(), plain.starts(), line.backgrounds().isEmpty() ? 0f : under, plain.words());
		});
		column.start(new CutoutScroll(), 0, 0, CutoutLyrics.height(6), true);
		CutoutLyrics.Part first = column.part(0, 0, false);
		CutoutLyrics.Part next = column.part(1, column.firstRow(1), false);
		int last = first.tops().length - 1;
		assertEquals(first.tops()[last] + first.fit()[last] + under, next.tops()[0], 1e-3f);
	}
}
