package dev.tim1337.lumio.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.FeatureManager;
import dev.tim1337.lumio.config.PageOutline;
import dev.tim1337.lumio.config.PageOutlines;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.KeySetting;
import dev.tim1337.lumio.config.setting.MultiSelectSetting;
import dev.tim1337.lumio.config.setting.Setting;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** The settings search finds every row at its place, by its name and the name it had before, and none of the rows that are gone. */
class SettingsSearchTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
		PageOutlines.apply("lumio");
	}

	private static List<SettingsSearch.Hit> find(String query) {
		return SettingsSearch.find(SettingsSearch.words(query), FeatureManager.features(), feature -> true, setting -> true,
			setting -> KeySetting.in(setting) != null ? "" : setting.searchText() + " " + setting.searchWords());
	}

	/** @return the settings found, with their place: "Sun, Moon = Sky › Shows" */
	private static List<String> settings(String query) {
		List<String> found = new ArrayList<>();
		for (SettingsSearch.Hit hit : find(query)) {
			if (hit.setting() != null) {
				found.add(hit.setting().labelText() + " = " + hit.path().replace(SettingsSearch.STEP, " > "));
			}
		}
		return found;
	}

	/** The resets of places are in the HUD editor and the notices' own editor: what they were called leads there, and no row of a sheet is left. */
	@Test
	void aPlacesResetIsFoundWhereItIsNow() {
		assertEquals(List.of("Where they show = Notifications > Shows"), settings("reset place"));
		assertEquals(List.of(), settings("reset position"));
		assertEquals(List.of(), settings("back to theme default"));
		for (String query : new String[] {"reset position", "reset place", "hud editor", "edit hud layout"}) {
			assertTrue(SettingsSearch.matches(SettingsSearch.words(query), MacScreen.HUD_EDITOR_WORDS), query);
		}
	}

	@Test
	void everyRowOfEveryOutlineIsFoundWhereItIs() {
		List<String> wrong = new ArrayList<>();
		int rows = 0;
		for (Feature feature : FeatureManager.features()) {
			PageOutline outline = feature.outline();
			if (outline == null) {
				continue;
			}
			for (PageOutline.Row row : outline.rows()) {
				Setting<?> setting = feature.settingOf(row.key());
				// the Look row and the like only open a sheet, whose rows are found themselves
				if (setting == null || !setting.isVisible() || !setting.searchable() || !feature.settings().contains(setting)) {
					continue;
				}
				rows++;
				String where = feature.id() + "." + row.key();
				List<SettingsSearch.Hit> hits = find(setting.labelText()).stream().filter(hit -> hit.setting() == setting).toList();
				if (hits.size() != 1) {
					wrong.add(where + " is found " + hits.size() + " times");
					continue;
				}
				String path = hits.getFirst().path();
				String page = row.place() == PageOutline.Place.PAGE ? row.page().title() : row.advanced() ? "Advanced" : null;
				if (!path.startsWith(feature.nameText()) || page != null && !path.contains(SettingsSearch.STEP + page) || !path.contains(row.group())) {
					wrong.add(where + " is said to be at " + path);
				}
			}
		}
		assertTrue(rows > 150, "checked only " + rows);
		assertEquals(List.of(), wrong);
	}

	@Test
	void everyResultIsShownOnThePageItLeadsTo() {
		List<String> wrong = new ArrayList<>();
		for (SettingsSearch.Hit hit : find("")) {
			Feature feature = hit.feature();
			if (hit.setting() == null || feature.outline() == null) {
				continue;
			}
			Feature view = feature.viewOf(hit.setting());
			if (SheetRows.of(view != null ? view : feature, false).stream().noneMatch(entry -> SheetRows.shows(entry.setting(), hit.setting()))) {
				wrong.add(feature.id() + "." + hit.setting().key());
			}
		}
		assertEquals(List.of(), wrong);
	}

	@Test
	void theRemovedSettingsAreNotFound() {
		for (String gone : List.of("bright at night", "vignette", "steady size", "shrink after", "song cover", "adlibs in brackets", "clickable links", "chat search", "exact width", "exact song width")) {
			assertEquals(List.of(), settings(gone), gone);
		}
	}

	@Test
	void theTrailsLimitsAreFound() {
		// the section's name counts too, so this finds both rows of "All trails"
		assertTrue(settings("max trails").contains("Max trails = Trails > Advanced > All trails"));
		assertEquals(List.of("Max distance = Trails > Advanced > All trails"), settings("trails max distance"));
		assertTrue(settings("max distance").contains("Max distance = Trails > Advanced > All trails"));
	}

	@Test
	void movedRowsAreFoundAtTheirNewPlace() {
		assertEquals(List.of("Ignore Haste = Held item > Motion"), settings("ignore haste"));
		assertEquals(List.of("Seconds = Chat > Added"), settings("seconds").stream().filter(found -> found.startsWith("Seconds")).toList());
		assertTrue(settings("collapse repeats x2").contains("Collapse repeats = Chat > Added"), "by the name it had");
		assertTrue(settings("font").contains("Font = Boss bars > Look"));
		assertTrue(settings("column width").contains("Column width = Player list > Look"));
		assertTrue(settings("cut on beat").contains("Cut on beat = Cinematic camera > Film"));
		assertTrue(settings("calm instrumentals").contains("Calm instrumentals = Cinematic camera > Film"));
	}

	@Test
	void chipsAreOneResultAndFoundByEachName() {
		BooleanSetting sun = (BooleanSetting) ModFeatures.SKY.settingOf("show_sun");
		for (String name : List.of("sun", "moon", "stars")) {
			List<SettingsSearch.Hit> hits = find(name).stream().filter(hit -> hit.feature() == ModFeatures.SKY && hit.setting() instanceof MultiSelectSetting).toList();
			assertEquals(List.of("sky_shows"), hits.stream().map(hit -> hit.setting().key()).filter(key -> key.endsWith("_shows")).toList(), name);
		}
		assertTrue(find("sun").stream().noneMatch(hit -> hit.setting() == sun), "not once more on its own");
		// each is still saved under its own key, and the row itself saves nothing
		assertTrue(ModFeatures.SKY.save().has("show_sun") && ModFeatures.SKY.save().has("molten_moon"));
		assertTrue(!ModFeatures.SKY.save().has("sky_shows") && !ModFeatures.SKY.save().has("molten_shows"));
	}

	@Test
	void theChatsLinksStandInNoSection() {
		for (SheetRows.Entry entry : SheetRows.of(ModFeatures.CHAT, false)) {
			assertEquals(entry.setting().key().equals("page_links"), entry.title().isEmpty(), entry.setting().key());
		}
	}

	@Test
	void advancedIsOnlyForFourRowsOrMore() {
		List<String> small = new ArrayList<>();
		for (Feature feature : FeatureManager.features()) {
			PageOutline outline = feature.outline();
			// the notifications' last row there goes to its position editor
			if (outline != null && !outline.advanced().isEmpty() && outline.advanced().size() < 4 && !feature.id().equals("notifications")) {
				small.add(feature.id());
			}
		}
		assertEquals(List.of(), small);
	}
}
