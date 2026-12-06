package dev.tim1337.lumio.ui;

import dev.tim1337.lumio.config.Feature;
import dev.tim1337.lumio.config.setting.BooleanSetting;
import dev.tim1337.lumio.config.setting.MultiSelectSetting;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.config.setting.TickTableSetting;
import dev.tim1337.lumio.ui.controls.TickTableControl;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A table of ticks (2026-12-04): its columns are settings of their own without rows, found by their names, and it works with the keyboard. */
class TickTableTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static MultiSelectSetting column(String key, String name, boolean on, String... things) {
		List<BooleanSetting> options = new ArrayList<>();
		for (String thing : things) {
			options.add(new BooleanSetting(key + "_" + thing.toLowerCase(), Component.literal(thing), on, BooleanSetting.Style.CHECKBOX));
		}
		return new MultiSelectSetting(key, Component.literal(name), options);
	}

	private static final class Page extends Feature {
		private final MultiSelectSetting first = column("first", "Show shared", true, "One", "Two", "Three", "Four");
		private final MultiSelectSetting second = column("second", "Share mine", false, "One", "Two", "Three", "Four");
		private final TickTableSetting table = new TickTableSetting("table", Component.literal("Tick what you want"), new int[] {0xFF0000}, List.of(first, second));

		private Page() {
			super("tick_table_test", "Ticks", "", true);
			add(first, "Sharing");
			add(second, "Sharing");
			add(table, "Sharing");
		}
	}

	@Test
	void aColumnTicksOrClearsWholeAndTellsHowMany() {
		TickTableSetting table = new Page().table;
		assertEquals("all", table.summary(0));
		assertEquals("off", table.summary(1));
		table.cell(0, 1).set(false);
		assertEquals("3 of 4", table.summary(0));
		assertTrue(table.switchColumn(0), "a column with gaps is ticked first");
		assertEquals("all", table.summary(0));
		assertFalse(table.switchColumn(0));
		assertEquals("off", table.summary(0));
		assertEquals("off", table.summary(1), "the other column stays");
	}

	@Test
	void onlyTheTableHasARowAndItShowsItsColumns() {
		Page page = new Page();
		assertEquals(List.of("table"), SheetRows.of(page, false).stream().map(entry -> entry.setting().key()).toList());
		assertTrue(SheetRows.shows(page.table, page.first) && SheetRows.shows(page.table, page.second));
		assertEquals("[first, second]", page.save().keySet().stream().filter(key -> !key.equals("enabled")).toList().toString(), "each is saved itself");
	}

	@Test
	void theSearchFindsEachColumnByItsName() {
		Page page = new Page();
		for (Setting<?> column : List.of(page.first, page.second)) {
			List<SettingsSearch.Hit> hits = SettingsSearch.find(SettingsSearch.words(column.labelText()), List.of(page), feature -> true, setting -> true);
			assertEquals(List.of(column), hits.stream().map(SettingsSearch.Hit::setting).toList(), column.labelText());
			assertTrue(hits.getFirst().path().endsWith("Sharing"), hits.getFirst().path());
		}
		assertEquals(List.of(), SettingsSearch.find(SettingsSearch.words("tick what"), List.of(page), feature -> true, setting -> true));
	}

	@Test
	void theKeyboardMovesAndTicks() {
		TickTableSetting table = new Page().table;
		int[] changes = {0};
		TickTableControl control = new TickTableControl(table, () -> changes[0]++, on -> {
		});
		assertFalse(control.keyPressed(InputConstants.KEY_SPACE, 0), "not before Tab");
		assertTrue(control.tabStop());
		control.takeKeys();
		assertTrue(control.wantsKeyboard() && !control.takesText());
		control.keyPressed(InputConstants.KEY_DOWN, 0);
		control.keyPressed(InputConstants.KEY_RIGHT, 0);
		control.keyPressed(InputConstants.KEY_RIGHT, 0);
		control.keyPressed(InputConstants.KEY_SPACE, 0);
		assertTrue(table.cell(1, 1).get());
		assertEquals("1 of 4", table.summary(1));
		for (int i = 0; i < 5; i++) {
			control.keyPressed(InputConstants.KEY_UP, 0);
		}
		control.keyPressed(InputConstants.KEY_RETURN, 0);
		assertEquals("all", table.summary(1), "on a column's name the whole column");
		assertEquals(2, changes[0]);
		assertTrue(control.keyPressed(InputConstants.KEY_ESCAPE, 0));
		assertFalse(control.wantsKeyboard(), "Escape leaves the table first");
	}

	@Test
	void theColumnsNeedTheSameRows() {
		List<MultiSelectSetting> uneven = List.of(column("a", "A", true, "One"), column("b", "B", true, "One", "Two"));
		assertThrows(IllegalArgumentException.class, () -> new TickTableSetting("table", Component.literal(""), new int[0], uneven));
	}
}
