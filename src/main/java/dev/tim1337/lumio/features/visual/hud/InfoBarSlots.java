package dev.tim1337.lumio.features.visual.hud;

import java.util.Arrays;

/**
 * Keeps the info bar from moving as its values change: each value has a slot sized for what it usually shows at its longest (FPS and ping three
 * digits, TPS "20.0", a time two hour digits, memory and clicks two digits, the coordinates the digits in use and their sign), measured with every
 * digit in the same cell. A value that needs more room widens its slot at once; the slot only narrows again once the shorter value has held for a
 * while, so a value that goes back and forth between two lengths keeps one width. Plain numbers, so it is unit tested.
 */
final class InfoBarSlots {
	/** How long a shorter text (a song, an island) has to hold before its slot narrows. */
	static final long SHRINK_AFTER_MILLIS = 3_000L;
	/** The same for a number, which comes back to its longer values: coordinates while walking about, coins while spending. */
	static final long NUMBER_SHRINK_AFTER_MILLIS = 30_000L;
	/** How long the bar takes to grow or shrink to a new width. */
	static final float RESIZE_SECONDS = 0.15f;
	/** The digits a number's slot holds at least: FPS and ping. */
	static final int LEAST_DIGITS = 3;
	/** Memory in percent and clicks per second hardly ever show more, and the coordinates start with no less. */
	static final int TWO_DIGITS = 2;
	private static final String[] HALVES_OF_DAY = {"am", "pm", "AM", "PM"};

	private final float[] held;
	/** When the slot may narrow; 0 while its value needs all of it. */
	private final long[] narrowAt;

	InfoBarSlots(int count) {
		held = new float[count];
		narrowAt = new long[count];
	}

	/**
	 * @return the text whose width a value's slot keeps at least: the value with every digit a 0, made as long as the value's usual largest (so
	 *         99 FPS keeps the room of 100, and 2:20pm that of 12:20pm)
	 */
	static String template(InfoBarSegment.Kind kind, String text) {
		return switch (kind) {
			case FPS, PING -> padDigits(zeros(text), LEAST_DIGITS);
			case MEMORY, CPS -> padDigits(zeros(text), TWO_DIGITS);
			case TPS -> longer(zeros(text), "00.0");
			case CLOCK, TEXT -> times(zeros(text));
			case COORDS -> coordinates(text);
			default -> zeros(text);
		};
	}

	/** @return the text with every digit a 0 */
	static String zeros(String text) {
		StringBuilder out = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			out.append(isDigit(c) ? '0' : c);
		}
		return out.toString();
	}

	/** Only the digits that have a cell of their own: those of other scripts are letters here. */
	static boolean isDigit(char c) {
		return c >= '0' && c <= '9';
	}

	/** @return a number of zeros with at least so many digits: "00" becomes "000" */
	private static String padDigits(String zeros, int digits) {
		int have = 0;
		for (int i = 0; i < zeros.length(); i++) {
			if (zeros.charAt(i) == '0') {
				have++;
			}
		}
		return have >= digits ? zeros : "0".repeat(digits - have) + zeros;
	}

	/** @return the text with two hour digits in each of its times: "0:00 PM" keeps the room of "00:00 PM", also after a date */
	private static String times(String zeros) {
		StringBuilder out = new StringBuilder(zeros.length() + 1);
		for (int i = 0; i < zeros.length(); i++) {
			boolean hour = zeros.startsWith("0:00", i) && (i == 0 || zeros.charAt(i - 1) != '0' && zeros.charAt(i - 1) != ':');
			out.append(hour ? "00" : zeros.substring(i, i + 1));
		}
		return out.toString();
	}

	/** @return the template with its time in the other half of the day, as "pm" is a little wider than "am"; null without such a time at its end */
	static String otherHalfOfDay(String template) {
		for (int half = 0; half < HALVES_OF_DAY.length; half++) {
			String end = HALVES_OF_DAY[half];
			if (template.endsWith(end) && template.length() > end.length() && !Character.isLetter(template.charAt(template.length() - end.length() - 1))) {
				return template.substring(0, template.length() - end.length()) + HALVES_OF_DAY[half ^ 1];
			}
		}
		return null;
	}

	private static String longer(String a, String b) {
		return b.length() > a.length() ? b : a;
	}

	/**
	 * @return the coordinates with the room the place needs, "9 72 -304" keeping "-000 00 -000": east and north share the digits in use, since
	 *         whoever is at 304 in one direction soon is in the other, each with its sign; the height has its own digits, and a sign below zero
	 */
	private static String coordinates(String text) {
		String[] numbers = text.split(" ");
		int across = TWO_DIGITS;
		for (int i = 0; i < numbers.length; i++) {
			if (i != 1 || numbers.length < 3) {
				across = Math.max(across, digits(numbers[i]));
			}
		}
		StringBuilder out = new StringBuilder(text.length() + 8);
		for (int i = 0; i < numbers.length; i++) {
			boolean height = i == 1 && numbers.length == 3;
			out.append(i == 0 ? "" : " ").append(height && !numbers[i].startsWith("-") ? "" : "-")
				.append("0".repeat(height ? Math.max(TWO_DIGITS, digits(numbers[i])) : across));
		}
		return out.toString();
	}

	private static int digits(String number) {
		return number.startsWith("-") ? number.length() - 1 : number.length();
	}

	/**
	 * @param needed what the value needs now
	 * @return the width a slot keeps: what the value needs when that is more than before, at once; less only after the shorter value held
	 */
	float hold(int slot, float needed, long nowMillis, long shrinkAfterMillis) {
		float kept = held[slot];
		if (needed >= kept - 0.01f || kept <= 0f || narrowAt[slot] != 0L && nowMillis >= narrowAt[slot]) {
			held[slot] = needed;
			narrowAt[slot] = 0L;
			return needed;
		}
		if (narrowAt[slot] == 0L) {
			narrowAt[slot] = nowMillis + shrinkAfterMillis;
		}
		return kept;
	}

	/** Empties a slot: its value is gone. */
	void release(int slot) {
		held[slot] = 0f;
		narrowAt[slot] = 0L;
	}

	/** @return when a held slot may narrow next, so the bar is measured again then; Long.MAX_VALUE while none waits */
	long nextChange() {
		long next = Long.MAX_VALUE;
		for (long at : narrowAt) {
			if (at != 0L) {
				next = Math.min(next, at);
			}
		}
		return next;
	}

	/** Forgets what was held: the bar's look or options changed, or another world has other numbers. */
	void reset() {
		Arrays.fill(held, 0f);
		Arrays.fill(narrowAt, 0L);
	}
}
