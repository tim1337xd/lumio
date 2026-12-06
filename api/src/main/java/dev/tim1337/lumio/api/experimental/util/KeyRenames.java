package dev.tim1337.lumio.api.experimental.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Old names of renamed key mappings. A key mapping is kept by its name (in the game's options.txt and in Lumio's copy of the keys): a mapping registered
 * under a new name would start unbound. Named here, the key the player set under the old name moves to the new one, once, at the next game start.
 * Call it while the mod starts (its {@code onInitialize}), before the game reads its options; keep the line for good.
 */
public final class KeyRenames {
	/** Bounds the list: far more renames than a mod ever has. */
	private static final int MOST = 256;
	private static final Map<String, String> NEW_BY_OLD = new ConcurrentHashMap<>();

	private KeyRenames() {
	}

	/**
	 * Says that a key mapping was renamed.
	 *
	 * @param oldName the name it had, such as "key.lumio-skyblock.warp"
	 * @param newName the name it is registered under now, such as "key.lumio-skyblock.diana_warp"
	 */
	public static void renamed(String oldName, String newName) {
		if (oldName == null || newName == null || oldName.equals(newName) || NEW_BY_OLD.size() >= MOST) {
			return;
		}
		NEW_BY_OLD.put(oldName, newName);
	}

	/** @return every rename, old name to new name */
	public static Map<String, String> all() {
		return Map.copyOf(NEW_BY_OLD);
	}
}
