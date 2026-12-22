package dev.tim1337.lumio.render;

import dev.tim1337.lumio.Lumio;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.Identifier;

import java.util.HashSet;
import java.util.Set;

/**
 * One of the mod's own picture files as a texture, sent through {@link TextureUploads}. Without it the game would load the file itself when it is first
 * drawn, in the middle of a frame that may send new letters too. A reload of the resources loads it again the same way.
 */
public final class FileTexture extends SimpleTexture {
	/** Nothing but white, for drawing plain shapes with a textured render type. */
	public static final Identifier WHITE = Lumio.id("textures/white.png");
	private static final Set<Identifier> LOADED = new HashSet<>();

	private FileTexture(Identifier id) {
		super(id);
	}

	/** Loads a file of the mod, once, before it is first drawn; on the render thread. */
	public static void load(Identifier id) {
		if (LOADED.add(id)) {
			Minecraft.getInstance().getTextureManager().registerAndLoad(id, new FileTexture(id));
		}
	}

	@Override
	protected void doLoad(NativeImage image) {
		close();
		var device = RenderSystem.getDevice();
		texture = device.createTexture(() -> resourceId().toString(), GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM,
			image.getWidth(), image.getHeight(), 1, 1);
		textureView = device.createTextureView(texture);
		if (!TextureUploads.write(texture, image, 0)) {
			// the picture is closed after this
			NativeImage kept = new NativeImage(image.format(), image.getWidth(), image.getHeight(), false);
			kept.copyFrom(image);
			TextureUploads.later(texture, () -> {
				TextureUploads.write(texture, kept, 0);
				kept.close();
			});
		}
	}
}
