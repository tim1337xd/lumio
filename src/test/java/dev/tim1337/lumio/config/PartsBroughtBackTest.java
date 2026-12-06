package dev.tim1337.lumio.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * A feature made of parts, switched off as a whole and on again, has exactly the parts on that were on before: also after a restart, in a shared config and
 * through every way to switch it. A part switched by itself ends that, and where nothing is remembered all parts come on.
 */
class PartsBroughtBackTest {
	private static final String PART = "parts_test_";

	private static final class Part extends Feature {
		Part(String name) {
			super(PART + name, name, "", false);
		}
	}

	private static final class Whole extends Feature {
		final List<Part> parts = List.of(new Part("a"), new Part("b"), new Part("c"));

		Whole() {
			super("parts_test", "Whole", "", true, false);
			parts.forEach(this::addChild);
		}

		/** Switches each part by itself, as the player does on the sheet: "a-c" has the first and the last on. */
		void byHand(String wanted) {
			for (int i = 0; i < parts.size(); i++) {
				parts.get(i).setEnabled(wanted.charAt(i) != '-');
			}
		}

		String now() {
			StringBuilder now = new StringBuilder();
			parts.forEach(part -> now.append(part.isEnabled() ? part.nameText() : "-"));
			return now.toString();
		}
	}

	private static Whole whole;

	@BeforeAll
	static void register() {
		whole = new Whole();
		// as the corpses: some parts are read before the feature they belong to, some after it
		FeatureManager.register(whole.parts.get(0));
		FeatureManager.register(whole);
		FeatureManager.register(whole.parts.get(1));
		FeatureManager.register(whole.parts.get(2));
	}

	@AfterAll
	static void forget() {
		FeatureManager.features().removeAll(whole.parts);
		FeatureManager.features().remove(whole);
	}

	@BeforeEach
	void nothingRemembered() {
		whole.byHand("abc");
		whole.byHand("---");
	}

	@Test
	void everyCombinationComesBack() {
		for (String on : List.of("a--", "-b-", "--c", "ab-", "a-c", "-bc", "abc")) {
			whole.byHand(on);
			assertFalse(whole.toggle());
			assertEquals("---", whole.now());
			assertTrue(whole.toggle());
			assertEquals(on, whole.now(), "by its switch");
			whole.setEnabled(false);
			whole.setEnabled(true);
			assertEquals(on, whole.now(), "by code");
		}
	}

	@Test
	void allPartsComeOnWhereNothingIsRemembered() {
		whole.toggle();
		assertEquals("abc", whole.now(), "every part was switched off by hand");
		Whole fresh = new Whole();
		fresh.setEnabled(true);
		assertEquals("abc", fresh.now(), "a fresh config");
	}

	@Test
	void switchingToWhatItIsChangesNothing() {
		whole.byHand("a-c");
		whole.setEnabled(true);
		assertEquals("a-c", whole.now());
		whole.setEnabled(false);
		whole.setEnabled(false);
		whole.setEnabled(true);
		assertEquals("a-c", whole.now(), "off twice forgets nothing");
	}

	@Test
	void aPartSwitchedByHandWhileItIsOffIsOnAlone() {
		whole.byHand("a-c");
		whole.toggle();
		whole.parts.get(1).setEnabled(true);
		assertEquals("-b-", whole.now());
		assertTrue(whole.isAnyOn());
		whole.parts.get(1).setEnabled(false);
		whole.toggle();
		assertEquals("abc", whole.now(), "what was on before is forgotten");
	}

	@Test
	void itComesBackAfterARestartWhateverIsReadFirst() {
		whole.byHand("a-c");
		whole.toggle();
		for (boolean partsFirst : new boolean[] {true, false}) {
			Whole restarted = new Whole();
			if (!partsFirst) {
				restarted.load(whole.save());
			}
			for (int i = 0; i < restarted.parts.size(); i++) {
				restarted.parts.get(i).load(whole.parts.get(i).save());
			}
			if (partsFirst) {
				restarted.load(whole.save());
			}
			assertEquals("---", restarted.now());
			restarted.toggle();
			assertEquals("a-c", restarted.now(), "parts first: " + partsFirst);
		}
	}

	@Test
	void aSharedConfigCarriesIt() {
		whole.byHand("-bc");
		whole.toggle();
		String shared = SharedConfig.exportText();
		whole.byHand("a--");
		assertTrue(SharedConfig.apply(shared, ConfigPart.all(), feature -> true, false));
		assertEquals("---", whole.now());
		whole.toggle();
		assertEquals("-bc", whole.now());
	}

	@Test
	void aPresetSetsEachPartAsItSays() {
		String preset = "{\"parts_test_a\": {\"enabled\": false}, \"parts_test_b\": {\"enabled\": true}, \"parts_test_c\": {\"enabled\": false}}";
		for (String before : List.of("---", "a-c", "abc")) {
			whole.byHand(before);
			for (boolean off : new boolean[] {false, true}) {
				whole.setEnabled(!off);
				assertTrue(SharedConfig.apply(preset, ConfigPart.all(), feature -> true, false));
				assertEquals("-b-", whole.now(), before + ", off before it: " + off);
				whole.toggle();
				whole.toggle();
				assertEquals("-b-", whole.now(), "and that is what comes back");
			}
		}
	}

	@Test
	void aPresetThatKeepsTheSwitchesKeepsWhatComesBack() {
		whole.byHand("a--");
		whole.toggle();
		String shared = SharedConfig.exportText();
		whole.toggle();
		whole.byHand("-bc");
		whole.toggle();
		SharedConfig.apply(shared, ConfigPart.all(), feature -> true, true);
		whole.toggle();
		assertEquals("-bc", whole.now());
	}

	@Test
	void disableEverythingAndItsUndoKeepTheParts() {
		whole.byHand("a-c");
		FeatureManager.SwitchedOff off = FeatureManager.switchAllOff();
		assertEquals("---", whole.now());
		off.restore();
		assertEquals("a-c", whole.now());
		FeatureManager.switchAllOff();
		whole.toggle();
		assertEquals("a-c", whole.now(), "switched on by itself without the undo");
		off.restore();
	}

	@Test
	void undoOnTheHomePagePutsEachPartBack() {
		whole.byHand("a-c");
		whole.toggle();
		// on again: undone, it is off and still knows what was on
		listed(whole::toggle);
		assertTrue(RecentChanges.undo(RecentChanges.list().getFirst()));
		assertEquals("---", whole.now());
		whole.toggle();
		assertEquals("a-c", whole.now());
		// the last part switched off by hand: undone, only that one is on
		whole.byHand("-b-");
		listed(() -> whole.parts.get(1).toggle());
		assertEquals("---", whole.now());
		assertTrue(RecentChanges.undo(RecentChanges.list().getFirst()));
		assertEquals("-b-", whole.now());
	}

	private static void listed(Runnable input) {
		RecentChanges.clear();
		RecentChanges.begin();
		input.run();
		RecentChanges.end();
		assertEquals(1, RecentChanges.list().size(), "one entry for the whole feature");
	}

	@Test
	void itIsNoSettingOfThePage() {
		whole.byHand("a-c");
		whole.toggle();
		assertEquals(0, whole.changedSettings());
		whole.resetSettings();
		whole.toggle();
		assertEquals("a-c", whole.now(), "a reset of the settings leaves what is on");
		assertFalse(whole.settingOf(Feature.PARTS_KEY).isVisible());
		assertFalse(whole.settingOf(Feature.PARTS_KEY).searchable());
	}

	@Test
	void whatCannotBeReadCountsAsNothing() {
		for (String saved : List.of("parts_test_gone", "", ",,")) {
			Whole restarted = new Whole();
			JsonObject json = new JsonObject();
			json.addProperty(Feature.PARTS_KEY, saved);
			restarted.load(json);
			restarted.toggle();
			assertEquals("abc", restarted.now(), saved);
		}
	}
}
