package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.render.SharedFontMemory;

import com.mojang.blaze3d.font.TrueTypeGlyphProvider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.ByteBuffer;

/**
 * Closing a TrueType font (a later reload, a resource pack change, the game's end): its buffer goes back through {@link SharedFontMemory}, so a
 * buffer several of Lumio's sizes share is freed once, by the last of them; any other font's buffer is freed at once, as the game does. A second
 * close passes null, which holds nothing.
 */
@Mixin(TrueTypeGlyphProvider.class)
public abstract class TrueTypeProviderMixin {
	@Redirect(method = "close", at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryUtil;memFree(Ljava/nio/ByteBuffer;)V"))
	private void lumio$freeShared(ByteBuffer buffer) {
		SharedFontMemory.free(buffer);
	}
}
