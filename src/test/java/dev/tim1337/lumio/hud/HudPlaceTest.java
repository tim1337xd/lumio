package dev.tim1337.lumio.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.setting.FloatSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.ui.EditableHud;
import dev.tim1337.lumio.ui.Ui;

import com.google.gson.JsonObject;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.function.Supplier;

/** A panel's size and place are the player's alone: nothing it covers and no screen edge changes them, drawn or saved. */
class HudPlaceTest {
	private static final float EPS = 0.001f;
	private static final int SCREEN_WIDTH = 640;
	private static final int SCREEN_HEIGHT = 360;

	@BeforeAll
	static void start() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	/** A panel of a fixed content size. */
	private static final class Panel extends HudPanelFeature {
		int width = 200;
		int height = 189;

		Panel(String id, Anchor anchor, boolean fromBottom, float x, float y) {
			super(id, "Panel", "", true, anchor, fromBottom, x, y);
		}

		@Override
		protected int panelWidth() {
			return width;
		}

		@Override
		protected int panelHeight() {
			return height;
		}

		@Override
		protected void drawPanel(Ui ui, GuiGraphicsExtractor graphics, Minecraft client) {
		}

		/** The box as it is drawn on a screen: left, top, width and height. */
		float[] box(int screenWidth, int screenHeight) {
			float s = hudScale() * fit(width, height, screenWidth, screenHeight, hudScale());
			return new float[]{placedLeft(width * s, s, screenWidth), placedTop(height * s, screenHeight), width * s, height * s};
		}

		float value(String key) {
			return ((FloatSetting) settingOf(key)).get();
		}
	}

	private static boolean overlap(float[] a, float[] b) {
		return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
	}

	private static Panel withPlaces(String id) {
		Panel panel = new Panel(id, HudPanelFeature.Anchor.LEFT, false, 300, 36);
		panel.defaultPlaceOn(ScreenRoom.MEDIUM, HudPanelFeature.Anchor.RIGHT, true, 8, 60);
		panel.defaultPlaceOn(ScreenRoom.SMALL, HudPanelFeature.Anchor.LEFT, false, 4, 4);
		return panel;
	}

	@Test
	void anUnmovedPanelHasTheDefaultPlaceOfTheScreensSize() {
		Panel panel = withPlaces("place_test_rooms");
		JsonObject before = panel.save();
		panel.onScreen(960, 540);
		assertArrayEquals(new float[]{300, 36, 200, 189}, panel.box(960, 540), EPS);
		panel.onScreen(640, 360);
		assertArrayEquals(new float[]{432, 111, 200, 189}, panel.box(640, 360), EPS);
		panel.onScreen(480, 270);
		assertArrayEquals(new float[]{4, 4, 200, 189}, panel.box(480, 270), EPS);
		// nothing of it is saved: the same config has its usual place on a large screen again
		assertEquals(before, panel.save());
	}

	@Test
	void aMoveGoesOnFromTheSmallScreensPlaceAndStaysOnEveryScreen() {
		Panel panel = withPlaces("place_test_rooms_moved");
		panel.onScreen(640, 360);
		panel.hudMove(0, 0);
		assertEquals(300f, panel.value("x"), EPS);
		panel.hudMove(-5, -7);
		assertArrayEquals(new float[]{427, 104, 200, 189}, panel.box(640, 360), EPS);
		panel.onScreen(480, 270);
		assertArrayEquals(new float[]{267, 14, 200, 189}, panel.box(480, 270), EPS);
		panel.hudResetPosition();
		assertArrayEquals(new float[]{4, 4, 200, 189}, panel.box(480, 270), EPS);
	}

	@Test
	void aPlaceThePlayerChoseIsNeverReplaced() {
		Panel panel = withPlaces("place_test_rooms_chosen");
		panel.onScreen(960, 540);
		panel.hudMove(10, 0);
		panel.onScreen(480, 270);
		assertArrayEquals(new float[]{310, 36, 200, 189}, panel.box(480, 270), EPS);
	}

	private static Panel withSizes(String id) {
		Panel panel = new Panel(id, HudPanelFeature.Anchor.LEFT, false, 300, 36);
		panel.defaultPlaceOn(ScreenRoom.MEDIUM, HudPanelFeature.Anchor.RIGHT, true, 8, 60, 0.8f);
		panel.defaultPlaceOn(ScreenRoom.SMALL, HudPanelFeature.Anchor.LEFT, false, 4, 4, 0.6f);
		return panel;
	}

	@Test
	void anUntouchedPanelHasTheDefaultSizeOfTheScreensSize() {
		Panel panel = withSizes("size_test_rooms");
		JsonObject before = panel.save();
		panel.onScreen(960, 540);
		assertArrayEquals(new float[]{300, 36, 200, 189}, panel.box(960, 540), EPS);
		panel.onScreen(640, 360);
		assertArrayEquals(new float[]{472, 148.8f, 160, 151.2f}, panel.box(640, 360), EPS);
		panel.onScreen(480, 270);
		assertArrayEquals(new float[]{4, 4, 120, 113.4f}, panel.box(480, 270), EPS);
		assertEquals(before, panel.save());
	}

	@Test
	void aResizeGoesOnFromTheSizeSeenAndStaysOnEveryScreen() {
		Panel panel = withSizes("size_test_resized");
		panel.onScreen(480, 270);
		assertEquals(0.6f, panel.hudScale(), EPS);
		panel.hudSetScaleAnchored(panel.hudScale() + 0.05f);
		assertEquals(0.65f, panel.hudScale(), EPS);
		// the place is still nobody's
		assertArrayEquals(new float[]{4, 4, 130, 122.85f}, panel.box(480, 270), EPS);
		panel.onScreen(960, 540);
		assertArrayEquals(new float[]{300, 36, 130, 122.85f}, panel.box(960, 540), EPS);
		panel.hudReset();
		panel.onScreen(480, 270);
		assertEquals(0.6f, panel.hudScale(), EPS);
	}

	@Test
	void theUsualSizeCanBeThePlayersChoiceToo() {
		Panel panel = withSizes("size_test_usual");
		panel.onScreen(480, 270);
		panel.hudSetScaleAnchored(1f);
		assertEquals(1f, panel.hudScale(), EPS);
		// kept through the file
		JsonObject saved = panel.save();
		Panel again = withSizes("size_test_usual");
		again.load(saved);
		again.onScreen(480, 270);
		assertEquals(1f, again.hudScale(), EPS);
		// back to the theme it is nobody's again, also after another change of the look
		((Setting<PanelLook.Mode>) panel.settingOf("look_mode")).set(PanelLook.Mode.THEME);
		assertEquals(0.6f, panel.hudScale(), EPS);
		((Setting<PanelLook.Mode>) panel.settingOf("look_mode")).set(PanelLook.Mode.CUSTOM);
		assertEquals(0.6f, panel.hudScale(), EPS);
	}

	@Test
	void aMoveOfAnUntouchedPanelKeepsTheSizeSeen() {
		Panel panel = withSizes("size_test_moved");
		panel.onScreen(480, 270);
		panel.hudMove(10, 10);
		assertArrayEquals(new float[]{14, 14, 120, 113.4f}, panel.box(480, 270), EPS);
	}

	@Test
	void aSizeForAllPanelsHolds() {
		Panel panel = withSizes("size_test_theme");
		FloatSetting all = (FloatSetting) ModFeatures.MENU.settingOf("hud_size");
		float before = all.get();
		try {
			panel.onScreen(480, 270);
			all.set(0.9f);
			assertEquals(0.9f, panel.hudScale(), EPS);
			// the shipped theme's size, shown as 100 %
			all.set(0.997f);
			assertEquals(0.6f, panel.hudScale(), EPS);
			// saved before there was the word on who set it: the usual size beside another one for all was the player's
			JsonObject old = panel.save();
			old.remove("size_chosen");
			old.addProperty("look_mode", "CUSTOM");
			old.addProperty("scale", 1f);
			all.set(0.8f);
			panel.load(old);
			PanelLook.settleAll();
			assertEquals(1f, panel.hudScale(), EPS);
		} finally {
			all.set(before);
		}
	}

	/** As a preset of the mod sets a panel: its own place, size and look, without a word on who chose the size. */
	private static Panel withPreset(String id) {
		Panel panel = withSizes(id);
		panel.presetPlace(2f, 0f, 18f, 27f, 0.75f);
		JsonObject preset = new JsonObject();
		preset.addProperty("look_mode", "CUSTOM");
		preset.addProperty("anchor_x", 2);
		preset.addProperty("anchor_y", 0);
		preset.addProperty("x", 18);
		preset.addProperty("y", 27);
		preset.addProperty("scale", 0.75);
		panel.load(preset);
		PanelLook.settleAll();
		return panel;
	}

	@Test
	void aPresetsPlaceCountsAsUntouched() {
		Panel panel = withPreset("preset_test_rooms");
		panel.onScreen(960, 540);
		assertArrayEquals(new float[]{792, 27, 150, 141.75f}, panel.box(960, 540), EPS);
		panel.onScreen(640, 360);
		assertArrayEquals(new float[]{472, 148.8f, 160, 151.2f}, panel.box(640, 360), EPS);
		panel.onScreen(480, 270);
		assertArrayEquals(new float[]{4, 4, 120, 113.4f}, panel.box(480, 270), EPS);
	}

	@Test
	void aPanelMovedAfterThePresetKeepsThePlayersPlace() {
		Panel panel = withPreset("preset_test_moved");
		panel.onScreen(960, 540);
		panel.hudMove(-10, 5);
		// the place is the player's, the size still nobody's
		panel.onScreen(480, 270);
		assertArrayEquals(new float[]{332, 32, 120, 113.4f}, panel.box(480, 270), EPS);
		// moved in a version that did not save who set the size: all as it was
		JsonObject old = panel.save();
		old.remove("size_chosen");
		panel.load(old);
		PanelLook.settleAll();
		assertArrayEquals(new float[]{302, 32, 150, 141.75f}, panel.box(480, 270), EPS);
		// moved on the small screen: from the place and the size seen there
		Panel small = withPreset("preset_test_moved_small");
		small.onScreen(480, 270);
		small.hudMove(3, 3);
		assertArrayEquals(new float[]{7, 7, 120, 113.4f}, small.box(480, 270), EPS);
	}

	@Test
	void resettingThePositionNeverSetsASize() {
		Panel panel = withPreset("preset_test_reset");
		// last drawn on a small screen, reset on a large one before it is drawn there
		panel.onScreen(480, 270);
		panel.hudResetPosition();
		assertEquals(0.6f, panel.hudScale(), EPS);
		panel.onScreen(960, 540);
		assertEquals(0.75f, panel.hudScale(), EPS);
	}

	@Test
	void aSizeSetAfterThePresetHoldsAndLeavesThePlaceUntouched() {
		Panel panel = withPreset("preset_test_resized");
		panel.onScreen(480, 270);
		panel.hudSetScaleAnchored(0.8f);
		assertArrayEquals(new float[]{4, 4, 160, 151.2f}, panel.box(480, 270), EPS);
		// the preset's own size, set by the player
		panel.hudSetScaleAnchored(0.75f);
		assertEquals(0.75f, panel.hudScale(), EPS);
		// the preset picked again
		Panel again = withPreset("preset_test_again");
		again.hudSetScaleAnchored(0.8f);
		JsonObject preset = new JsonObject();
		preset.addProperty("look_mode", "CUSTOM");
		preset.addProperty("scale", 0.75);
		again.load(preset);
		PanelLook.settleAll();
		again.onScreen(480, 270);
		assertEquals(0.6f, again.hudScale(), EPS);
	}

	@Test
	void theRoomOfCommonScreens() {
		assertEquals(ScreenRoom.LARGE, ScreenRoom.of(960, 540));
		assertEquals(ScreenRoom.LARGE, ScreenRoom.of(853, 480));
		assertEquals(ScreenRoom.MEDIUM, ScreenRoom.of(640, 360));
		assertEquals(ScreenRoom.MEDIUM, ScreenRoom.of(683, 384));
		assertEquals(ScreenRoom.SMALL, ScreenRoom.of(480, 270));
		assertEquals(ScreenRoom.SMALL, ScreenRoom.of(427, 240));
	}

	@Test
	void twoOverlappingPanelsKeepTheirSizeAndPlace() {
		Panel first = new Panel("place_test_first", HudPanelFeature.Anchor.LEFT, false, 10, 20);
		float[] alone = first.box(SCREEN_WIDTH, SCREEN_HEIGHT);
		Panel second = new Panel("place_test_second", HudPanelFeature.Anchor.LEFT, false, 60, 40);
		second.hudSetScaleAnchored(1.4f);
		JsonObject before = second.save();
		float[] a = first.box(SCREEN_WIDTH, SCREEN_HEIGHT);
		float[] b = second.box(SCREEN_WIDTH, SCREEN_HEIGHT);
		assertTrue(overlap(a, b));
		assertArrayEquals(alone, a, EPS);
		assertArrayEquals(new float[]{10, 20, 200, 189}, a, EPS);
		// taller than half the screen, over another panel: as the player set it
		assertArrayEquals(new float[]{60, 40, 280, 264.6f}, b, EPS);
		assertEquals(before, second.save(), "nothing is written");
	}

	@Test
	void aPanelPastTheScreensEdgeKeepsItsSizeAndPlace() {
		Panel panel = new Panel("place_test_outside", HudPanelFeature.Anchor.LEFT, false, 600, 300);
		JsonObject before = panel.save();
		assertArrayEquals(new float[]{600, 300, 200, 189}, panel.box(SCREEN_WIDTH, SCREEN_HEIGHT), EPS);
		// a screen it is off altogether
		assertArrayEquals(new float[]{600, 300, 200, 189}, panel.box(480, 270), EPS);
		assertEquals(before, panel.save());
		Panel above = new Panel("place_test_above", HudPanelFeature.Anchor.RIGHT, true, -50, 250);
		assertArrayEquals(new float[]{640 + 50 - 200, 360 - 250 - 189, 200, 189}, above.box(SCREEN_WIDTH, SCREEN_HEIGHT), EPS);
	}

	@Test
	void aPanelKeepsItsDistanceFromItsAnchorAndGrowsAwayFromIt() {
		Panel panel = new Panel("place_test_anchor", HudPanelFeature.Anchor.RIGHT, true, 8, 12);
		for (int[] screen : new int[][]{{640, 360}, {960, 540}, {100, 100}}) {
			for (int height : new int[]{40, 189, 600}) {
				panel.height = height;
				float[] box = panel.box(screen[0], screen[1]);
				assertEquals(screen[0] - 8, box[0] + box[2], EPS);
				assertEquals(screen[1] - 12, box[1] + box[3], EPS);
				assertEquals(height, box[3], EPS);
			}
		}
	}

	@Test
	void resettingThePositionBringsItBackAndKeepsTheSize() {
		Panel panel = new Panel("place_test_reset", HudPanelFeature.Anchor.RIGHT, true, 8, 12);
		panel.hudSetScaleAnchored(1.2f);
		panel.hudMove(3000, -3000);
		panel.hudResetPosition();
		assertEquals(8f, panel.value("x"), EPS);
		assertEquals(12f, panel.value("y"), EPS);
		assertEquals(1.2f, panel.hudScale(), EPS);
	}

	@Test
	void everyElementsPositionCanBeResetWithoutSeeingIt() {
		for (EditableHud element : ModFeatures.editableHuds()) {
			float size = element.hudScale();
			element.hudResetPosition();
			assertEquals(size, element.hudScale(), EPS, element.hudName());
		}
	}

	/** "Reset place" on a screen where the panel has a place and size of its own: exactly what it had there before it was moved, saved values too. */
	@Test
	void resettingThePlaceOnASmallScreenBringsBackItsPlaceAndSizeThere() {
		for (int[] screen : new int[][]{{960, 540}, {640, 360}, {480, 270}}) {
			Panel panel = withSizes("place_test_reset_" + screen[0]);
			panel.onScreen(screen[0], screen[1]);
			float[] untouched = panel.box(screen[0], screen[1]);
			JsonObject saved = panel.save();
			// dragged and dropped, as in the HUD editor
			panel.hudDragStart();
			panel.hudMove(37, 21);
			panel.hudDragEnd();
			panel.hudAnchorNearest();
			assertFalse(saved.equals(panel.save()), "moved");
			panel.hudResetPosition();
			assertArrayEquals(untouched, panel.box(screen[0], screen[1]), EPS);
			assertEquals(saved, panel.save());
			// and on the other screens it has their own places again
			panel.onScreen(480, 270);
			assertEquals(0.6f, panel.hudScale(), EPS);
			panel.onScreen(960, 540);
			assertEquals(1f, panel.hudScale(), EPS);
		}
	}

	/** Places are reset in the HUD editor only, and the first row of the Look sheet goes back to the theme: the sheet has no row for either. */
	@Test
	void aPanelsLookSheetHasNoReset() {
		for (EditableHud element : ModFeatures.editableHuds()) {
			Feature feature = element.hudFeature();
			if (!(feature instanceof HudPanelFeature) && feature != ModFeatures.INFO_BAR && feature != ModFeatures.STATUS) {
				continue;
			}
			Feature sheet = feature.viewOf(feature.settingOf(feature == ModFeatures.STATUS ? "panel_theme" : "scale"));
			assertNotNull(sheet, element.hudName());
			assertEquals("look_mode", sheet.settings().getFirst().key(), element.hudName());
			for (Setting<?> setting : sheet.settings()) {
				assertFalse(setting.key().equals("reset_position") || setting.key().equals("look_back"), element.hudName() + ": " + setting.key());
			}
			assertNotNull(feature.settingOf("look_row"), element.hudName() + " has no row that opens the sheet");
		}
	}

	/** The notices' place goes back in their own editor. */
	@Test
	void theNoticesPlaceGoesBack() {
		ModFeatures.NOTIFICATIONS.place(200f, 90f);
		assertFalse(ModFeatures.NOTIFICATIONS.atDefaultPlace());
		ModFeatures.NOTIFICATIONS.resetPlace();
		assertTrue(ModFeatures.NOTIFICATIONS.atDefaultPlace());
	}
}
