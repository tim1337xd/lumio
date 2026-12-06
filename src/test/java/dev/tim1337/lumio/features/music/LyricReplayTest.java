package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.features.music.MusicService.LyricLine;
import dev.tim1337.lumio.features.music.MusicService.Word;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * A line sung again while it stands keeps its place, and its being sung is played again with the new occurrence's own times: a line three times in a row has
 * three runs of it, also with another line between two of them, with word timings and without.
 */
class LyricReplayTest {
	private static final String HOOK = "carry me over the river";
	private static final String OTHER = "nobody ever believed";
	private static final float ROOM = 400f;

	private static LyricLine timed(long startMs, String text, long... starts) {
		List<Word> words = new ArrayList<>();
		int from = 0;
		for (int i = 0; i < starts.length; i++) {
			int to = text.indexOf(' ', from) < 0 ? text.length() : text.indexOf(' ', from);
			words.add(new Word(from, to, startMs + starts[i], startMs + starts[i] + 150L));
			from = to + 1;
		}
		return new LyricLine(startMs, text, words);
	}

	/** Each time with other word timings, and the last without any. */
	private static List<LyricLine> song(boolean between) {
		List<LyricLine> lines = new ArrayList<>(List.of(timed(1_000L, HOOK, 0L, 300L, 600L, 900L, 1_200L)));
		if (between) {
			lines.add(new LyricLine(3_000L, OTHER));
		}
		lines.add(timed(5_000L, HOOK, 0L, 800L, 1_000L, 1_200L, 1_900L));
		if (between) {
			lines.add(new LyricLine(7_200L, OTHER + " us"));
		}
		lines.add(new LyricLine(9_000L, HOOK));
		lines.add(new LyricLine(12_000L, OTHER));
		return lines;
	}

	/** Two rows for every line, as the drawing lays the same line out the same every time ({@link CutoutRepeats}). */
	private static CutoutLyrics.Measure measure(LyricLine line, long endMs) {
		List<CutoutWords.Piece> pieces = CutoutWords.pieces(line, line.words(), endMs, true, false);
		long second = pieces.get(pieces.size() / 2).startMs();
		return new CutoutLyrics.Measure(new float[] {45f, 45f}, new long[] {line.timeMs(), second}, 0f, pieces.size());
	}

	@Test
	void threeTimesInARowAreThreeRunsEachWithItsOwnTimes() {
		for (boolean between : new boolean[] {false, true}) {
			for (boolean pages : new boolean[] {true, false}) {
				List<LyricLine> song = song(between);
				CutoutColumn column = new CutoutColumn();
				column.plan(song, LyricReplayTest::measure);
				column.start(new CutoutScroll(), 0, 0, ROOM, pages);
				CutoutLyrics.Part standing = column.part(0, 0, !pages);
				int runs = 0;
				int last = -1;
				for (int i = 0; i < song.size(); i++) {
					if (!song.get(i).text().equals(HOOK)) {
						continue;
					}
					column.ahead(i);
					if (last >= 0) {
						assertEquals(last, column.inPlace(i), "occurrence " + i + " is sung where the one before it stands");
						assertEquals(standing.tops()[0], column.part(i, 0, !pages).tops()[0], "on the same rows");
					}
					last = i;
					runs++;
					// every word of this run: not yet sung until its own time, then lit
					LyricLine line = song.get(i);
					List<CutoutWords.Piece> pieces = CutoutWords.pieces(line, line.words(), LyricTimes.lineEnd(song, i), true, false);
					for (int w = 1; w < pieces.size(); w++) {
						long start = pieces.get(w).startMs();
						assertTrue(start > line.timeMs(), "words one after the other");
						if (start - line.timeMs() > LyricReplay.RESET_MS) {
							assertEquals(1f, LyricReplay.waiting(start - 1L, line.timeMs(), start), 1e-3f, "run " + runs + " word " + w + " waits for its time");
						}
						assertEquals(0f, LyricReplay.waiting(start + LyricReplay.LEAST_DIP_MS + LyricReplay.LIGHT_MS, line.timeMs(), start), 1e-3f, "and is lit by it");
					}
				}
				assertEquals(3, runs);
				// the lines after it have their own places
				assertEquals(-1, column.inPlace(1 + (between ? 0 : 2)), "another line has a place of its own");
			}
		}
	}

	@Test
	void itGoesBackSoftlyAndQuickly() {
		float before = 0f;
		for (long now = 1_000L; now <= 1_000L + LyricReplay.RESET_MS; now += 5L) {
			float waiting = LyricReplay.waiting(now, 1_000L, 3_000L);
			assertTrue(waiting >= before && waiting - before < 0.06f, "no hard flash: " + before + " to " + waiting);
			before = waiting;
		}
		assertEquals(1f, before, 1e-3f);
		// the first word is sung as the line starts: it dips, and lights up again
		assertEquals(0f, LyricReplay.waiting(1_000L, 1_000L, 1_000L));
		assertTrue(LyricReplay.waiting(1_000L + LyricReplay.LEAST_DIP_MS, 1_000L, 1_000L) > 0.3f);
		assertEquals(0f, LyricReplay.waiting(1_000L + LyricReplay.LEAST_DIP_MS + LyricReplay.LIGHT_MS, 1_000L, 1_000L), 1e-3f);
		assertEquals(1f, LyricReplay.before(0f), 1e-6f);
		assertEquals(0f, LyricReplay.before(LyricReplay.RESET_MS / 1000f), 1e-6f);
		assertEquals(0f, LyricReplay.before(Float.MAX_VALUE), 1e-6f, "a line sung once");
	}

	@Test
	void aLineThatHasLeftTheRoomStandsAnew() {
		List<LyricLine> song = new ArrayList<>(List.of(new LyricLine(0L, HOOK)));
		for (int i = 1; i <= 5; i++) {
			song.add(new LyricLine(i * 3_000L, OTHER + " " + "abcdef".charAt(i) + "nyone"));
		}
		song.add(new LyricLine(18_000L, HOOK));
		CutoutColumn column = new CutoutColumn();
		column.plan(song, LyricReplayTest::measure);
		column.start(new CutoutScroll(), 0, 0, 160f, true);
		for (int i = 0; i < song.size(); i++) {
			column.ahead(i);
		}
		assertEquals(-1, column.inPlace(6), "its first copy has gone over the top");
	}

	@Test
	void onTheScreenALineSungAgainIsOneLine() {
		List<LyricLine> song = song(false);
		LyricReplay.Runs runs = new LyricReplay.Runs();
		List<LyricLine> shown = runs.of(song);
		assertEquals(2, shown.size());
		assertSame(song.getFirst(), shown.getFirst());
		for (int i = 0; i < 3; i++) {
			assertEquals(0, runs.index(i));
		}
		assertEquals(1, runs.index(3));
		assertEquals(5 + 1, new LyricReplay.Runs().of(song(true)).size(), "with others between them they are lines of their own");
	}
}
