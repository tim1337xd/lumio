package dev.tim1337.lumio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.addon.Adapters;
import dev.tim1337.lumio.api.draw.Canvas;
import dev.tim1337.lumio.api.feature.AddonFeature;
import dev.tim1337.lumio.api.feature.AddonPanel;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.PageOutline;
import dev.tim1337.lumio.config.setting.Setting;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** A sheet made of parts: each part is an open section with its switch and its own page's rows, and the search finds all of it and knows where it is. */
class SheetPartsTest {
	private static final String OUTLINE = """
		test_spots | Main | Shows | spots_shown | Markers | | old beacons
		test_spots | Page Places @pin | Where | spots_far
		test_spots | Advanced | Fine | spots_fade
		test_part_panel | Main | Look | panel_rows
		test_part_panel | Main | Look | look_row
		""";

	private static final class Spots extends AddonFeature {
		Spots() {
			super("test_spots", "Corpse spots", "A part of a test add-on.", true);
			searchWords("graves");
			add(settings().toggle("spots_shown", Component.literal("Beacons"), true), "General");
			add(settings().toggle("spots_far", Component.literal("Far places"), true), "General");
			add(settings().toggle("spots_fade", Component.literal("Fading"), true), "General");
		}
	}

	private static final class Loot extends AddonPanel {
		Loot() {
			super("test_part_panel", "Corpse loot", "A panel of a test add-on.", true, Anchor.LEFT, false, 0f, 0f);
			add(settings().toggle("panel_rows", Component.literal("Rows"), true), "General");
		}

		@Override
		public int panelWidth() {
			return 10;
		}

		@Override
		public int panelHeight() {
			return 10;
		}

		@Override
		public void drawPanel(Canvas canvas, GuiGraphicsExtractor graphics, Minecraft client) {
		}
	}

	private static final class Corpses extends AddonFeature {
		Corpses(AddonFeature... parts) {
			super("test_corpses", "Corpses", "A feature made of parts.", true, false);
			for (AddonFeature part : parts) {
				addChild(part);
			}
		}
	}

	private static Feature spots;
	private static Feature loot;
	private static Feature corpses;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
		Spots first = new Spots();
		Loot second = new Loot();
		corpses = Adapters.featureOf(new Corpses(first, second));
		spots = Adapters.featureOf(first);
		loot = Adapters.featureOf(second);
		var outlines = PageOutline.parse(OUTLINE);
		spots.useOutline(outlines.get("test_spots"));
		loot.useOutline(outlines.get("test_part_panel"));
	}

	/** @return the rows of the sheet as "section: key" */
	private static List<String> rows() {
		return SheetRows.of(corpses, false).stream().map(entry -> entry.title() + ": " + entry.setting().key()).toList();
	}

	@Test
	void eachPartIsASectionWithItsSwitchAndItsOwnPage() {
		assertEquals(List.of("Corpse spots: enabled", "Corpse spots · Shows: spots_shown", "Corpse spots ·  : page_overview", "Corpse spots ·  : page_links",
			"Corpse loot: enabled", "Corpse loot · Look: panel_rows", "Corpse loot · Look: look_row"), rows());
		assertEquals("Shows", SheetRows.headingOf("Corpse spots · Shows"), "under the part's own heading");
		assertTrue(SheetRows.headingOf("Corpse spots ·  ").isBlank(), "the links have no heading");
	}

	private static List<SettingsSearch.Hit> find(String query) {
		return SettingsSearch.find(SettingsSearch.words(query), List.of(corpses, spots, loot), feature -> feature == corpses, setting -> false);
	}

	private static List<String> paths(String query) {
		List<String> paths = new ArrayList<>();
		for (SettingsSearch.Hit hit : find(query)) {
			paths.add((hit.setting() == null ? hit.feature().nameText() : hit.setting().labelText()) + " = " + hit.path());
		}
		return paths;
	}

	@Test
	void theSearchFindsAPartsRowsWithTheirPlace() {
		assertEquals(List.of("Markers = Corpses  ›  Corpse spots  ›  Shows"), paths("markers"));
		assertEquals(List.of("Markers = Corpses  ›  Corpse spots  ›  Shows"), paths("old beacons"), "by the name it had");
		assertEquals(List.of("Far places = Corpses  ›  Corpse spots  ›  Places  ›  Where"), paths("far"));
		assertEquals(List.of("Fading = Corpses  ›  Corpse spots  ›  Advanced  ›  Fine"), paths("fading"));
		assertEquals(List.of("Rows = Corpses  ›  Corpse loot  ›  Look"), paths("rows"));
	}

	@Test
	void aPartIsFoundByItsNameAndItsWords() {
		assertEquals(List.of("Corpse spots = Corpses"), paths("corpse spots"));
		assertEquals(List.of("Corpse spots = Corpses"), paths("graves"));
		// it leads to the parent's sheet, at the part's switch
		assertSame(corpses, SheetRows.sheetOf(spots));
		assertSame(spots.settingOf("enabled"), SheetRows.firstOf(spots));
		assertTrue(rows().contains("Corpse spots: enabled"));
	}

	@Test
	void everyResultIsWhereItsPathSays() {
		for (Feature part : List.of(spots, loot)) {
			for (SettingsSearch.Hit hit : find("")) {
				if (hit.feature() != part || hit.setting() == null) {
					continue;
				}
				Feature view = part.viewOf(hit.setting());
				List<SheetRows.Entry> shown = SheetRows.of(view != null ? view : corpses, false);
				assertTrue(shown.stream().anyMatch(entry -> SheetRows.shows(entry.setting(), hit.setting())), hit.path() + " / " + hit.setting().key());
			}
		}
		Setting<?> mode = loot.settingOf("look_mode");
		assertEquals("test_part_panel_look", loot.viewOf(mode).id(), "a part's look is on its Look sheet");
		assertNull(spots.viewOf(spots.settingOf("spots_shown")));
	}

	@Test
	void nothingOfAPartWhoseSheetNoPageLists() {
		assertEquals(List.of(), SettingsSearch.find(SettingsSearch.words("corpse"), List.of(corpses, spots, loot), feature -> false, setting -> false));
	}
}
