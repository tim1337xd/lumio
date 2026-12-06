package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.render.SharedFontMemory;

import com.mojang.blaze3d.platform.TextureUtil;

import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.resources.Identifier;

import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Loading a TrueType font: one of Lumio's font files is read once per resource load and its buffer shared by all its sizes
 * ({@link SharedFontMemory}); when loading fails, the buffer is given back there instead of freed. Every other font loads as the game does.
 */
@Mixin(TrueTypeGlyphProviderDefinition.class)
public abstract class TrueTypeDefinitionMixin {
	@Shadow
	@Final
	private Identifier location;

	@Redirect(method = "load", at = @At(value = "INVOKE",
		target = "Lcom/mojang/blaze3d/platform/TextureUtil;readResource(Ljava/io/InputStream;)Ljava/nio/ByteBuffer;"))
	private ByteBuffer lumio$readShared(InputStream in) throws IOException {
		if (!SharedFontMemory.shares(location)) {
			return TextureUtil.readResource(in);
		}
		return SharedFontMemory.acquire(location, () -> TextureUtil.readResource(in));
	}

	@Redirect(method = "load", at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryUtil;memFree(Ljava/nio/ByteBuffer;)V"))
	private void lumio$freeShared(ByteBuffer buffer) {
		SharedFontMemory.free(buffer);
	}
}
