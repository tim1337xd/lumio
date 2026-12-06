package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.api.experimental.draw.TextMeasures;
import dev.tim1337.lumio.render.SharedFontMemory;

import net.minecraft.client.gui.font.FontManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/**
 * A font reload starts: Lumio's font files are read anew for it (a resource pack may have changed them); see {@link SharedFontMemory}. When the
 * new fonts are in place (the reload applied, or the game's font options changed the glyphs), every width, layout and glyph run measured before
 * may be wrong: {@link TextMeasures} tells the caches. At the end of {@code apply} rather than in a reload listener of Lumio's own, whose apply
 * could run before the font manager's.
 */
@Mixin(FontManager.class)
public abstract class FontManagerReloadMixin {
	@Inject(method = "reload", at = @At("HEAD"))
	private void lumio$newLoad(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
		SharedFontMemory.newLoad();
	}

	@Inject(method = "apply", at = @At("TAIL"))
	private void lumio$fontsInPlace(CallbackInfo ci) {
		TextMeasures.changed();
	}

	@Inject(method = "updateOptions", at = @At("TAIL"))
	private void lumio$optionsInPlace(CallbackInfo ci) {
		TextMeasures.changed();
	}
}
