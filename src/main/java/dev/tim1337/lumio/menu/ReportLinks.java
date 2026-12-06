package dev.tim1337.lumio.menu;

import java.util.Locale;

/**
 * Where the "Report a problem" button of a page (one still being tested, or one that asks for it) leads: a page of Lumio to Lumio's issues page, a page of an add-on to the
 * issues page its own mod names (the {@code contact.issues} of its fabric.mod.json), never to Lumio's. An add-on that names none gets no
 * button rather than a wrong one. Plain logic, tested without the game.
 */
public final class ReportLinks {
	/** Lumio's issues page, the place its README names for feedback. */
	public static final String LUMIO = "https://github.com/tim1337xd/Lumio/issues";
	private static final String HTTPS = "https://";

	private ReportLinks() {
	}

	/**
	 * @param addonIssues the issues page the add-on's mod names, or null for a page of Lumio itself
	 * @param ofAddon     whether the page belongs to an add-on
	 * @return the page to open, or null when an add-on names no usable one (the button is left out)
	 */
	public static String forPage(boolean ofAddon, String addonIssues) {
		if (!ofAddon) {
			return LUMIO;
		}
		if (addonIssues == null || !addonIssues.toLowerCase(Locale.ROOT).startsWith(HTTPS)) {
			return null;
		}
		return addonIssues.strip();
	}
}
