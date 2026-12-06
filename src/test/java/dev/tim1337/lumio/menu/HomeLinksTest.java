package dev.tim1337.lumio.menu;

import dev.tim1337.lumio.ui.HeaderButtons;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The links in the Home page's header (2026-12-04): the address, each behind the question, and how their buttons give way. */
class HomeLinksTest {
	@Test
	void theAddressesAreTheOnesTheUserNamed() {
		assertEquals("https://github.com/tim1337xd/lumio", HomeLinks.GITHUB.address());
		assertEquals("[GITHUB]", HomeLinks.ALL.toString(), "GitHub alone (the Discord button went again on 2026-12-05)");
		for (HomeLinks link : HomeLinks.ALL) {
			assertEquals("https", URI.create(link.address()).getScheme());
			assertTrue(Files.exists(Path.of("src/main/resources/assets/lumio/textures/gui/icon_" + link.icon() + ".png")), link + " has its icon");
		}
	}

	@Test
	void everyLinkAsksFirst() throws IOException {
		String source = Files.readString(Path.of("src/main/java/dev/tim1337/lumio/menu/HomeLinks.java"));
		assertTrue(source.contains("ConfirmLinkScreen.confirmLinkNow("), "the game's question with the address");
		for (String direct : new String[] {"openUri", "Desktop", "HttpClient", "openConnection"}) {
			assertTrue(!source.contains(direct), "never " + direct);
		}
	}

	@Test
	void theNamesDropBeforeAnythingElseGivesWay() {
		// two buttons with an icon and one without (What is new): the widths of their texts
		float[] texts = {34f, 32f, 54f};
		boolean[] icons = {true, true, false};
		int[] whole = HeaderButtons.widths(texts, icons, 300);
		int[] narrow = HeaderButtons.widths(texts, icons, 150);
		assertTrue(whole[0] > 34 && whole[1] > 32, "the names show where there is room");
		assertTrue(narrow[0] < 34 && narrow[0] == narrow[1], "the icons alone, both alike");
		assertEquals(whole[2], narrow[2], "What is new never shrinks");
		assertArrayEquals(narrow, HeaderButtons.widths(texts, icons, 10), "nor does it in less room still");
		int need = HeaderButtons.total(whole);
		assertArrayEquals(whole, HeaderButtons.widths(texts, icons, need), "exactly enough room is enough");
		assertArrayEquals(narrow, HeaderButtons.widths(texts, icons, need - 1));
	}

	@Test
	void buttonsWithoutAnIconKeepTheirTextAsBefore() {
		int[] widths = HeaderButtons.widths(new float[] {30f, 60f}, new boolean[] {false, false}, 10);
		assertArrayEquals(new int[] {46, 76}, widths);
	}
}
