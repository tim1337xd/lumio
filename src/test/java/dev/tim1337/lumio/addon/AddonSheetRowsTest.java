package dev.tim1337.lumio.addon;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.draw.Canvas;
import dev.tim1337.lumio.api.feature.AddonFeature;
import dev.tim1337.lumio.api.feature.AddonPage;
import dev.tim1337.lumio.api.feature.AddonPanel;
import dev.tim1337.lumio.api.feature.KeyPlace;
import dev.tim1337.lumio.api.setting.Action;
import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.setting.ActionRowSetting;
import dev.tim1337.lumio.config.setting.KeySetting;
import dev.tim1337.lumio.config.setting.Setting;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What an add-on says about its sheets and rows: a button that carries its key, groups that never turn into tabs, and where a panel's Look row stands. */
class AddonSheetRowsTest {
	private static final String ROWS = "Rows";

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	/** The test's key must not stay in the list of the mod's keys, which other tests go through. */
	@AfterAll
	static void forgetTheKey() throws ReflectiveOperationException {
		Field all = KeySetting.class.getDeclaredField("ALL");
		all.setAccessible(true);
		((List<?>) all.get(null)).removeIf(key -> ((KeySetting) key).key().startsWith("key.test."));
	}

	private static final class Sections extends AddonFeature {
		final Action open = settings().action("open", Component.literal("Overview"), Component.literal("Open"), false, () -> {
		});

		Sections() {
			super("test_sections", "Sections", "A feature of a test add-on.", false);
		}
	}

	private static final class Panel extends AddonPanel {
		Panel(String id, String lookGroup) {
			super(id, "Panel", "A panel of a test add-on.", false, Anchor.LEFT, false, 0f, 0f);
			add(settings().toggle("icon", Component.literal("Icon"), true), ROWS);
			if (lookGroup != null) {
				lookIn(lookGroup);
			}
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

	private static String groupOfLook(Panel panel) {
		Feature own = Adapters.featureOf(panel);
		Setting<?> look = own.shownSettings().getLast();
		assertSame(own.settingOf("look_row"), look, "the Look row comes last");
		return own.sectionOf(look);
	}

	@Test
	void theLookRowStandsInTheGroupThePanelNames() {
		assertEquals("Look", groupOfLook(new Panel("test_panel_usual", null)));
		Panel rows = new Panel("test_panel_rows", ROWS);
		assertEquals(ROWS, groupOfLook(rows));
		assertTrue(((ActionRowSetting) Adapters.featureOf(rows).settingOf("look_row")).isPlain(), "a row on the group's card, no card of its own");
	}

	@Test
	void aFeaturesGroupsStandUnderEachOther() {
		assertFalse(Adapters.featureOf(new Sections()).alwaysTabbed());
		assertFalse(Adapters.featureOf(new Panel("test_panel_tabs", null)).alwaysTabbed());
	}

	@Test
	void aPagesButtonCarriesItsKey() {
		Sections sections = new Sections();
		AddonPage page = AddonPage.create("test_page", "Test page", "", 0, "star").category("Hunt", sections)
			.page("Hunt", "", 0, "star", null).pageLead("Hunt", "Hunt", sections.open);
		Feature hunt = (Feature) page.subPages().getFirst();
		Setting<?> row = hunt.settings().getFirst();
		assertEquals(null, KeySetting.in(row), "no key yet");

		// the key is registered after the page was made, and has no default
		KeyMapping mapping = new KeyMapping("key.test.overview", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC);
		sections.open.key(mapping, KeyPlace.WORLD);
		KeySetting key = KeySetting.in(row);
		assertNotNull(key);
		assertSame(mapping, key.mapping());
		assertTrue(KeySetting.all().contains(key), "listed with the other keys and checked against them");
		assertEquals("Hunt", key.owner());
		assertTrue(mapping.isUnbound());
		assertEquals(null, row.save(), "the key stays in the game's options");

		mapping.setKey(InputConstants.getKey("key.keyboard.o"));
		row.reset();
		assertFalse(mapping.isUnbound(), "what the player set stays");
	}
}
