package dev.tim1337.lumio.features.visual.screen.chat;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which lines the chat keeps to scroll back to. Every line is stored once, whichever tab is open, and belongs to each tab that shows it; it stays as long as
 * it is among the newest lines of at least one of them. So a busy server's lines never push a party line out of the Party tab. Plain logic, tested without
 * the game.
 */
public final class ChatKeep {
	/** Looked through again only after this many more lines: going through them for every line would be wasted work. */
	static final int STEP = 50;

	private int keptLast;

	/**
	 * Takes out the lines no tab needs any more.
	 *
	 * @param newestFirst the stored lines
	 * @param tabs        which lines each tab shows; a line none of them shows counts as one of a tab of its own
	 * @param perTab      how many lines each tab keeps
	 */
	public <M> void trim(List<M> newestFirst, List<? extends Predicate<M>> tabs, int perTab) {
		keptLast = Math.min(keptLast, newestFirst.size());
		if (newestFirst.size() <= perTab || newestFirst.size() < keptLast + STEP) {
			return;
		}
		int[] counts = new int[tabs.size() + 1];
		Set<M> gone = Collections.newSetFromMap(new IdentityHashMap<>());
		for (M line : newestFirst) {
			boolean shown = false;
			boolean kept = false;
			for (int i = 0; i < tabs.size(); i++) {
				if (tabs.get(i).test(line)) {
					shown = true;
					kept |= counts[i]++ < perTab;
				}
			}
			if (!shown) {
				kept = counts[tabs.size()]++ < perTab;
			}
			if (!kept) {
				gone.add(line);
			}
		}
		if (!gone.isEmpty()) {
			newestFirst.removeIf(gone::contains);
		}
		keptLast = newestFirst.size();
	}
}
