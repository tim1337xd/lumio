package dev.tim1337.lumio.config.setting;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A slider's number is what String.format gives, also when the same value is shown again or the unit changes. */
class SliderTextTest {
	@Test
	void sameAsFormattingEveryTime() {
		FloatSetting size = new FloatSetting("size", Component.literal("Size"), 1f, 0f, 4f, 2).unit(" px");
		float[] values = {1f, 1f, 1.005f, 1.005f, 0.125f, -0f, 0f, 3.999f, 1f, Float.NaN, Float.NaN};
		for (float value : values) {
			assertEquals(String.format(Locale.ROOT, "%.2f", value) + " px", size.format(value));
		}
	}

	@Test
	void followsTheUnit() {
		FloatSetting factor = new FloatSetting("factor", Component.literal("Factor"), 1f, 0f, 4f, 1);
		assertEquals("1.5", factor.format(1.5f));
		factor.unit("×");
		assertEquals("1.5×", factor.format(1.5f));
	}
}
