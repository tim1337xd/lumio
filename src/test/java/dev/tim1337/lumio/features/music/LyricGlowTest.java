package dev.tim1337.lumio.features.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The Glow choice of the lyrics in the world: none (Off), the sung word alone, coming and going softly, or every word alike (Whole text), the sung one
 * no more than the rest. Nothing of it may change by more than a small step from one frame to the next: not at a word change, in either look, nor as a
 * line is sung again where it stands.
 */
class LyricGlowTest {
	/** One frame at 60 frames a second, in milliseconds. */
	private static final long FRAME_MS = 16L;
	/** The most the glow of a word may change in one frame: with Sung word as it comes and goes, with Whole text (nothing but a line dimming). */
	private static final float SUNG_STEP = 0.11f;
	private static final float EVEN_STEP = 0.015f;
	/** How fast a line already sung dims (WorldLyrics' PREVIOUS_SECONDS), per frame. */
	private static final float PREVIOUS_PER_FRAME = FRAME_MS / 350f;
	/** The words' times of a line: long, short, very short ones in a row, and a held last one. */
	private static final long[] STARTS = {1_000L, 1_600L, 1_750L, 1_810L, 1_870L, 1_930L, 2_400L};
	private static final long AGAIN_MS = 4_000L;

	@Test
	void sungWordGlowsOnlyTheWordBeingSung() {
		assertEquals(1f, LyricGlow.of(MusicFeature.WorldGlow.SUNG_WORD, 1f, 0f));
		assertEquals(0f, LyricGlow.of(MusicFeature.WorldGlow.SUNG_WORD, 0f, 0f));
		assertEquals(0f, LyricGlow.of(MusicFeature.WorldGlow.SUNG_WORD, 0f, 1f));
		assertEquals(0f, LyricGlow.word(MusicFeature.WorldGlow.SUNG_WORD, 5_000L, 1_000L, Long.MAX_VALUE, Long.MIN_VALUE, 0f, true), "a quiet word never");
	}

	@Test
	void wholeTextGlowsEveryWordAlike() {
		float rest = LyricGlow.of(MusicFeature.WorldGlow.WHOLE_TEXT, 0f, 0f);
		assertTrue(rest > 0f, "a word not sung glows");
		assertEquals(rest, LyricGlow.of(MusicFeature.WorldGlow.WHOLE_TEXT, 1f, 0f), "the sung word no more than the others");
		for (long now = 0L; now < 6_000L; now += FRAME_MS) {
			for (int i = 0; i < STARTS.length; i++) {
				assertEquals(rest, LyricGlow.word(MusicFeature.WorldGlow.WHOLE_TEXT, now, STARTS[i], next(i), Long.MIN_VALUE, 0f, i == 2), "every word, all the time");
			}
		}
		float dimmed = LyricGlow.of(MusicFeature.WorldGlow.WHOLE_TEXT, 0f, 1f);
		assertTrue(dimmed > 0f && dimmed < rest, "a line already sung keeps a weaker glow");
	}

	@Test
	void classicWholeTextLightsTheWordsVisibly() {
		// Classic's halo around its thin letters at the Cut-out's share (0.45) lit a background by about 55 levels at most: the words were hardly seen to glow
		float rest = LyricGlow.classicRest(MusicFeature.WorldGlow.WHOLE_TEXT, 0f);
		assertTrue(rest >= 0.65f && rest <= 0.8f, "the words glow clearly, and softly: " + rest);
		float dimmed = LyricGlow.classicRest(MusicFeature.WorldGlow.WHOLE_TEXT, 1f);
		assertTrue(dimmed > 0f && dimmed < rest, "a line already sung keeps a weaker one");
		assertEquals(0f, LyricGlow.classicRest(MusicFeature.WorldGlow.SUNG_WORD, 0f), "Sung word: no other word glows");
		assertEquals(0f, LyricGlow.classicRest(MusicFeature.WorldGlow.OFF, 0f), "Off: none");
		assertTrue(LyricGlow.ofSungWord(MusicFeature.WorldGlow.SUNG_WORD), "Sung word: the sung word has a glow of its own");
		assertFalse(LyricGlow.ofSungWord(MusicFeature.WorldGlow.WHOLE_TEXT), "Whole text: no glow over the line's for the sung word");
		assertFalse(LyricGlow.ofSungWord(MusicFeature.WorldGlow.OFF));
	}

	@Test
	void theGlowGoesFromWordToWordSoftly() {
		long next = 1_600L;
		assertEquals(0f, LyricGlow.sung(999L, 1_000L, next), "not sung yet");
		assertTrue(LyricGlow.sung(1_000L + FRAME_MS, 1_000L, next) < SUNG_STEP, "it comes in softly, never at once");
		assertEquals(1f, LyricGlow.sung(1_000L + LyricGlow.IN_MS, 1_000L, next));
		assertEquals(1f, LyricGlow.sung(next, 1_000L, next), "until the next one starts");
		assertTrue(LyricGlow.sung(next + FRAME_MS, 1_000L, next) > 1f - SUNG_STEP, "then it goes softly");
		assertEquals(0f, LyricGlow.sung(next + LyricGlow.OUT_MS, 1_000L, next));
		assertEquals(1f, LyricGlow.sung(90_000L, 1_000L, Long.MAX_VALUE), "the last word keeps it");
		// a word too short to come in fully goes from where it got to, never first up to the full glow
		float reached = LyricGlow.sung(1_060L, 1_000L, 1_060L);
		assertTrue(reached < 1f && LyricGlow.sung(1_060L + FRAME_MS, 1_000L, 1_060L) <= reached, "a short word never jumps up as it goes");
	}

	@Test
	void cutoutNoWordStepsAtAWordChange() {
		for (MusicFeature.WorldGlow mode : MusicFeature.WorldGlow.values()) {
			for (boolean again : new boolean[] {false, true}) {
				float[] before = new float[STARTS.length];
				for (long now = 0L; now < 6_000L; now += FRAME_MS) {
					for (int i = 0; i < STARTS.length; i++) {
						// sung again: from then on the words have the new occurrence's times
						long shift = again && now >= AGAIN_MS ? AGAIN_MS - STARTS[0] + 50L : 0L;
						float glow = LyricGlow.word(mode, now, STARTS[i] + shift, i + 1 < STARTS.length ? STARTS[i + 1] + shift : Long.MAX_VALUE,
							again && now >= AGAIN_MS ? AGAIN_MS : Long.MIN_VALUE, 0f, false);
						if (now > 0L) {
							assertStep(mode, before[i], glow, mode + (again ? " sung again" : "") + ", word " + i + " at " + now);
						}
						before[i] = glow;
					}
				}
			}
		}
	}

	@Test
	void cutoutALineDimmingOrComingBackNeverSteps() {
		for (MusicFeature.WorldGlow mode : MusicFeature.WorldGlow.values()) {
			float previous = 0f;
			float before = LyricGlow.word(mode, 3_000L, STARTS[6], Long.MAX_VALUE, Long.MIN_VALUE, previous, false);
			// the line is sung, dims as the next one comes, then is sung again where it stands and comes back
			for (int frame = 0; frame < 120; frame++) {
				previous = frame < 60 ? Math.min(1f, previous + PREVIOUS_PER_FRAME) : Math.max(0f, previous - PREVIOUS_PER_FRAME);
				long now = 3_000L + frame * FRAME_MS;
				long againAt = frame < 60 ? Long.MIN_VALUE : 3_000L + 60 * FRAME_MS;
				float glow = LyricGlow.word(mode, now, frame < 60 ? STARTS[6] : now + 10_000L, Long.MAX_VALUE, againAt, previous, false);
				assertStep(mode, before, glow, mode + " frame " + frame);
				before = glow;
			}
		}
	}

	@Test
	void classicFollowsTheWordsSoftly() {
		LyricGlow.Follow follow = new LyricGlow.Follow();
		float[] before = new float[STARTS.length + 1];
		// a line sung word by word, older at 3 s, sung again where it stands at 4 s
		for (long now = 0L; now < 6_000L; now += FRAME_MS) {
			int key = LyricGlow.Follow.NONE;
			long at = now >= AGAIN_MS ? now - AGAIN_MS + STARTS[0] - 50L : now;
			for (int i = 0; i < STARTS.length; i++) {
				key = at >= STARTS[i] ? i : key;
			}
			follow.step(now >= 3_000L && now < AGAIN_MS ? LyricGlow.Follow.NONE : key, now, true);
			for (int word = 0; word < STARTS.length; word++) {
				float glow = 0f;
				for (int slot = 0; slot < follow.slots(); slot++) {
					glow += follow.key(slot) == word ? follow.level(slot) : 0f;
				}
				assertStep(MusicFeature.WorldGlow.SUNG_WORD, before[word], glow, "Classic, word " + word + " at " + now);
				before[word] = glow;
			}
		}
		// a line sung line by line: one word, kept as it is sung again, gone softly once older
		LyricGlow.Follow line = new LyricGlow.Follow();
		line.step(0, 0L, true);
		float was = line.strongest();
		assertEquals(1f, was, "a line found sung as it is first drawn glows at once");
		for (long now = FRAME_MS; now < 3_000L; now += FRAME_MS) {
			line.step(now < 2_000L ? 0 : LyricGlow.Follow.NONE, now, true);
			assertStep(MusicFeature.WorldGlow.SUNG_WORD, was, line.strongest(), "Classic line by line at " + now);
			was = line.strongest();
		}
		assertEquals(0f, was, "and it is gone");
	}

	@Test
	void classicFollowHoldsOnAStepBackAndJumpsWithoutAnimations() {
		LyricGlow.Follow follow = new LyricGlow.Follow();
		follow.step(1, 1_000L, true);
		follow.step(1, 1_100L, true);
		float level = follow.level(0);
		follow.step(1, 1_050L, true);
		assertEquals(level, follow.level(0), "the clock stepping back holds the glow");
		follow.step(2, 1_060L, false);
		assertEquals(1f, follow.level(0), "without animations the new word glows at once");
		assertEquals(0f, follow.strongest() - follow.level(0), "and the one before is gone");
	}

	@Test
	void classicFollowLeftForAWhileStartsWhereItStands() {
		LyricGlow.Follow follow = new LyricGlow.Follow();
		follow.step(LyricGlow.Follow.NONE, 1_000L, true);
		follow.step(3, 1_016L, true);
		assertTrue(follow.level(0) < SUNG_STEP, "a word coming while it is drawn comes in softly");
		follow.step(4, 1_016L + LyricGlow.Follow.STALE_MS + 1L, true);
		assertEquals(1f, follow.level(0), "not drawn for a while (the Glow just switched to Sung word): the sung word glows at once");
		assertEquals(1f, follow.strongest(), "and the one before is gone");
		assertEquals(0f, follow.level(1) + follow.level(2));
	}

	@Test
	void offDrawsNoGlowPassAndNoTilePass() {
		assertFalse(LyricGlow.drawn(MusicFeature.WorldGlow.OFF), "no glow pass with Glow Off");
		for (float sung : new float[] {0f, 0.5f, 1f}) {
			for (float dim : new float[] {0f, 1f}) {
				assertEquals(0f, LyricGlow.of(MusicFeature.WorldGlow.OFF, sung, dim));
			}
		}
		assertTrue(LyricGlow.drawn(MusicFeature.WorldGlow.SUNG_WORD) && LyricGlow.drawn(MusicFeature.WorldGlow.WHOLE_TEXT));
		assertFalse(CutoutStamp.boxed(false, true), "no tile pass with the key word box off");
		assertTrue(CutoutStamp.boxed(true, true));
		assertFalse(CutoutStamp.boxed(true, false), "and never one for a word that is not the key word");
	}

	@Test
	void savedGlowChoicesKeepTheirNames() {
		assertEquals(MusicFeature.WorldGlow.SUNG_WORD, MusicFeature.WorldGlow.valueOf("SUNG_WORD"));
		assertEquals(MusicFeature.WorldGlow.WHOLE_TEXT, MusicFeature.WorldGlow.valueOf("WHOLE_TEXT"));
	}

	private static long next(int i) {
		return i + 1 < STARTS.length ? STARTS[i + 1] : Long.MAX_VALUE;
	}

	private static void assertStep(MusicFeature.WorldGlow mode, float before, float now, String what) {
		float most = mode == MusicFeature.WorldGlow.SUNG_WORD ? SUNG_STEP : EVEN_STEP;
		assertTrue(Math.abs(now - before) <= most, what + ": " + before + " to " + now);
	}
}
