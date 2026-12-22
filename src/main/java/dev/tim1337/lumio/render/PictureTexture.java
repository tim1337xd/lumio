package dev.tim1337.lumio.render;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.util.function.Supplier;

/** A texture filled from a picture made in code: the game's {@link DynamicTexture}, sent through {@link TextureUploads}, also the first time. */
public class PictureTexture extends DynamicTexture {
	public PictureTexture(Supplier<String> label, NativeImage image) {
		super(label, image);
	}

	/** Called by the game's constructor too, so it uses only what that has set by then. */
	@Override
	public void upload() {
		if (texture != null && !TextureUploads.write(texture, getPixels(), 0)) {
			TextureUploads.later(texture, this::upload);
		}
	}
}
