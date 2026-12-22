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
 * <p>
 * ImmediatelyFast (from 1.17.2, "fast_gui_layer_lookup") redirects the same four lists to its own and answers the question itself at the head of
 * {@code hasIntersection}. Only one redirect can own a call, so this one steps aside: with its priority below ImmediatelyFast's 1000 it is skipped
 * when that one came first and replaced when it came second, and it is neither required nor expected, so neither the game nor the game tests'
 * injection count stop on it. The lists are then not {@link AreaList}s and {@link GuiRenderStateMixin} leaves the answer to
 * {@code hasIntersection}, that is to ImmediatelyFast. Without ImmediatelyFast, or with its feature off, the lists stay Lumio's.
 */
@Mixin(targets = "net.minecraft.client.renderer.state.gui.GuiRenderState$Node", priority = 900)
public abstract class GuiRenderNodeMixin {
	@Redirect(method = {"addGuiElement", "addItem", "addText", "addPicturesInPictureState"}, at = @At(value = "NEW", target = "java/util/ArrayList"),
		require = 0, expect = 0)
	private ArrayList<?> lumio$areaList() {
		return new AreaList<>();
	}
}
