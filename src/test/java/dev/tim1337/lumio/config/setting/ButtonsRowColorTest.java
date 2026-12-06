package dev.tim1337.lumio.config.setting;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.tim1337.lumio.api.setting.AddonSetting;

import net.minecraft.network.chat.Component;

import org.junit.jupiter.api.Test;

import java.util.List;

/** A row of buttons can hold a color that is a setting of its own: the row shows it and saves nothing. */
class ButtonsRowColorTest {
	private static AddonSetting<Void> row() {
		return ButtonsRowSetting.PROVIDER.buttons("place", Component.literal("Jungle Temple"), () -> "Not found", false, null, List::of);
	}

	@Test
	void theRowShowsTheColorAndSavesNothing() {
		ColorSetting color = new ColorSetting("color_place", Component.literal("Jungle Temple"), 0x7ED957);
		AddonSetting<Void> row = row();
		ButtonsRowSetting.PROVIDER.color(row, color);
		ButtonsRowSetting buttons = (ButtonsRowSetting) row;
		assertSame(color, buttons.color());
		assertNull(buttons.save());
		assertNotNull(color.save());
		assertFalse(buttons.createControl(() -> {
		}).isOverlayOpen());
	}

	@Test
	void aRowWithoutOneHasNone() {
		assertNull(((ButtonsRowSetting) row()).color());
	}
}
