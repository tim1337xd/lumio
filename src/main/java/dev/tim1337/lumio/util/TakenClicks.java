package dev.tim1337.lumio.util;

import dev.tim1337.lumio.api.experimental.util.ScreenInput;
import dev.tim1337.lumio.mixin.accessor.AbstractContainerScreenAccessor;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;

/**
 * Clicks the mod takes for itself (a notification's button, the music player, a command keybind on a mouse button, a click an add-on uses): their release
 * belongs to them and never reaches the game. Over a menu the game would take a release without its press for a click of its own: with an item on the
 * cursor beside the menu's window it throws the item, on a slot it puts it there. One click of the player, at most one click sent.
 */
public final class TakenClicks {
	/** After every other listener: a release the music player's song bar or an add-on waits for still reaches them. */
	private static final Identifier LAST = Identifier.fromNamespaceAndPath("lumio", "taken_releases");

	/** The buttons, as {@link ScreenInput} gives them, whose press a screen's listener took: one bit each. */
	private static int taken;
	/** The buttons whose press was held back before the game or a screen saw it (a command keybind on a mouse button). */
	private static int heldBack;

	private TakenClicks() {
	}

	/** Registers the watch on the releases; once, while the mod starts. */
	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			Event<ScreenMouseEvents.AllowMouseRelease> releases = ScreenMouseEvents.allowMouseRelease(screen);
			releases.addPhaseOrdering(Event.DEFAULT_PHASE, LAST);
			releases.register(LAST, (shown, event) -> !releaseTaken(ScreenInput.button(event), spreading(shown)));
		});
	}

	/**
	 * A press of a screen was taken: the game never saw it. Over a menu the game also forgets the click before it, so a quick next click on that slot is no
	 * double click of it ("pick up all"), and a click it has not ended does not end with this release.
	 *
	 * @param button the button, as {@link ScreenInput} gives it
	 */
	public static void taken(Screen screen, int button) {
		taken |= 1 << button;
		if (screen instanceof AbstractContainerScreen<?> menu) {
			AbstractContainerScreenAccessor access = (AbstractContainerScreenAccessor) menu;
			access.lumio$setLastClickSlot(NoSlot.SLOT);
			access.lumio$setDoubleClick(false);
			access.lumio$setSkipNextRelease(true);
		}
	}

	/** A press held back before anyone saw it: its release is held back as well. @param button as {@link ScreenInput} gives it */
	public static void heldBack(int button) {
		heldBack |= 1 << button;
	}

	/**
	 * A button went down: whatever was kept for its last press is over (a release that never came, a screen that closed in between), so a taken press
	 * never holds back the release of a later one.
	 */
	public static void pressed(int button) {
		taken &= ~(1 << button);
		heldBack &= ~(1 << button);
	}

	/** @return whether a button's release belongs to a press held back before anyone saw it; then it is held back too, once */
	public static boolean releaseHeldBack(int button) {
		int bit = 1 << button;
		boolean held = (heldBack & bit) != 0;
		heldBack &= ~bit;
		return held;
	}

	/**
	 * @param spreading whether the player spreads the cursor's item over a menu's slots with another button: then the release is the game's, which ends
	 *                  the spreading on it, as on any other button
	 * @return whether the release belongs to a taken press and never reaches the screen
	 */
	static boolean releaseTaken(int button, boolean spreading) {
		int bit = 1 << button;
		boolean was = (taken & bit) != 0;
		taken &= ~bit;
		return was && !spreading;
	}

	private static boolean spreading(Screen screen) {
		return screen instanceof AbstractContainerScreen<?> menu && ((AbstractContainerScreenAccessor) menu).lumio$spreading();
	}

	/** Made at the first taken click, not while the class loads: the game's items are not there yet in a unit test. */
	private static final class NoSlot {
		/** Stands for a click on none of a menu's slots. Not null: that is the game's word for a click beside them, whose double click it would count, too. */
		static final Slot SLOT = new Slot(new SimpleContainer(1), 0, 0, 0);
	}
}
