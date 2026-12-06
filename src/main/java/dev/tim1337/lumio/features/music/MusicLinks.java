package dev.tim1337.lumio.features.music;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;

import java.net.URI;

/**
 * The music source setup's two Spotify addresses (its developer dashboard and its sign-in page): opened in the browser only after the game's own
 * question with the exact address, as every other link of Lumio. Lumio never requests them itself.
 */
final class MusicLinks {
	private MusicLinks() {
	}

	/** Asks whether to open an address in the browser, over the screen that shows now; on the render thread. */
	static void ask(URI address) {
		Minecraft client = Minecraft.getInstance();
		client.execute(() -> ConfirmLinkScreen.confirmLinkNow(client.gui.screen(), address));
	}
}
