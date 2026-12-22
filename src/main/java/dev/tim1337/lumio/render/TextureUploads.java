package dev.tim1337.lumio.render;

import java.util.LinkedHashMap;
import java.util.Map;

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
	/** Pictures that came while a render pass was open, by their texture: how each is sent once none is. */
	private static final Map<GpuTexture, Runnable> WAITING = new LinkedHashMap<>();

	private TextureUploads() {
	}

	/** A picture that could not be sent now ({@link #write} said so) is sent at the start of the next frame. */
	public static void later(GpuTexture texture, Runnable send) {
		WAITING.put(texture, send);
	}

	/** Sends what had to wait; at the start of a frame, when no render pass is open. */
	public static void sendWaiting() {
		if (WAITING.isEmpty() || RenderPasses.open()) {
			return;
		}
		Map<GpuTexture, Runnable> now = new LinkedHashMap<>(WAITING);
		WAITING.clear();
		now.forEach((texture, send) -> {
			if (!texture.isClosed()) {
				send.run();
			}
		});
	}

	/**
	 * Sends a whole picture into a level of a texture, at its top left; the picture has the texture's format.
	 *
	 * @return whether it was sent: not while a render pass is open, when the graphics card takes none
	 */
	public static boolean write(GpuTexture texture, NativeImage image, int level) {
		return writeRow(texture, image, level, 0);
	}

	/** Same, at the left edge and this row. */
	public static boolean writeRow(GpuTexture texture, NativeImage image, int level, int row) {
		if (RenderPasses.blocks("the values and pictures of its shaders (the last ones are used)")) {
			return false;
		}
		if (!WAITING.isEmpty()) {
			// newer than the one that waits
			WAITING.remove(texture);
		}
		int width = image.getWidth();
		int height = image.getHeight();
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		GpuBufferSlice bytes = encoder.transientMemory().uploadStaging(image.getPixelBytes(), texture.getFormat().blockSize(), GpuBuffer.USAGE_COPY_SRC);
		encoder.copyBufferToTexture(bytes, 0, 0, width, height, texture, 0, row, width, height, level, 0);
		return true;
	}
}
