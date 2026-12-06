package dev.tim1337.lumio.addon;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.feature.AddonFeature;
import dev.tim1337.lumio.api.feature.AddonPage;
import dev.tim1337.lumio.api.setting.Action;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.setting.ActionRowSetting;
import dev.tim1337.lumio.config.setting.NoteSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.menu.FeatureListFeature;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A category page with only "Report a problem" (`AddonPage.reportRow`, API 1.38.0): a plain row before its lead settings, no tag on the page or its
 * features and no note; a page still being tested keeps its note, its report row on a card of its own and its tags.
 */
class AddonReportRowTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	private static final class Hunt extends AddonFeature {
		final Action open = settings().action("open", Component.literal("Overview"), Component.literal("Open"), false, () -> {
		});

		Hunt(String id) {
			super(id, "Hunt", "A feature of a test add-on.", false);
		}
	}

	private static Feature pageOf(AddonPage page) {
		return (Feature) page.subPages().getFirst();
	}

	@Test
	void aPlainReportRowAndNoTag() {
		Hunt hunt = new Hunt("test_report_hunt");
		AddonPage page = AddonPage.create("test_report_page", "Test page", "", 0, "star").category("Hunt", hunt)
			.page("Hunt", "", 0, "star", null).pageLead("Hunt", "Hunt", hunt.open).reportRow("Hunt");
		FeatureListFeature own = (FeatureListFeature) pageOf(page);
		List<Setting<?>> rows = own.settings();
		assertEquals("Report a problem", rows.get(0).labelText());
		assertTrue(assertInstanceOf(ActionRowSetting.class, rows.get(0)).isPlain(), "a row on the lead's card");
		assertEquals(own.sectionOf(rows.get(0)), own.sectionOf(rows.get(1)), "the same card as the lead");
		assertEquals("Overview", rows.get(1).labelText());
		assertTrue(rows.stream().noneMatch(NoteSetting.class::isInstance), "no note");
		assertFalse(own.isWorkInProgress(), "no tag on the page");
		assertFalse(Adapters.featureOf(hunt).isWorkInProgress(), "no tag on its features");
		assertFalse(((FeatureListFeature) Adapters.featureOf(page)).isWorkInProgress("Hunt"));
	}

	@Test
	void aPageStillBeingTestedKeepsItsNoteAndTags() {
		Hunt hunt = new Hunt("test_report_tested");
		AddonPage page = AddonPage.create("test_report_tested_page", "Test page", "", 0, "star").category("Hunt", hunt)
			.page("Hunt", "", 0, "star", null).pageLead("Hunt", "Hunt", hunt.open).workInProgress("Hunt");
		FeatureListFeature own = (FeatureListFeature) pageOf(page);
		List<Setting<?>> rows = own.settings();
		assertEquals(FeatureListFeature.WORK_IN_PROGRESS_NOTE, rows.get(0).labelText());
		assertEquals("Report a problem", rows.get(1).labelText());
		assertFalse(((ActionRowSetting) rows.get(1)).isPlain(), "a card of its own under the note");
		assertTrue(own.isWorkInProgress());
		assertTrue(Adapters.featureOf(hunt).isWorkInProgress());
	}
}
