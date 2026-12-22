package dev.tim1337.lumio.render;

import dev.tim1337.lumio.Lumio;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * A tiny texture used to pass values to a shader. Shaders cannot receive uniforms without the graphics backend knowing about them, but every
 * backend supports sampling a texture.
 * <p>
 * Every texel has four bytes. Values needing more than 8 bits can span two of them, see {@link #setPacked16}. The shader reads them with the same
 * layout: a texel's value is its channels from 0 to 255.
 * <p>
 * The values are never sent into a texture an earlier frame may still read (a player's clip of beta.3 showed the panels' background lost in most
 * frames on a graphics card we could not try). The usual kind keeps {@link #RING} textures and sends each change into the next one, which {@link #view}
 * then gives. The {@linkplain #alternating alternating} kind has one texture of two rows and sends each change into the other row: the row sent last
 * holds this frame's values, the other one the values before, so a shader that finds the newest row empty or not yet there can draw with the last
 * good ones ({@link #row}). The glass and the Colored theme use it.
 */
public final class ParameterTexture {
	/** Textures of the usual kind, used in turn: one may be read by the frame on the screen, one by the frame before, and one is written. */
	private static final int RING = 3;
	/** Rows of the alternating kind. */
	private static final int ROWS = 2;

	private final Identifier id;
	private final PictureTexture[] textures;
	/** The values as they are set; one row, sent whole. */
	private final NativeImage image;
	private final boolean alternating;
	/** The texture of the ring, or the row, the last values were sent into. */
	private int current;
	/** Whether a value changed since the last upload: an upload of the same values is skipped. */
	private boolean dirty = true;

	/** Must be created while the game has a texture manager, which is the case whenever something is being drawn. */
	public ParameterTexture(String name, int texels) {
		this(name, texels, false);
	}

	private ParameterTexture(String name, int texels, boolean alternating) {
		id = Lumio.id(name);
		this.alternating = alternating;
		image = new NativeImage(NativeImage.Format.RGBA, texels, 1, true);
		textures = new PictureTexture[alternating ? 1 : RING];
		for (int i = 0; i < textures.length; i++) {
			Identifier textureId = i == 0 ? id : Lumio.id(name + "_" + i);
			textures[i] = new PictureTexture(() -> "Lumio " + textureId, new NativeImage(NativeImage.Format.RGBA, texels, alternating ? ROWS : 1, true));
			Minecraft.getInstance().getTextureManager().register(textureId, textures[i]);
		}
		// nothing was sent yet: the first upload goes into the first texture, or the first row
		current = alternating ? ROWS - 1 : RING - 1;
	}

	/** A texture of two rows: each upload goes into the other row, so the values before stay there for a shader to fall back on. */
	public static ParameterTexture alternating(String name, int texels) {
		return new ParameterTexture(name, texels, true);
	}

	public Identifier id() {
		return id;
	}

	/** @return the texture with the values sent last */
	public GpuTextureView view() {
		return textures[alternating ? 0 : current].getTextureView();
	}

	/** @return of the alternating kind, the row with the values sent last; the other row has the ones before */
	public int row() {
		return alternating ? current : 0;
	}

	public void set(int texel, int red, int green, int blue, int alpha) {
		int abgr = (alpha & 0xFF) << 24 | (blue & 0xFF) << 16 | (green & 0xFF) << 8 | (red & 0xFF);
		// the picture gives its pixels back as ARGB
		if (image.getPixel(texel, 0) != ARGB.fromABGR(abgr)) {
			image.setPixelABGR(texel, 0, abgr);
			dirty = true;
		}
	}

	/** @return a value from 0 to 1 (clamped to it) as a channel's byte from 0 to 255 */
	static int unit(float value) {
		return Math.round(Math.clamp(value, 0f, 1f) * 255f);
	}

	/** Stores a value from 0 to 1 in the red and green channels with 16-bit precision. */
	public void setPacked16(int texel, float value, int blue, int alpha) {
		int packed = Math.round(Math.clamp(value, 0f, 1f) * 65535f);
		set(texel, packed & 0xFF, packed >> 8, blue, alpha);
	}

	/** Sends the values to the graphics card, unless none changed since the last time: into the next texture, or the other row. While a render pass is open they stay for the next time, and {@link #view} gives the last ones. */
	public void upload() {
		if (!dirty) {
			return;
		}
		int next = (current + 1) % (alternating ? ROWS : RING);
		boolean sent = alternating ? TextureUploads.writeRow(textures[0].getTexture(), image, 0, next) : TextureUploads.writeRow(textures[next].getTexture(), image, 0, 0);
		if (sent) {
			current = next;
			dirty = false;
		}
	}
}
