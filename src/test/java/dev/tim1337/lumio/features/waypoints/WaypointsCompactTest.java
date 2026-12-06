package dev.tim1337.lumio.features.waypoints;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.api.experimental.waypoint.WaypointStyle;
import dev.tim1337.lumio.config.setting.Setting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The waypoint settings of 2026-11-30 (35 became 16): old configs read without errors, the removed rows keep their default look, the two
 * strengths become one, a group's label background turns the general one on, and the group tab shows only the rows its Show value uses.
 */
class WaypointsCompactTest {
	@TempDir
	Path folder;

	/** A config of beta.2 with every general look value the player could set, all at their defaults. */
	private static final String OLD_DEFAULTS = """
		{"look_text_size": 100.0, "look_text_distance": "SMALLER_FAR", "look_show_name": true, "look_show_distance": true, "look_text_shadow": true,
		 "look_text_background": false, "look_marker": "BOX", "look_line_width": 2.0, "look_fill": 100.0, "look_beam": true, "look_beam_height": 80.0,
		 "look_beam_strength": 100.0, "look_fade_near": true, "look_max_distance": 0.0, "look_icon_size": 100.0,
		 "chat_buttons": true, "temporary_minutes": 3.0, "restart_new_routes": false, "remove_reached": true, "most_temporary": 5.0}""";

	private static WaypointLookSettings loaded(String json) {
		JsonObject config = JsonParser.parseString(json).getAsJsonObject();
		WaypointLookSettings.migrate(config);
		WaypointLookSettings look = new WaypointLookSettings();
		for (Setting<?> setting : look.settings()) {
			setting.load(config.get(setting.key()));
		}
		look.refresh();
		return look;
	}

	@Test
	void anOldConfigAtItsDefaultsLooksExactlyAsBefore() {
		WaypointLookSettings look = loaded(OLD_DEFAULTS);
		assertEquals(WaypointStyle.DEFAULT, look.style());
		for (Setting<?> setting : look.settings()) {
			assertTrue(setting.isDefault(), setting.key());
		}
	}

	@Test
	void onlyFourLookRowsAreKeptTheRestIsNotReadAgain() {
		Set<String> keys = new WaypointLookSettings().settings().stream().map(Setting::key).collect(Collectors.toSet());
		assertEquals(Set.of("look_preview", "look_text_size", "look_text_background", "look_strength", "look_max_distance"), keys);
	}

	@Test
	void aChangedRemovedValueIsNotKept() {
		// the player had the outline, no names, thick lines, a short beam and signs: all fixed at the default look now
		WaypointLookSettings look = loaded("""
			{"look_marker": "OUTLINE", "look_show_name": false, "look_line_width": 5.0, "look_beam": false, "look_beam_height": 20.0,
			 "look_text_distance": "SIGN", "look_text_shadow": false, "look_fade_near": false, "look_icon_size": 180.0}""");
		assertEquals(WaypointStyle.DEFAULT, look.style());
	}

	@Test
	void theKeptValuesStay() {
		WaypointStyle style = loaded("{\"look_text_size\": 150.0, \"look_text_background\": true, \"look_max_distance\": 64.0}").style();
		assertEquals(1.5f, style.textSize(), 1e-6);
		assertTrue(style.textBackground());
		assertEquals(64, style.maxDistance());
		assertEquals(WaypointStyle.Marker.BOX, style.marker());
	}

	@Test
	void theFillOrTheBeamStrengthBecomesStrengthTheFillWinning() {
		assertEquals(0.6f, loaded("{\"look_fill\": 60.0}").style().fill(), 1e-6);
		assertEquals(1.5f, loaded("{\"look_beam_strength\": 150.0}").style().fill(), 1e-6);
		WaypointStyle both = loaded("{\"look_fill\": 60.0, \"look_beam_strength\": 150.0}").style();
		assertEquals(0.6f, both.fill(), 1e-6, "the fill wins");
		assertEquals(0.6f, both.beamStrength(), 1e-6, "one strength for both");
		JsonObject untouched = JsonParser.parseString(OLD_DEFAULTS).getAsJsonObject();
		WaypointLookSettings.migrate(untouched);
		assertFalse(untouched.has(WaypointLookSettings.STRENGTH_KEY), "defaults leave nothing behind");
		JsonObject saved = JsonParser.parseString("{\"look_strength\": 120.0, \"look_fill\": 60.0}").getAsJsonObject();
		WaypointLookSettings.migrate(saved);
		assertEquals(120f, saved.get(WaypointLookSettings.STRENGTH_KEY).getAsFloat(), "a config of the new kind is not moved again");
	}

	@Test
	void brokenOldValuesReadWithoutErrors() {
		WaypointLookSettings look = loaded("{\"look_fill\": \"lots\", \"look_beam_strength\": [1], \"look_marker\": 7, \"look_text_size\": null}");
		assertEquals(WaypointStyle.DEFAULT, look.style());
		WaypointLookSettings.migrate(null);
	}

	@Test
	void noStrengthTakesTheFillButNeverTheBeam() {
		WaypointStyle none = WaypointLookSettings.styleOf(1f, false, 0f, 0);
		assertEquals(0f, none.fillOpacity(0.28f));
		assertEquals(WaypointLookSettings.LEAST_BEAM_STRENGTH, none.beamStrength(), 1e-6);
		WaypointStyle strong = WaypointLookSettings.styleOf(1f, false, 2f, 0);
		assertEquals(0.56f, strong.fillOpacity(0.28f), 1e-6);
		assertEquals(2f, strong.beamStrength(), 1e-6);
	}

	@Test
	void aGroupsLabelBackgroundTurnsTheGeneralOneOnOnce() throws Exception {
		Files.createDirectories(folder);
		Files.writeString(folder.resolve("global.json"), """
			{"groups": [
			  {"id": "a", "name": "Old route", "show": "next", "label_background": true, "label_size": 1.6, "reach": 12, "areas": ["everywhere"],
			   "points": [{"x": 1, "y": 64, "z": 1}]},
			  {"id": "b", "name": "Plain", "show": "all", "label_background": false, "label_size": "big", "reach": -4, "points": []}
			]}""");
		WaypointStore store = new WaypointStore(() -> folder);
		store.loadGlobal(Runnable::run);
		store.flush();
		assertEquals(2, store.groups().size(), "both read, also with values that are no longer kept or broken");
		assertTrue(store.takeOldLabelBackground());
		assertFalse(store.takeOldLabelBackground(), "taken once");
		store.saveNow();
		store.flush();
		String written = Files.readString(folder.resolve("global.json"));
		assertFalse(written.contains("label_background"), written);
		assertFalse(written.contains("label_size"), written);
		assertFalse(written.contains("\"reach\""), written);
		WaypointStore again = new WaypointStore(() -> folder);
		again.loadGlobal(Runnable::run);
		again.flush();
		assertFalse(again.takeOldLabelBackground(), "the file no longer has it");
	}

	@Test
	void theGroupTabShowsOnlyTheRowsItsShowValueUses() {
		assertEquals(List.of(GroupSettingsCard.RowId.SHOW, GroupSettingsCard.RowId.ADVANCE, GroupSettingsCard.RowId.LOBBY, GroupSettingsCard.RowId.MAP),
			GroupSettingsCard.routeRows(WaypointGroup.Show.NEXT));
		assertEquals(List.of(GroupSettingsCard.RowId.MARKER, GroupSettingsCard.RowId.LABEL, GroupSettingsCard.RowId.LINE,
			GroupSettingsCard.RowId.COLOR), GroupSettingsCard.lookRows(WaypointGroup.Show.NEXT));
		for (WaypointGroup.Show show : List.of(WaypointGroup.Show.ALL, WaypointGroup.Show.NEAREST)) {
			assertEquals(List.of(GroupSettingsCard.RowId.SHOW, GroupSettingsCard.RowId.MAP), GroupSettingsCard.routeRows(show), show.name());
			assertEquals(List.of(GroupSettingsCard.RowId.MARKER, GroupSettingsCard.RowId.LABEL, GroupSettingsCard.RowId.COLOR),
				GroupSettingsCard.lookRows(show), show.name());
		}
		assertFalse(GroupSettingsCard.countShown(WaypointGroup.Show.ALL));
		assertTrue(GroupSettingsCard.countShown(WaypointGroup.Show.NEXT));
		assertTrue(GroupSettingsCard.countShown(WaypointGroup.Show.NEAREST));
		// eight rows at most in the two columns: "Through walls" is gone, every waypoint shows through walls (2026-12-01)
		assertEquals(8, GroupSettingsCard.routeRows(WaypointGroup.Show.NEXT).size() + GroupSettingsCard.lookRows(WaypointGroup.Show.NEXT).size());
	}
}
