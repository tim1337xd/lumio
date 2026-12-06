package dev.tim1337.lumio.features.visual.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The info bar's value slots: sized for the usual largest value, and narrowing only after a shorter value held. */
class InfoBarSlotsTest {
	@Test
	void slotsKeepTheRoomOfTheUsualLargestValue() {
		// 99 and 100 FPS keep the same slot; above 999 it is four digits
		assertEquals("000", InfoBarSlots.template(InfoBarSegment.Kind.FPS, "99"));
		assertEquals("000", InfoBarSlots.template(InfoBarSegment.Kind.FPS, "100"));
		assertEquals("0000", InfoBarSlots.template(InfoBarSegment.Kind.FPS, "1240"));
		assertEquals("000", InfoBarSlots.template(InfoBarSegment.Kind.PING, "8"));
		assertEquals("00.0", InfoBarSlots.template(InfoBarSegment.Kind.TPS, "9.8"));
		assertEquals("00.0", InfoBarSlots.template(InfoBarSegment.Kind.TPS, "20.0"));
		assertEquals("00:00", InfoBarSlots.template(InfoBarSegment.Kind.CLOCK, "9:59"));
		assertEquals("00:00 PM", InfoBarSlots.template(InfoBarSegment.Kind.CLOCK, "9:05 PM"));
	}

	@Test
	void memoryAndClicksKeepTwoDigitsAsTheyNeverShowMore() {
		assertEquals("00%", InfoBarSlots.template(InfoBarSegment.Kind.MEMORY, "9%"));
		assertEquals("00%", InfoBarSlots.template(InfoBarSegment.Kind.MEMORY, "42%"));
		assertEquals("00", InfoBarSlots.template(InfoBarSegment.Kind.CPS, "0"));
		assertEquals("00", InfoBarSlots.template(InfoBarSegment.Kind.CPS, "14"));
	}

	@Test
	void aTimeInATextKeepsItsRoomFromNineToTenOClock() {
		assertEquals("Late Summer 0th, 00:00pm", InfoBarSlots.template(InfoBarSegment.Kind.TEXT, "Late Summer 5th, 2:20pm"));
		assertEquals("Late Summer 0th, 00:00pm", InfoBarSlots.template(InfoBarSegment.Kind.TEXT, "Late Summer 5th, 12:20pm"));
		assertEquals("00:00pm", InfoBarSlots.template(InfoBarSegment.Kind.TEXT, "2:20pm"));
		assertEquals("Diana", InfoBarSlots.template(InfoBarSegment.Kind.TEXT, "Diana"));
	}

	@Test
	void coordinatesKeepTheDigitsInUseAndTheSignAndNoMore() {
		assertEquals("-000 00 -000", InfoBarSlots.template(InfoBarSegment.Kind.COORDS, "9 72 -304"));
		assertEquals("-000 00 -000", InfoBarSlots.template(InfoBarSegment.Kind.COORDS, "-128 72 10"));
		assertEquals("-00 00 -00", InfoBarSlots.template(InfoBarSegment.Kind.COORDS, "-2 70 -69"));
		assertEquals("-000 000 -000", InfoBarSlots.template(InfoBarSegment.Kind.COORDS, "-128 172 10"));
		assertEquals("-00 -00 -00", InfoBarSlots.template(InfoBarSegment.Kind.COORDS, "5 -14 10"));
		assertEquals("-0000 -0000", InfoBarSlots.template(InfoBarSegment.Kind.COORDS, "-1234 5"));
	}

	@Test
	void growsAtOnceAndShrinksOnlyAfterTheShorterValueHeld() {
		InfoBarSlots slots = new InfoBarSlots(2);
		assertEquals(30f, slots.hold(0, 30f, 0L, InfoBarSlots.SHRINK_AFTER_MILLIS));
		// a wider value: at once
		assertEquals(40f, slots.hold(0, 40f, 100L, InfoBarSlots.SHRINK_AFTER_MILLIS));
		// back and forth between two widths: it stays wide
		assertEquals(40f, slots.hold(0, 30f, 200L, InfoBarSlots.SHRINK_AFTER_MILLIS));
		assertEquals(40f, slots.hold(0, 40f, 300L, InfoBarSlots.SHRINK_AFTER_MILLIS));
		assertEquals(40f, slots.hold(0, 30f, 400L, InfoBarSlots.SHRINK_AFTER_MILLIS));
		assertEquals(400L + InfoBarSlots.SHRINK_AFTER_MILLIS, slots.nextChange());
		assertEquals(40f, slots.hold(0, 30f, 400L + InfoBarSlots.SHRINK_AFTER_MILLIS - 1, InfoBarSlots.SHRINK_AFTER_MILLIS));
		// held long enough: it narrows
		assertEquals(30f, slots.hold(0, 30f, 400L + InfoBarSlots.SHRINK_AFTER_MILLIS, InfoBarSlots.SHRINK_AFTER_MILLIS));
		assertEquals(Long.MAX_VALUE, slots.nextChange());
		// segments are held on their own
		assertEquals(12f, slots.hold(1, 12f, 0L, InfoBarSlots.SHRINK_AFTER_MILLIS));
		slots.reset();
		assertEquals(10f, slots.hold(0, 10f, 0L, InfoBarSlots.SHRINK_AFTER_MILLIS));
	}
}
