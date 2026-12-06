package dev.tim1337.lumio.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** A page's "Report a problem" leads to the repo of the mod the page belongs to, never an add-on's page to Lumio's. */
class ReportLinksTest {
	private static final String ADDON = "https://github.com/tim1337xd/Lumio-SkyBlock/issues";

	@Test
	void aPageOfLumioLinksToLumio() {
		assertEquals(ReportLinks.LUMIO, ReportLinks.forPage(false, null));
	}

	@Test
	void anAddonPageLinksToItsOwnRepo() {
		assertEquals(ADDON, ReportLinks.forPage(true, ADDON));
	}

	@Test
	void anAddonPageNeverLinksToLumio() {
		assertNull(ReportLinks.forPage(true, null), "no issues page named: no button, not Lumio's");
		assertNull(ReportLinks.forPage(true, "http://example.org/issues"), "only https");
		assertNull(ReportLinks.forPage(true, "javascript:alert(1)"));
	}
}
