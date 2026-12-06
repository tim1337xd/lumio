package dev.tim1337.lumio.ui;

import dev.tim1337.lumio.render.PictureTexture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;

/** A dynamic texture with linear filtering, so it stays clean when drawn at non-integer scales. */
public class SmoothTexture extends PictureTexture {
	public SmoothTexture(String name, NativeImage image) {
		super(() -> name, image);
		this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
	}
}
