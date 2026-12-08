package dev.tim1337.lumio.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;

/**
 * Sends pictures to the graphics card, for every texture Lumio fills itself. The game's own {@code writeToTexture} puts the bytes into its upload memory
 * at any place on Vulkan (26.2 and 26.3), right behind what was sent before. Vulkan may only copy to a texture from a place that is a multiple of the
 * texture's pixel size: a letter of a font is one byte per pixel, so a picture of four bytes per pixel sent after new letters in the same frame arrived
 * shifted by one to three bytes (seen with MoltenVK: the colors of the entity outlines). Here the place is asked for with the alignment the texture
 * needs. As cheap as the game's way: one copy into the same upload memory.
 */
public final class TextureUploads {
	private TextureUploads() {
	}

	/** Sends a whole picture into a level of a texture, at its top left; the picture has the texture's format. */
	public static void write(GpuTexture texture, NativeImage image, int level) {
		writeRow(texture, image, level, 0);
	}

	/** Sends a whole picture into a level of a texture, at the left edge and this row; the picture has the texture's format. */
	public static void writeRow(GpuTexture texture, NativeImage image, int level, int row) {
		int width = image.getWidth();
		int height = image.getHeight();
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		GpuBufferSlice bytes = encoder.transientMemory().uploadStaging(image.getPixelBytes(), texture.getFormat().blockSize(), GpuBuffer.USAGE_COPY_SRC);
		encoder.copyBufferToTexture(bytes, 0, 0, width, height, texture, 0, row, width, height, level, 0);
	}
}
