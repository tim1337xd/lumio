package dev.tim1337.lumio.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.experimental.ui.ResetNumbers;
import dev.tim1337.lumio.config.SettingsView;
import dev.tim1337.lumio.config.setting.Setting;
import dev.tim1337.lumio.ui.Control;
import dev.tim1337.lumio.ui.controls.ButtonControl;
import dev.tim1337.lumio.ui.controls.ResetLineControl;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** The window "Reset numbers": its lines as registered, each button clears its own number on the second click only, and it is offered only with lines. */
class ResetNumbersPageTest {
	private final List<String> cleared = new ArrayList<>();

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		ModFeatures.createAll();
	}

	@BeforeEach
	@AfterEach
	void noLines() throws ReflectiveOperationException {
		for (String list : new String[] {"TRACKERS", "SAVED", "RESET_ALL"}) {
			Field field = ResetNumbers.class.getDeclaredField(list);
			field.setAccessible(true);
			((List<?>) field.get(null)).clear();
		}
	}

	private ResetNumbers.Number number(String name) {
		return new ResetNumbers.Number(() -> "12.4M", () -> cleared.add(name));
	}

	private void register() {
		ResetNumbers.add(new ResetNumbers.Tracker("Mining", null, number("mining session"), number("mining today"), number("mining all time")));
		ResetNumbers.add(new ResetNumbers.Tracker("Slayers", () -> "Voidgloom", number("slayer session"), number("slayer today"), number("slayer all time")));
		ResetNumbers.add(new ResetNumbers.Saved("Saved terrain", null, "Delete", () -> cleared.add("terrain")));
	}

	@Test
	void itIsOfferedOnlyWhileALineIsRegistered() {
		Setting<?> row = ModFeatures.MENU.settingOf("reset_numbers");
		assertEquals("About · Help", ModFeatures.MENU.sectionOf(row));
		assertFalse(row.isVisible());
		register();
		assertTrue(row.isVisible());
		assertNull(row.save(), "it saves nothing");
	}

	@Test
	void itHasTheLinesInTheirOrder() {
		register();
		SettingsView view = ResetNumbersPage.view();
		assertSame(view, ResetNumbersPage.view(), "made once");
		assertEquals(List.of("", "Mining", "Slayers", "Saved terrain", "Click a number to set it to zero. It asks once more."),
			view.settings().stream().map(Setting::labelText).toList());
		assertEquals(List.of("Trackers", "Trackers", "Trackers", "Saved", " "), view.settings().stream().map(view::sectionOf).toList());
		assertEquals("Voidgloom", view.settings().get(2).description());
		for (Setting<?> setting : view.settings()) {
			assertNull(setting.save(), setting.key());
		}
		ResetNumbers.add(new ResetNumbers.Saved("Another", null, "Reset", () -> { }));
		assertNotSame(view, ResetNumbersPage.view(), "made again with a line more");
	}

	@Test
	void eachButtonClearsItsOwnNumberOnTheSecondClick() throws ReflectiveOperationException {
		register();
		List<Setting<?>> rows = ResetNumbersPage.view().settings();
		String[][] names = {{"mining session", "mining today", "mining all time"}, {"slayer session", "slayer today", "slayer all time"}};
		for (int line = 0; line < names.length; line++) {
			Control control = rows.get(line + 1).createControl(() -> { });
			Field buttons = ResetLineControl.class.getDeclaredField("buttons");
			buttons.setAccessible(true);
			ButtonControl[] columns = (ButtonControl[]) buttons.get(control);
			for (int column = 0; column < columns.length; column++) {
				cleared.clear();
				release(columns[column]);
				assertEquals(List.of(), cleared, "the first click only asks");
				release(columns[column]);
				assertEquals(List.of(names[line][column]), cleared);
			}
		}
		cleared.clear();
		Control saved = rows.get(3).createControl(() -> { });
		release(saved);
		assertEquals(List.of(), cleared);
		release(saved);
		assertEquals(List.of("terrain"), cleared);
	}

	@Test
	void theSearchFindsItByItsLinesAndTheOldNames() {
		register();
		String words = (ResetNumbersPage.searchWords() + " ").toLowerCase(java.util.Locale.ROOT);
		for (String word : "reset session today all time start over delete saved terrain mining slayers".split(" ")) {
			assertTrue(words.contains(word + " "), word);
		}
		assertEquals(ResetNumbersPage.searchWords(), ModFeatures.MENU.settingOf("reset_numbers").searchWords());
		Setting<?> link = ResetNumbersPage.link("Counted numbers");
		assertEquals(ResetNumbers.LINK_KEY, link.key());
		assertEquals(ResetNumbers.TITLE, link.labelText(), "a result is named after where it leads");
	}

	@Test
	void resetAllStandsAtTheEndAndNamesWhatGoesBeforeItClears() throws ReflectiveOperationException {
		register();
		ResetNumbers.add(new ResetNumbers.ResetAll("Reset all", () -> "All time of every tracker", "Reset all", "Clear all of it?", () -> cleared.add("all")));
		SettingsView view = ResetNumbersPage.view();
		Setting<?> last = view.settings().getLast();
		assertSame(last, ResetNumbersPage.resetAllRow());
		assertEquals("Reset all", last.labelText());
		assertEquals("All time of every tracker", last.description());
		assertEquals(List.of("", "Mining", "Slayers", "Saved terrain", "Click a number to set it to zero. It asks once more.", "Reset all"),
			view.settings().stream().map(Setting::labelText).toList(), "the lines before it stay as they are");
		Control control = last.createControl(() -> { });
		Field question = ButtonControl.class.getDeclaredField("question");
		question.setAccessible(true);
		assertEquals("Clear all of it?", question.get(control), "after the first click it names what goes");
		release(control);
		assertEquals(List.of(), cleared, "the first click only asks");
		release(control);
		assertEquals(List.of("all"), cleared, "the second click clears");
		cleared.clear();
		release(control);
		Field armedAt = ButtonControl.class.getDeclaredField("armedAt");
		armedAt.setAccessible(true);
		armedAt.setLong(control, armedAt.getLong(control) - 5_000L);
		release(control);
		assertEquals(List.of(), cleared, "a second click after a few seconds asks again");
	}

	@Test
	void itHasNoSettingsFooter() {
		// the footer's "Reset" would reset the window's settings, and it has none: a second Reset beside the number resets only misleads
		assertFalse(ResetNumbersPage.view().hasFooter(), "no \"All at their defaults\" and no second Reset");
		SettingsView other = new SettingsView("other", "Other", "", "list", 0, List.of());
		assertTrue(other.hasFooter(), "other settings windows keep theirs");
	}

	/** The end of a click on a button; its start plays a sound, which needs the game. */
	private static void release(Control control) throws ReflectiveOperationException {
		Field pressed = ButtonControl.class.getDeclaredField("pressed");
		pressed.setAccessible(true);
		pressed.setBoolean(control, true);
		for (String size : new String[] {"width", "height"}) {
			Field field = Control.class.getDeclaredField(size);
			field.setAccessible(true);
			field.setInt(control, 20);
		}
		control.mouseReleased(10, 10);
	}
}
