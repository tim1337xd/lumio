package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.render.HighlightOutlines;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whether the game draws its outline target anew in this frame ({@link HighlightOutlines#silhouettes}): only a frame with outlined models submitted
 * does, and only then does the target hold this frame's silhouettes (it keeps the last ones otherwise). Lumio lays its outline only in such a frame.
 */
@Mixin(targets = "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedFrame")
public abstract class OutlineFrameMixin {
	@Shadow
	public abstract boolean hasAnyOutline();

	@Inject(method = "executeOutline", at = @At("HEAD"))
	private void lumio$silhouettesDrawn(CallbackInfo ci) {
		HighlightOutlines.silhouettes(hasAnyOutline());
	}
}
