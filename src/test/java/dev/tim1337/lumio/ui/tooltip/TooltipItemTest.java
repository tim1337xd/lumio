package dev.tim1337.lumio.ui.tooltip;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When a tooltip is still the same item's, so that its scroll position stays. */
class TooltipItemTest {
	private static final String HEAD = "head";
	private static final String SWORD = "sword";

	private static TooltipItem inSlot(Object kind, String name, int slot) {
		return new TooltipItem(kind, TooltipItem.plainName(name), slot, 50, 50);
	}

	private static TooltipItem onPanel(String name, int mouseX) {
		return new TooltipItem(HEAD, TooltipItem.plainName(name), TooltipItem.NO_SLOT, mouseX, 50);
	}

	@Test
	void changedLinesInTheSameSlotAreTheSameItem() {
		assertTrue(inSlot(HEAD, "Stand-in Crown", 9).isStill(inSlot(HEAD, "Stand-in Crown", 9), false, true));
		assertTrue(inSlot(HEAD, "[Lvl 99] Stand-in", 9).isStill(inSlot(HEAD, "[Lvl 100] Stand-in", 9), false, true), "a number in the name");
	}

	@Test
	void anotherItemInTheSameSlotIsAnother() {
		assertFalse(inSlot(HEAD, "Stand-in Crown", 9).isStill(inSlot(HEAD, "Stand-in Mask", 9), false, true));
		assertFalse(inSlot(HEAD, "Stand-in Crown", 9).isStill(inSlot(SWORD, "Stand-in Crown", 9), false, true));
	}

	@Test
	void anotherSlotIsAnotherItemEvenWithTheSameData() {
		assertFalse(inSlot(HEAD, "Stand-in Crown", 9).isStill(inSlot(HEAD, "Stand-in Crown", 10), true, true));
		assertFalse(inSlot(HEAD, "Stand-in Crown", 9).isStill(onPanel("Stand-in Crown", 50), true, true));
	}

	@Test
	void onAPanelOtherDataAreTheSameItemOnlyWhileTheMouseRests() {
		assertTrue(onPanel("Stand-in", 50).isStill(onPanel("Stand-in", 50), false, true));
		assertFalse(onPanel("Stand-in", 50).isStill(onPanel("Stand-in", 51), false, true), "the item beside it may have the same name");
		assertTrue(onPanel("Stand-in", 50).isStill(onPanel("Stand-in", 60), true, true), "the mouse moves on the item");
	}

	@Test
	void afterABreakOtherDataAreAnotherItem() {
		assertFalse(inSlot(HEAD, "Stand-in Book", 9).isStill(inSlot(HEAD, "Stand-in Book", 9), false, false));
		assertTrue(inSlot(HEAD, "Stand-in Book", 9).isStill(inSlot(HEAD, "Stand-in Book", 9), true, false));
	}

	@Test
	void aNameLosesOnlyItsDigits() {
		assertEquals("[Lvl ] Stand-in", TooltipItem.plainName("[Lvl 100] Stand-in"));
	}
}
