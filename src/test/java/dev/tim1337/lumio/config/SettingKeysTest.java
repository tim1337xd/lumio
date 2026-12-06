package dev.tim1337.lumio.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.tim1337.lumio.ModFeatures;

import com.google.gson.JsonElement;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * No setting gets lost: every saved key of the list taken before the settings were tidied up is still there, or is named here with where its value went. The list itself never changes;
 * {@code ./gradlew test -PupdateSettingKeys} only writes it when it does not exist yet.
 */
class SettingKeysTest {
	private static final Path BASELINE = Path.of("src/test/resources/settings-keys.txt");
	/** What left, on purpose, and where its value went. */
	private static final Map<String, String> GONE = new TreeMap<>(Map.ofEntries(Map.entry("walk_effects.glow", "removed: always on, the effect is light"),
		Map.entry("cinematic_camera.vignette", "removed with the vignette itself"),
		Map.entry("tab_list_hud.steady_size", "removed: always on"),
		Map.entry("tab_list_hud.shrink_after", "removed: always 10 s"),
		Map.entry("menus.song_cover", "removed: always on, the card has its own switch"),
		Map.entry("music.adlib_brackets", "removed: always on"),
		Map.entry("chat.links", "removed: always on, the game still asks"),
		Map.entry("chat.search", "removed: always on"),
		Map.entry("item_tooltips.scroll", "removed: a long tooltip can always be scrolled"), Map.entry("sky.molten_custom", "moved: the picker molten_color holds it"), Map.entry("menus.menu_lyrics", "removed: the main menu shows no lyrics any more"), Map.entry("ambience.distance", "removed: left over from before the rework"), Map.entry("ambience.ember_amount", "removed: left over from before the rework"), Map.entry("ambience.ember_color", "removed: left over from before the rework"), Map.entry("ambience.fog", "removed: left over from before the rework"), Map.entry("ambience.indoors", "removed: left over from before the rework"), Map.entry("ambience.snow_color", "removed: left over from before the rework"), Map.entry("ambience.wind", "removed: left over from before the rework"), Map.entry("ambience.wind_streak_amount", "removed: left over from before the rework"), Map.entry("ambience.wind_streaks", "removed: left over from before the rework"), Map.entry("ambience.wind_where", "removed: left over from before the rework"), Map.entry("arrow_trails.star_color", "removed: left over from before the rework"), Map.entry("arrow_trails.star_count", "removed: left over from before the rework"), Map.entry("held_item_outline.body_light", "removed: left over from before the rework"), Map.entry("held_item_outline.glow_smoothness", "removed: left over from before the rework"), Map.entry("held_item_outline.show_in", "removed: left over from before the rework"), Map.entry("held_item_transform.affects", "removed: left over from before the rework"), Map.entry("held_item_transform.cooldown_dip", "removed: left over from before the rework"), Map.entry("held_item_transform.hand_size", "removed: left over from before the rework"), Map.entry("held_item_transform.hand_x", "removed: left over from before the rework"), Map.entry("held_item_transform.hand_y", "removed: left over from before the rework"), Map.entry("held_item_transform.hand_z", "removed: left over from before the rework"), Map.entry("held_item_transform.z", "removed: left over from before the rework"), Map.entry("sky.also_show", "removed: left over from before the rework"), Map.entry("sky.animation_speed", "removed: left over from before the rework"), Map.entry("sky.color", "removed: left over from before the rework"), Map.entry("sky.cycle_source", "removed: left over from before the rework"), Map.entry("sky.lightning", "removed: left over from before the rework"), Map.entry("sky.lightning_all", "removed: left over from before the rework"), Map.entry("sky.lightning_bolts", "removed: left over from before the rework"), Map.entry("sky.lightning_branches", "removed: left over from before the rework"), Map.entry("sky.lightning_brightness", "removed: left over from before the rework"), Map.entry("sky.lightning_color", "removed: left over from before the rework"), Map.entry("sky.mode", "removed: left over from before the rework"), Map.entry("sky.nether_sky", "removed: left over from before the rework"), Map.entry("sky.sync_music", "removed: left over from before the rework"), Map.entry("sky.sync_strength", "removed: left over from before the rework"), Map.entry("sky.palette", "moved: the aurora's own colors"), Map.entry("sky.storm_color", "moved: the clouds' own colors"), Map.entry("held_item_outline.flame_speed", "removed: the flames use the shared color, strength and width"), Map.entry("held_item_outline.flame_turbulence", "removed: the flames use the shared color, strength and width"), Map.entry("held_item_outline.embers", "removed: the flames use the shared color, strength and width"), Map.entry("held_item_outline.wrap_flames", "removed: the flames use the shared color, strength and width"), Map.entry("held_item_outline.flame_layers", "removed: the flames use the shared color, strength and width"), Map.entry("held_item_outline.advanced_flames", "removed: the flames use the shared color, strength and width"), Map.entry("held_item_outline.flame_origin", "removed: the flames use the shared color, strength and width"), Map.entry("held_item_outline.flame_height", "removed: the flames use the shared color, strength and width"), Map.entry("sky.theme", "moved: the styles, and the painted sky under Advanced"), Map.entry("sky.volumetric_clouds", "removed: all clouds are volumetric"), Map.entry("ambience.petal_color", "removed with the petals"), Map.entry("held_item_outline.preview", "removed: the page shows the look live in the world"), Map.entry("arrow_trails.shots", "moved: its switches are rows of their own"), Map.entry("arrow_trails.fire_color", "the page has one color"), Map.entry("arrow_trails.lightning_color", "the page has one color"), Map.entry("arrow_trails.electric_color", "the page has one color"), Map.entry("swing_trail.enabled", "moved: arrow_trails.on_swings"), Map.entry("swing_trail.look", "moved: arrow_trails.swing_style"), Map.entry("swing_trail.color", "moved: arrow_trails.swing_color"), Map.entry("swing_trail.ghosts", "moved: arrow_trails.swing_count"), Map.entry("swing_trail.width", "moved: arrow_trails.swing_width"), Map.entry("swing_trail.after", "moved: arrow_trails.fade_time"), Map.entry("held_item_transform.hand_preview", "a preview box, which held no value: the changes show on the real item"), Map.entry("menus.world_panel", "nothing read it: removed by name"), Map.entry(		"menu.menu_side_x", "the side menu is gone: the window has one place and one size"), Map.entry("menu.check_updates", "removed: the update check always runs once per game start; downloads still only on Update"), Map.entry("music.line_synced", "removed: lines without word timings always get estimated ones, in the world, the HUD and the info bar"), Map.entry("menu.include_betas", "removed: pre-releases are offered only to a pre-release, as the update rules ask"), Map.entry("menu.menu_side_y", "the side menu is gone: the window has one place and one size"), Map.entry("menu.menu_side_scale", "the side menu is gone: the window has one place and one size"), Map.entry("debug_log.record_profile", "moved out to a debug tool: records profiles"), Map.entry("debug_log.log_colored", "moved out to a debug tool: logs the Colored colors"), Map.entry("music.world_cutout_emphasis", "removed: the emphasis follows the lyrics (key word line-synced, the sung word word-synced)"), Map.entry("music.world_cutout_palette", "removed: Colorful is the one color mode"), Map.entry("music.world_cutout_tilt", "removed: the lyrics in the world are straight and level"), Map.entry("music.world_size", "replaced by world_lyric_size: Small, Normal or Large on the screen"), Map.entry("sky.island_skies", "removed with Island skies"), Map.entry("music.world_place", "replaced by world_placement: Auto, Around or Sky (a saved Manual loads as the place it had)"), Map.entry("music.world_reach", "removed: the view decides where a block stands"), Map.entry("music.world_distance", "removed: the view decides how far away a block stands"), Map.entry("music.world_effect", "removed: the soft glow is the one glow"), Map.entry("action_bar_hud.background", "moved: panel_style, the Background switch's off became Plain"), Map.entry("armor_hud.background", "moved: panel_style, the Background switch's off became Plain"), Map.entry("boss_bars.background", "moved: panel_style, the Background switch's off became Plain"), Map.entry("hotbar.background", "moved: panel_style, the Background switch's off became Plain"), Map.entry("info_bar.background", "moved: panel_style, the Background switch's off became Plain"), Map.entry("inventory_hud.background", "moved: panel_style, the Background switch's off became Plain"), Map.entry("scoreboard_hud.background", "moved: panel_style, the Background switch's off became Plain"), Map.entry("tab_list_hud.background", "moved: panel_style, the Background switch's off became Plain")));

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	/** @return every key the settings file can hold, as feature.key, with the sub-keys of settings saved as a group */
	static TreeSet<String> keysNow() {
		TreeSet<String> keys = new TreeSet<>();
		for (Feature feature : FeatureManager.features()) {
			for (Map.Entry<String, JsonElement> entry : feature.save().entrySet()) {
				String key = feature.id() + "." + entry.getKey();
				keys.add(key);
			}
		}
		return keys;
	}

	@Test
	void everyKeyOfTheListIsStillThereOrNamedAsGone() throws IOException {
		TreeSet<String> now = keysNow();
		if (Boolean.getBoolean("lumio.updateSettingKeys") && !Files.exists(BASELINE)) {
			Files.createDirectories(BASELINE.getParent());
			Files.write(BASELINE, now, StandardCharsets.UTF_8);
		}
		List<String> lost = new ArrayList<>();
		for (String key : Files.readAllLines(BASELINE, StandardCharsets.UTF_8)) {
			if (!now.contains(key) && !GONE.containsKey(key)) {
				lost.add(key);
			}
		}
		assertEquals(List.of(), lost, "settings lost without a word");
	}

	@Test
	void whatIsNamedAsGoneIsReallyGone() {
		TreeSet<String> now = keysNow();
		for (String key : GONE.keySet()) {
			assertEquals(false, now.contains(key), key);
		}
	}
}
