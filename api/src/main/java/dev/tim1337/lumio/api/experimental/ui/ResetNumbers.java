package dev.tim1337.lumio.api.experimental.ui;

import dev.tim1337.lumio.api.setting.AddonSetting;
import dev.tim1337.lumio.api.spi.Backend;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Lumio's window "Reset numbers": the one place where what an add-on counted is cleared, so no settings sheet has rows for it. An add-on registers
 * its lines once, while it starts: a tracker with a number for the session, today and all time, or something saved with one button. Every button
 * asks once more before it clears. The window opens from a page's link ({@link dev.tim1337.lumio.api.feature.AddonPage#pageLink} to {@link #TITLE}),
 * from a feature's sheet ({@link #link}) and from Menu settings › About › Help, where it is listed while a line is registered.
 */
public final class ResetNumbers {
	/** The window's name, also as the target of a page's link. */
	public static final String TITLE = "Reset numbers";
	/** The key of the row {@link #link} makes, for the page's outline. */
	public static final String LINK_KEY = "reset_numbers";

	/**
	 * One number of a tracker.
	 *
	 * @param shown the number as its button shows it, short ("12.4M"); read a few times a second while the window is open
	 * @param clear clears this number and nothing else, and has it saved; run after the second click, on the game's thread
	 */
	public record Number(Supplier<String> shown, Runnable clear) {
	}

	/** A line of the trackers: its name, a short line under it read when drawn (or null), and its three numbers. */
	public record Tracker(String name, Supplier<String> note, Number session, Number today, Number allTime) {
	}

	/** A line of what is saved: its name, a short line under it read when drawn (or null), the button's text and what it clears. */
	public record Saved(String name, Supplier<String> note, String button, Runnable clear) {
	}

	/**
	 * A button at the very end of the window that clears much at once, such as every tracker's all-time numbers.
	 *
	 * @param name     the row's name, such as "Reset all"
	 * @param note     a short line under it read when drawn, or null
	 * @param button   the button's text
	 * @param question what the button says after the first click, naming what goes; a second click within a few seconds clears
	 * @param clear    clears it all and has it saved; run after the second click, on the game's thread
	 */
	public record ResetAll(String name, Supplier<String> note, String button, String question, Runnable clear) {
	}

	private static final List<Tracker> TRACKERS = new ArrayList<>();
	private static final List<ResetAll> RESET_ALL = new ArrayList<>();
	private static final List<Saved> SAVED = new ArrayList<>();

	private ResetNumbers() {
	}

	/** Adds a tracker's line, after the ones before; once, while the add-on starts. */
	public static void add(Tracker tracker) {
		TRACKERS.add(tracker);
	}

	/** Adds a line to "Saved"; once, while the add-on starts. */
	public static void add(Saved saved) {
		SAVED.add(saved);
	}

	/** Adds a button at the window's end, after the ones before; once, while the add-on starts. */
	public static void add(ResetAll all) {
		RESET_ALL.add(all);
	}

	public static List<ResetAll> resetAll() {
		return List.copyOf(RESET_ALL);
	}

	public static List<Tracker> trackers() {
		return List.copyOf(TRACKERS);
	}

	public static List<Saved> saved() {
		return List.copyOf(SAVED);
	}

	/** @return whether no line is registered, so the window is offered nowhere */
	public static boolean isEmpty() {
		return TRACKERS.isEmpty() && SAVED.isEmpty();
	}

	/**
	 * @param text what the link is about, such as "Counted numbers"
	 * @return a quiet row for the end of a feature's sheet that opens the window; its key is {@link #LINK_KEY}, and it saves nothing
	 */
	public static AddonSetting<Void> link(String text) {
		return Backend.get().resetNumbersLink(text);
	}
}
