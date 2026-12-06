package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.render.AreaList;
import dev.tim1337.lumio.render.AreaPool;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;

import java.util.List;

/**
 * The game can only blur once per frame. The mod's glass requests that blur first, and a vanilla screen requesting it again afterwards (the pause
 * menu, over the mod's panels) would make the game throw; the second request is ignored and the blur stays where it is.
 * <p>
 * Finding the layer a new element goes on asks, layer by layer from the top, whether anything there overlaps it. A layer's lists note their
 * bounds as they are filled ({@link GuiRenderNodeMixin}), and while they are exact they answer that from a flat array; otherwise the game's own
 * loop answers. The answer, and so every layer and the drawing order, stays the same. When the game resets the state, the lists' arrays go back to
 * {@link AreaPool} for the next frame's lists.
 */
@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateMixin {
	@Shadow
	private int firstStratumAfterBlur;

	@Shadow
	protected abstract boolean hasIntersection(ScreenRectangle bounds, List<? extends ScreenArea> states);

	@Inject(method = "blurBeforeThisStratum", at = @At("HEAD"), cancellable = true)
	private void lumio$onlyOnce(CallbackInfo ci) {
		if (firstStratumAfterBlur != Integer.MAX_VALUE) {
			ci.cancel();
		}
	}

	@Inject(method = "reset", at = @At("TAIL"))
	private void lumio$recycleAreas(CallbackInfo ci) {
		AreaPool.recycle();
	}

	@Redirect(method = "navigateToAboveHighestElementWithIntersectingBounds", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;hasIntersection(Lnet/minecraft/client/gui/navigation/ScreenRectangle;Ljava/util/List;)Z"))
	private boolean lumio$hasIntersection(GuiRenderState state, ScreenRectangle bounds, List<? extends ScreenArea> states) {
		if (states instanceof AreaList<?> areas && areas.exact()) {
			return areas.intersects(bounds);
		}
		return hasIntersection(bounds, states);
	}
}
