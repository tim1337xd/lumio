package dev.tim1337.lumio.config.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonPrimitive;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.Test;

import java.util.List;

/** A choice that offers only some of an enum's constants (API 1.32.0): only those show, and a saved value that is none of them is not taken. */
class ChoiceOptionsTest {
	private enum Range {
		EVENT, SESSION, TODAY, LIFETIME
	}

	private static EnumSetting<Range> setting() {
		return new EnumSetting<>("range", Component.literal("Time range"), Range.EVENT, range -> Component.literal(range.name()), EnumSetting.Style.SEGMENTED,
			List.of(Range.EVENT, Range.SESSION, Range.LIFETIME));
	}

	@Test
	void onlyTheGivenConstantsAreOffered() {
		EnumSetting<Range> range = setting();
		assertEquals(List.of(Range.EVENT, Range.SESSION, Range.LIFETIME), range.choices());
		range.load(new JsonPrimitive("LIFETIME"));
		assertEquals(Range.LIFETIME, range.get());
		// one it does not offer is not taken
		range.load(new JsonPrimitive("TODAY"));
		assertEquals(Range.LIFETIME, range.get());
	}

	@Test
	void theDefaultMustBeOffered() {
		assertThrows(IllegalArgumentException.class, () -> new EnumSetting<>("range", Component.literal("Time range"), Range.TODAY,
			range -> Component.literal(range.name()), EnumSetting.Style.SEGMENTED, List.of(Range.EVENT, Range.SESSION)));
	}
}
