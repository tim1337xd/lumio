package dev.tim1337.lumio.features.music;

/**
 * How strongly a word of the lyrics in the world glows, the same for Cut-out and Classic: with "Off" no glow at all; with "Sung word" the word being sung
 * and no other, coming in and going softly; with "Whole text" the same soft glow around every word shown, all the time: the sung word gets no more of it
 * (it shows by its fill alone), and a line already sung keeps a weaker one as it dims. Nothing about it ever changes at once from one frame to the next.
 * Plain numbers, so it is unit tested.
 */
final class LyricGlow {
	/** With Whole text, every word glows this much of the sung word's glow with Sung word. */
	static final float REST_SHARE = 0.45f;
	/** How much of that a line keeps once it is sung and fully dimmed. */
	static final float DIMMED_KEEPS = 0.5f;
	/**
	 * Classic lights the words with one soft halo around a whole line of thin letters, a far fainter light than the Cut-out's glow around each heavy word:
	 * at the same share it lit what lies behind by a few levels only. It is raised by this.
	 */
	static final float CLASSIC_REST_GAIN = 1.6f;

	/**
	 * With Sung word the glow of a word comes in over this, and goes over this once the next is sung, in milliseconds: slow enough that it never pops
	 * (at most about a tenth of the glow from one frame to the next at 60 frames a second).
	 */
	static final long IN_MS = 240L;
	static final long OUT_MS = 360L;

	private LyricGlow() {
	}

	/**
	 * @param now   the time of the lyrics
	 * @param start when the word is sung, and {@code end} when the next one is
	 * @return how far it is the one being sung, from 0 to 1, for its glow: it comes and goes softly
	 */
	static float sung(long now, long start, long end) {
		return soft(now, start, end, IN_MS, OUT_MS);
	}

	/**
	 * @return how far something that holds from {@code start} to {@code end} is there at {@code now}, from 0 to 1: it eases in over {@code inMs} and, from
	 * where it got to, out over {@code outMs}, so a short one that never got all the way in never jumps up before it goes
	 */
	static float soft(long now, long start, long end, long inMs, long outMs) {
		if (now < start) {
			return 0f;
		}
		if (now <= end) {
			return smooth((now - start) / (float) inMs);
		}
		return smooth((end - start) / (float) inMs) * (1f - smooth((now - end) / (float) outMs));
	}

	/** @return how much is left of a word's full glow that starts to go at {@code end}, as {@link #sung} lets it go: from 1 to 0 over {@link #OUT_MS} */
	static float going(long now, long end) {
		return now <= end ? 1f : 1f - smooth((now - end) / (float) OUT_MS);
	}

	/** @return the glow Whole text gives every word of a line, as a share of the sung word's with Sung word: less as the line dims as one already sung */
	static float rest(float dim) {
		return REST_SHARE * (1f - (1f - DIMMED_KEEPS) * Math.clamp(dim, 0f, 1f));
	}

	/**
	 * @param sung how far the word is the one being sung, 0 to 1 ({@link #sung}); it only counts with Sung word
	 * @param dim  how far its line is dimmed as one already sung, 0 to 1
	 * @return its glow for the chosen Glow, as a share of the sung word's with Sung word
	 */
	static float of(MusicFeature.WorldGlow mode, float sung, float dim) {
		return switch (mode) {
			case OFF -> 0f;
			case SUNG_WORD -> Math.clamp(sung, 0f, 1f);
			case WHOLE_TEXT -> rest(dim);
		};
	}

	/**
	 * The glow of a word of a line that knows its words' times (Cut-out).
	 *
	 * @param start    when the word is sung, and {@code next} when the next one is ({@link Long#MAX_VALUE} for the last word)
	 * @param againAt  when the line was sung again where it stands, or {@link Long#MIN_VALUE}: the last word still has its glow from the time
	 *                 before then, which goes softly instead of at once
	 * @param previous how far the line is dimmed as one already sung, 0 to 1
	 * @param quiet    a quiet word (in brackets), which never glows as the sung word
	 * @return its glow, as a share of the sung word's with Sung word
	 */
	static float word(MusicFeature.WorldGlow mode, long now, long start, long next, long againAt, float previous, boolean quiet) {
		if (mode != MusicFeature.WorldGlow.SUNG_WORD) {
			return of(mode, 0f, previous);
		}
		float sung = quiet ? 0f : sung(now, start, next);
		if (!quiet && againAt != Long.MIN_VALUE && next == Long.MAX_VALUE) {
			sung = Math.max(sung, going(now, againAt));
		}
		return of(mode, sung * (1f - Math.clamp(previous, 0f, 1f)), previous);
	}

	/** @return whether there is a glow pass at all: none with Glow Off, where the text is drawn crisp (its thin shadow stays where needed) */
	static boolean drawn(MusicFeature.WorldGlow mode) {
		return mode != MusicFeature.WorldGlow.OFF;
	}

	/** @return whether the word being sung has a glow of its own: only with Sung word (Whole text lights every word alike) */
	static boolean ofSungWord(MusicFeature.WorldGlow mode) {
		return mode == MusicFeature.WorldGlow.SUNG_WORD;
	}

	/** @return the glow of the words of a Classic line, as a share of the full glow; 0 with Off and Sung word */
	static float classicRest(MusicFeature.WorldGlow mode, float dim) {
		return mode == MusicFeature.WorldGlow.WHOLE_TEXT ? rest(dim) * CLASSIC_REST_GAIN : 0f;
	}

	private static float smooth(float t) {
		float x = Math.clamp(t, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/**
	 * The glow of the word being sung in a Classic line, which knows the word only by where its sung letters reach, not by its times: the glow follows
	 * the word at the lyrics' time, in over {@link #IN_MS}, and a word it left goes over {@link #OUT_MS} from where its glow stood. A line sung again
	 * where it stands, or dimmed as an older one, lets its last word's glow go the same way. One per line, kept with it; no allocation while it runs.
	 */
	static final class Follow {
		/** No word glows. */
		static final int NONE = -1;
		/** The words whose glow is still going: enough that one only goes before its time with words shorter than a tenth of a second. */
		private static final int SLOTS = 6;
		/** Slot 0 is the word glowing now, the others those going. */
		private final int[] keys = new int[SLOTS];
		private final float[] levels = new float[SLOTS];
		private long at = Long.MIN_VALUE;
		/**
		 * A follow not moved for longer than this (its line was not drawn, or the Glow was just switched to Sung word) starts where it stands now:
		 * the glow shows at once, as a setting does, and nothing comes in late for a word long sung.
		 */
		static final long STALE_MS = 400L;

		Follow() {
			clear();
		}

		void clear() {
			java.util.Arrays.fill(keys, NONE);
			java.util.Arrays.fill(levels, 0f);
			at = Long.MIN_VALUE;
		}

		/**
		 * Moves to a time of the lyrics.
		 *
		 * @param key      the word glowing now (any number that tells it from the others of its line), or {@link #NONE}
		 * @param now      the time of the lyrics, in milliseconds; a step back holds everything where it is, a first step or one after
		 *                 {@link #STALE_MS} puts everything where it goes at once
		 * @param animated false: everything is where it goes at once
		 */
		void step(int key, long now, boolean animated) {
			boolean fresh = at == Long.MIN_VALUE || now - at > STALE_MS;
			float passed = !animated || fresh ? Float.MAX_VALUE : now < at ? 0f : now - at;
			at = now;
			if (key != keys[0]) {
				float back = 0f;
				for (int i = 1; i < SLOTS; i++) {
					if (keys[i] == key && key != NONE) {
						back = levels[i];
						keys[i] = NONE;
						levels[i] = 0f;
					}
				}
				if (keys[0] != NONE && levels[0] > 0f) {
					int free = 1;
					for (int i = 1; i < SLOTS; i++) {
						if (keys[i] == NONE) {
							free = i;
							break;
						}
						free = levels[i] < levels[free] ? i : free;
					}
					keys[free] = keys[0];
					levels[free] = levels[0];
				}
				keys[0] = key;
				levels[0] = back;
			}
			float in = Math.min(1f, passed / IN_MS);
			float out = Math.min(1f, passed / OUT_MS);
			levels[0] = keys[0] == NONE ? 0f : Math.min(1f, levels[0] + in);
			for (int i = 1; i < SLOTS; i++) {
				levels[i] = Math.max(0f, levels[i] - out);
				keys[i] = levels[i] > 0f ? keys[i] : NONE;
			}
		}

		/** @return the strongest glow of any word, from 0 to 1 */
		float strongest() {
			float most = 0f;
			for (float level : levels) {
				most = Math.max(most, level);
			}
			return most;
		}

		/** @return how many words may glow: read each with {@link #key} and {@link #level} */
		int slots() {
			return SLOTS;
		}

		/** @return the word of a slot, or {@link #NONE} */
		int key(int slot) {
			return keys[slot];
		}

		/** @return how much of its glow the word of a slot has, from 0 to 1 */
		float level(int slot) {
			return levels[slot];
		}
	}
}
