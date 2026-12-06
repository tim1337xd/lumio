package dev.tim1337.lumio.features.music;

import dev.tim1337.lumio.features.music.MusicService.LyricLine;

import java.util.ArrayList;
import java.util.List;

/**
 * A line sung again while it still stands: it keeps its place, its size and its layout, and only the effect of being sung is played again, with the new
 * occurrence's own times. Its words go back to "not yet sung" with a short soft dim and light up again one after the other. Plain logic, tested without
 * the game.
 */
final class LyricReplay {
	/** The words go back to "not yet sung" over this time, and one lights up again over this. */
	static final long RESET_MS = 180L;
	static final long LIGHT_MS = 110L;
	/** A word sung right as the line starts again still dips for this long first, so it is seen to be sung again. */
	static final long LEAST_DIP_MS = 90L;

	private LyricReplay() {
	}

	/**
	 * @param now       the time of the lyrics, in milliseconds
	 * @param lineStart when the line started again
	 * @param wordStart when the word is sung in it
	 * @return how far the word is "not yet sung", from 0 (as any word of its line) to 1
	 */
	static float waiting(long now, long lineStart, long wordStart) {
		if (now <= lineStart) {
			return 0f;
		}
		long lights = Math.max(wordStart, lineStart + LEAST_DIP_MS);
		float dimmed = smooth((Math.min(now, lights) - lineStart) / (float) RESET_MS);
		return now <= lights ? dimmed : dimmed * (1f - smooth((now - lights) / (float) LIGHT_MS));
	}

	/** @return how much of the line's being sung the time before is still seen, from 1 as it starts again to 0 */
	static float before(float secondsSince) {
		return 1f - smooth(secondsSince * 1000f / RESET_MS);
	}

	private static float smooth(float t) {
		float x = Math.clamp(t, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/**
	 * The lines of a song as a view on the screen lists them: a line sung again right after itself, in the same words, is the one line it is, so nothing
	 * moves while it is. Kept for the lyrics they were made for.
	 */
	static final class Runs {
		private List<LyricLine> of;
		private List<LyricLine> lines = List.of();
		private int[] run = new int[0];

		/** @return the lines, each run of the same words once */
		List<LyricLine> of(List<LyricLine> all) {
			if (all != of) {
				of = all;
				run = new int[all.size()];
				List<LyricLine> out = new ArrayList<>(all.size());
				for (int i = 0; i < run.length; i++) {
					if (i == 0 || !again(all.get(i - 1), all.get(i))) {
						out.add(all.get(i));
					}
					run[i] = out.size() - 1;
				}
				lines = out;
			}
			return lines;
		}

		/** @return where a line of the lyrics given last is among them */
		int index(int line) {
			return run[line];
		}
	}

	/** @return whether a line is the one before it sung again, in exactly the same words */
	static boolean again(LyricLine before, LyricLine line) {
		return LyricTimes.main(line) && !LyricBreaks.is(line) && line.text().equals(before.text());
	}
}
