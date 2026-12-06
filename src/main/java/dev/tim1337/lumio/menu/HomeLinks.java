package dev.tim1337.lumio.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;

import java.net.URI;
import java.util.List;

/**
 * Where Lumio is at home outside the game: the buttons in the Home page's header and their results in the settings search (2026-12-04). Opening one
 * asks first with the game's own window, which shows the exact address, as "Report a problem" does; the browser opens it, Lumio itself never requests
 * it. A new address here is also listed in the project's security rules.
 */
public enum HomeLinks {
	GITHUB("GitHub", "code", "https://github.com/tim1337xd/lumio", "source code project releases");

	/** Every link, in the order of the buttons. */
	public static final List<HomeLinks> ALL = List.of(values());

	private final String title;
	private final String icon;
	private final String address;
	private final String words;

	HomeLinks(String title, String icon, String address, String words) {
		this.title = title;
		this.icon = icon;
		this.address = address;
		this.words = words;
	}

	public String title() {
		return title;
	}

	/** @return a neutral icon, never the service's logo */
	public String icon() {
		return icon;
	}

	public String address() {
		return address;
	}

	/** @return what the settings search finds it by */
	public String searchText() {
		return title + " " + words;
	}

	/** Asks whether to open it in the browser, over the screen that shows now. */
	public void ask() {
		ConfirmLinkScreen.confirmLinkNow(Minecraft.getInstance().gui.screen(), URI.create(address));
	}
}
