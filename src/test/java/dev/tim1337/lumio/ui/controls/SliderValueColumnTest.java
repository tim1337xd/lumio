package dev.tim1337.lumio.ui.controls;

import dev.tim1337.lumio.config.setting.FloatSetting;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A slider's value keeps a column of its own: the track with the knob at its end stops before the widest value, with the gap between. */
class SliderValueColumnTest {
	private static final int KNOB = 7;

	@Test
	void theTrackEndsBeforeTheWidestValue() {
		// "100 blocks" in the Minecraft font is about 50 px; a slider of the standard width
		for (int widest : new int[] {12, 26, 50, 64, 90}) {
			int column = SliderValueColumn.width(widest);
			int width = 180;
			int knobEnd = KNOB + SliderValueColumn.trackLength(width, column, KNOB) + KNOB;
			assertTrue(knobEnd + SliderValueColumn.GAP <= width - widest, "the knob at the end stays left of the value with the gap, " + widest + " px");
		}
	}

	@Test
	void shortValuesKeepTheTrackTheyHad() {
		assertEquals(SliderValueColumn.LEAST_WIDTH, SliderValueColumn.width(0));
		assertEquals(SliderValueColumn.LEAST_WIDTH, SliderValueColumn.width(SliderValueColumn.LEAST_WIDTH - SliderValueColumn.GAP));
		assertEquals(60, SliderValueColumn.width(60 - SliderValueColumn.GAP));
	}

	@Test
	void aNarrowSliderHasNoNegativeTrack() {
		assertEquals(0, SliderValueColumn.trackLength(30, 40, KNOB));
	}

	@Test
	void theWidestTextsAreTheEndsAndOff() {
		// "Warp if it saves": 0 to 100 blocks in steps of 10, Off at 0
		FloatSetting saves = new FloatSetting("saves", Component.literal("Warp if it saves"), 20f, 0f, 100f, 0).step(10f).unit(" blocks").offAtZero();
		List<String> texts = saves.widestTexts();
		assertTrue(texts.contains("Off"));
		assertTrue(texts.contains("100 blocks"));
		assertTrue(texts.stream().noneMatch(text -> text.startsWith("0 ")), "0 shows Off, never the number");
	}

	@Test
	void everyDigitBecomesTheWidestOne() {
		assertEquals("444 ms", SliderValueColumn.withDigit("500 ms", '4'));
		assertEquals("-88.8M", SliderValueColumn.withDigit("-12.5M", '8'));
		assertEquals("Off", SliderValueColumn.withDigit("Off", '8'));
	}

	@Test
	void coinsAndPercentAndNegativeRanges() {
		FloatSetting coins = new FloatSetting("from", Component.literal("Show from"), 1_000_000f, 100_000f, 100_000_000f, 0).logarithmic().coins();
		assertTrue(coins.widestTexts().containsAll(List.of("100k", "100M", "99.9M")), coins.widestTexts().toString());
		FloatSetting volume = new FloatSetting("volume", Component.literal("Volume"), 0.6f, 0.05f, 1f, 2).percent();
		assertTrue(volume.widestTexts().containsAll(List.of("5%", "100%")), volume.widestTexts().toString());
		FloatSetting offset = new FloatSetting("offset", Component.literal("Offset"), 0f, -10f, 5f, 1);
		assertTrue(offset.widestTexts().containsAll(List.of("-10.0", "5.0", "Off")), offset.widestTexts().toString());
	}
}
