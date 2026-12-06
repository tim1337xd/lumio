package dev.tim1337.lumio.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

/** "Background off" becomes the Plain style once, globally and per panel; nothing else changes style. */
class PlainMigrationTest {
	private static JsonObject json(String text) {
		return JsonParser.parseString(text).getAsJsonObject();
	}

	@Test
	void backgroundOffBecomesPlainOnce() {
		assertTrue(PlainMigration.becomesPlain(json("{\"hud_background\":false}"), PlainMigration.HUD_BACKGROUND, "hud_panel_style"));
		assertTrue(PlainMigration.becomesPlain(json("{\"background\":false,\"glow\":true}"), PlainMigration.PANEL_BACKGROUND, "panel_style"));
		// moved before: the saved style stays, whatever the old switch says
		assertFalse(PlainMigration.becomesPlain(json("{\"background\":false,\"panel_style\":\"GLASS\"}"), PlainMigration.PANEL_BACKGROUND, "panel_style"));
	}

	@Test
	void backgroundOnOrUnsavedKeepsGlass() {
		assertFalse(PlainMigration.becomesPlain(json("{\"hud_background\":true}"), PlainMigration.HUD_BACKGROUND, "hud_panel_style"));
		assertFalse(PlainMigration.becomesPlain(json("{\"glow\":false}"), PlainMigration.PANEL_BACKGROUND, "panel_style"));
		assertFalse(PlainMigration.becomesPlain(json("{\"background\":\"odd\"}"), PlainMigration.PANEL_BACKGROUND, "panel_style"));
		assertFalse(PlainMigration.becomesPlain(json("{\"background\":[1]}"), PlainMigration.PANEL_BACKGROUND, "panel_style"));
		assertFalse(PlainMigration.becomesPlain(null, PlainMigration.PANEL_BACKGROUND, "panel_style"));
	}

	@Test
	void thePanelStylePlainBecomesTheThemePlainOnce() {
		assertTrue(PlainMigration.themeBecomesPlain(json("{\"hud_panel_style\":\"PLAIN\",\"hud_theme\":\"DARK\"}"), "hud_panel_style", "hud_theme"));
		assertTrue(PlainMigration.themeBecomesPlain(json("{\"hud_panel_style\":\"PLAIN\"}"), "hud_panel_style", "hud_theme"));
		// moved already: the theme is Plain
		assertFalse(PlainMigration.themeBecomesPlain(json("{\"hud_panel_style\":\"PLAIN\",\"hud_theme\":\"PLAIN\"}"), "hud_panel_style", "hud_theme"));
		// the style Glass, or none saved: nothing changes
		assertFalse(PlainMigration.themeBecomesPlain(json("{\"hud_panel_style\":\"GLASS\",\"hud_theme\":\"DARK\"}"), "hud_panel_style", "hud_theme"));
		assertFalse(PlainMigration.themeBecomesPlain(json("{\"hud_theme\":\"LIGHT\"}"), "hud_panel_style", "hud_theme"));
		assertFalse(PlainMigration.themeBecomesPlain(json("{\"hud_panel_style\":[1]}"), "hud_panel_style", "hud_theme"));
		assertFalse(PlainMigration.themeBecomesPlain(null, "hud_panel_style", "hud_theme"));
	}
}
