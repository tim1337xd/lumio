package dev.tim1337.lumio.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Exposes the position of a container screen's slot area, for content drawn next to it, and what the game keeps of the last click. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int lumio$left();

	@Accessor("topPos")
	int lumio$top();

	@Accessor("imageWidth")
	int lumio$width();

	@Accessor("imageHeight")
	int lumio$height();

	@Accessor("hoveredSlot")
	Slot lumio$hoveredSlot();

	@Mutable
	@Accessor("imageHeight")
	void lumio$setHeight(int height);

	@Accessor("topPos")
	void lumio$setTop(int top);

	/** The slot of the game's last click: a quick next one on the same slot is its double click. */
	@Accessor("lastClickSlot")
	void lumio$setLastClickSlot(Slot slot);

	/** Whether the next release is that of a double click, which sends a "pick up all". */
	@Accessor("doubleclick")
	void lumio$setDoubleClick(boolean doubleClick);

	@Accessor("skipNextRelease")
	void lumio$setSkipNextRelease(boolean skip);

	/** Whether the player is spreading the cursor's item over slots, with a button held. */
	@Accessor("isQuickCrafting")
	boolean lumio$spreading();
}
