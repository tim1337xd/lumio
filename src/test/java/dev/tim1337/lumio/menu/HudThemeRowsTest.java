package dev.tim1337.lumio.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.FeatureManager;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.ui.EditableHud;
import dev.tim1337.lumio.ui.PanelStyle;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The rows of the HUD theme card (2026-12-01): "Plain text backing" only while something is Plain (the theme, or an element that is on with its own
 * Style Plain), the glass rows only with a glass theme; hidden, never grayed out, the saved value kept, and the search finds a row only while it shows.
 */
class HudThemeRowsTest {
	private static final List<String> GLASS_ROWS = List.of("hud_see_through", "hud_glow", "hud_glow_soft", "hud_depth");
	private static final String BACKING = "hud_plain_backing";

	/** Every element's Style and switch before a test, put back after it: other tests share the features. */
	private final Map<Setting<Object>, Object> before = new HashMap<>();

	@BeforeAll
	static void start() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	@BeforeEach
	void allFollowTheTheme() {
		remember(menu("hud_theme"));
		remember(menu(BACKING));
		remember(menu("glow"));
		remember(menu("hud_glow"));
		for (Feature feature : FeatureManager.features()) {
			Setting<Object> style = setting(feature, "panel_style");
			if (style != null) {
				remember(style);
				remember(setting(feature, "enabled"));
				style.set(PanelStyle.Own.FOLLOW);
			}
		}
		menu("glow").set(true);
		menu("hud_glow").set(true);
	}

	@AfterEach
	void putBack() {
		before.forEach(Setting::set);
		before.clear();
	}

	private void remember(Setting<Object> setting) {
		before.putIfAbsent(setting, setting.get());
	}

	@Test
	void plainThemeShowsTheBackingAndHidesTheGlassRows() {
		theme(MenuFeature.HudTheme.PLAIN);
		assertShown(BACKING, true);
		for (String key : GLASS_ROWS) {
			assertShown(key, false);
		}
		assertNull(menu(BACKING).description(), "under the theme Plain the row needs no explanation");
	}

	@Test
	void glassThemeWithoutPlainElementHidesTheBackingAndKeepsItsValue() {
		menu(BACKING).set(PanelStyle.Backing.AUTO);
		for (MenuFeature.HudTheme theme : MenuFeature.HudTheme.values()) {
			if (theme == MenuFeature.HudTheme.PLAIN) {
				continue;
			}
			theme(theme);
			assertShown(BACKING, false);
			for (String key : GLASS_ROWS) {
				assertShown(key, true);
			}
		}
		assertEquals(PanelStyle.Backing.AUTO, menu(BACKING).get(), "the hidden row keeps its value");
		assertEquals(PanelStyle.Backing.AUTO, ModFeatures.MENU.hudPlainBacking());
	}

	@Test
	void glassThemeWithAnElementOwnStylePlainShowsTheBacking() {
		theme(MenuFeature.HudTheme.GLASS);
		for (Feature feature : List.of(ModFeatures.HOTBAR, ModFeatures.INFO_BAR)) {
			setting(feature, "enabled").set(true);
			setting(feature, "panel_style").set(PanelStyle.Own.PLAIN);
			assertTrue(((EditableHud) feature).ownPlain());
			assertShown(BACKING, true);
			assertNotNull(menu(BACKING).description(), "with a glass theme the row says whom it is for");
			for (String key : GLASS_ROWS) {
				assertShown(key, true);
			}
			// an element that is off draws nothing: its Plain Style does not bring the row
			setting(feature, "enabled").set(false);
			assertShown(BACKING, false);
			setting(feature, "enabled").set(true);
			// Glass on its own, or following the theme, is not Plain
			setting(feature, "panel_style").set(PanelStyle.Own.GLASS);
			assertShown(BACKING, false);
			setting(feature, "panel_style").set(PanelStyle.Own.FOLLOW);
			assertShown(BACKING, false);
		}
	}

	@Test
	void rowsFollowTheThemeBackAndForth() {
		theme(MenuFeature.HudTheme.DARK);
		assertShown(BACKING, false);
		theme(MenuFeature.HudTheme.PLAIN);
		assertShown(BACKING, true);
		assertShown("hud_depth", false);
		theme(MenuFeature.HudTheme.GLASS);
		assertShown(BACKING, false);
		assertShown("hud_depth", true);
	}

	@Test
	void everyValueChangeIsCounted() {
		Setting<Object> theme = menu("hud_theme");
		int start = Setting.changes();
		theme.set(MenuFeature.HudTheme.PLAIN);
		assertNotEquals(start, Setting.changes(), "a change through the menu");
		int set = Setting.changes();
		theme.setQuietly(MenuFeature.HudTheme.DARK);
		assertNotEquals(set, Setting.changes(), "a value copied in, as a loaded config does");
		int quiet = Setting.changes();
		theme.reset();
		assertNotEquals(quiet, Setting.changes(), "a reset");
	}

	private static void theme(MenuFeature.HudTheme theme) {
		menu("hud_theme").set(theme);
	}

	/** The row shows, and the search, which offers only searchable rows that show (MacScreen.buildSearch), finds it exactly then. */
	private static void assertShown(String key, boolean shown) {
		Setting<Object> row = menu(key);
		assertEquals(shown, row.isVisible(), key + (shown ? " is hidden" : " shows") + " under " + menu("hud_theme").get());
		assertTrue(row.searchable(), key + " is never offered by the search");
		assertFalse(row.isDisabled(), key + " is grayed out instead of hidden");
	}

	private static Setting<Object> menu(String key) {
		Setting<Object> setting = setting(ModFeatures.MENU, key);
		assertNotNull(setting, "the menu has no " + key);
		return setting;
	}

	@SuppressWarnings("unchecked")
	private static Setting<Object> setting(Feature feature, String key) {
		return (Setting<Object>) feature.settingOf(key);
	}
}
