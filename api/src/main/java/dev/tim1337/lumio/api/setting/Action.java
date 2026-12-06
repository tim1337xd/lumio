package dev.tim1337.lumio.api.setting;

import dev.tim1337.lumio.api.feature.KeyPlace;

import net.minecraft.client.KeyMapping;

/** A row with a button that does something when clicked. */
public interface Action extends AddonSetting<Void> {
	/** Asks before the action runs. @return this */
	Action confirm();

	/**
	 * Shows a key beside the button, where the player sets it: for a key that does what the button does. It works wherever the row stands, also among
	 * a page's lead settings. The key is the game's key mapping: what the player set is kept there, and nothing of it is saved with the settings. Call it when the key is
	 * registered; without {@code addKey} for the same key, which would list it on the feature's sheet as well. @return this
	 *
	 * @since 1.37.0
	 */
	Action key(KeyMapping mapping, KeyPlace place);
}
