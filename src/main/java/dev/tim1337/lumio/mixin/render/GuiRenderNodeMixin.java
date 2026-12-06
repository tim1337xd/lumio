package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.render.AreaList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;

/**
 * A layer of the game's GUI render state keeps its elements, items, texts and pictures in lists that also note their bounds ({@link AreaList}),
 * so finding the layer a new element goes on no longer asks every element of every layer above for its bounds. The lists hold and order the
 * same objects as before; only the question asked of them in {@link GuiRenderStateMixin} is answered faster, with the same answer.
 */
@Mixin(targets = "net.minecraft.client.renderer.state.gui.GuiRenderState$Node")
public abstract class GuiRenderNodeMixin {
	@Redirect(method = {"addGuiElement", "addItem", "addText", "addPicturesInPictureState"}, at = @At(value = "NEW", target = "java/util/ArrayList"))
	private ArrayList<?> lumio$areaList() {
		return new AreaList<>();
	}
}
