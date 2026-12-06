package dev.tim1337.lumio.api.experimental.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Shorter forms of an add-on's info bar segments ("Late Summer 14th, 12:20pm", "Summer 14th, 12:20pm", "12:20pm"). The bar never lets a text stick out:
 * where the whole text does not fit, it shows the next shorter form, and cuts with "..." only where there is none. Named once, while the game starts;
 * asked only when the text changed, at most three times for one text.
 */
public final class InfoShortForms {
	private static final Map<String, UnaryOperator<String>> SHORTER = new ConcurrentHashMap<>();

	private InfoShortForms() {
	}

	/**
	 * @param segment the id of the segment ({@code InfoSegment.id()})
	 * @param shorter makes the next shorter form of a text of the segment, also of a form it made itself; null when there is none
	 */
	public static void of(String segment, UnaryOperator<String> shorter) {
		SHORTER.put(segment, shorter);
	}

	/** @return the next shorter form of a segment's text, or null when there is none */
	public static String shorter(String segment, String text) {
		UnaryOperator<String> shorter = SHORTER.get(segment);
		String next = shorter == null ? null : shorter.apply(text);
		return next == null || next.isEmpty() || next.length() >= text.length() ? null : next;
	}
}
