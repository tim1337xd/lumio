package dev.tim1337.lumio.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Text measured in one font is never used in the other: switching the Font setting (Inter → Minecraft → Inter, the user's report of 2026-12-01) and
 * changing the GUI scale each count as a change, so every cache that listens to {@code TextMeasures} measures again.
 */
class MeasureWatchTest {
	@Test
	void theFirstLookIsAChange() {
		assertTrue(new MeasureWatch().changed(false, 3.0));
	}

	@Test
	void nothingChangesWhileTheFontAndTheScaleStay() {
		MeasureWatch watch = new MeasureWatch();
		watch.changed(false, 3.0);
		assertFalse(watch.changed(false, 3.0));
		assertFalse(watch.changed(false, 3.0));
	}

	@Test
	void everyFontSwitchIsAChangeAndSoIsTheWayBack() {
		MeasureWatch watch = new MeasureWatch();
		watch.changed(false, 3.0);
		assertTrue(watch.changed(true, 3.0), "Inter to Minecraft");
		assertFalse(watch.changed(true, 3.0));
		assertTrue(watch.changed(false, 3.0), "back to Inter");
		assertFalse(watch.changed(false, 3.0));
	}

	@Test
	void aGuiScaleChangeIsAChange() {
		MeasureWatch watch = new MeasureWatch();
		watch.changed(true, 2.0);
		assertTrue(watch.changed(true, 3.0));
		assertTrue(watch.changed(true, 2.0));
	}
}
