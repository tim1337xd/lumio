package dev.tim1337.lumio.render;

import org.joml.Matrix3x2f;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

/**
 * GUI render state of one glass pane: a quad covering the pane plus its shadow and glow. The pane shader ({@code gui_glass}) computes everything
 * else. What makes the pane's body (where it is, its corners, how much of it there is, its tint, blur and the share of the Colored theme's colors)
 * comes with the quad itself ({@link Body}), so a pane is drawn whatever the texture of the parameters holds in that frame; its edge light,
 * shadow, glow and the rest are read from the {@link GlassPanes} parameter texture by the pane index.
 */
public record GlassPaneState(float x0, float y0, float x1, float y1, Body body, float part, Matrix3x2f pose, ScreenRectangle scissorArea,
							 ScreenRectangle bounds, TextureSetup textureSetup, int cover) implements GuiElementRenderState {
	/** Which part of a pane a quad draws: all of it, what lies outside of its edge, the pane itself, or only the blurred picture. */
	static final float WHOLE = 0f;
	static final float OUTSIDE = 1f;
	static final float INSIDE = 2f;
	/** The blurred picture as it is, with no look of glass: the backdrop that takes the place of the game's blur behind the menu. */
	static final float BACKDROP = 3f;
	/** The pane index of a pane that has no place in the parameter texture: its body is drawn, without what the texture holds. */
	static final int NO_SLOT = -1;
	/** The parts and the row of the parameters share the second texture coordinate with the flags: part + 4 * row + 8 * flags. */
	private static final int ROW_STEP = 4;
	private static final int FLAGS_STEP = 8;
	/** The snorm bytes of the normal hold 0 to 1 in 127 steps; a little more than half a step, as the game cuts the rest off when it packs them. */
	private static final float SNORM_STEPS = 127f;
	private static final float HALF_STEP = 0.5f / SNORM_STEPS;

	/** The vertex format of the panes: the body with each corner. */
	static final VertexFormat FORMAT = VertexFormat.builder(0)
		.addAttribute("Position", GpuFormat.RGB32_FLOAT)
		.addAttribute("Color", GpuFormat.RGBA8_UNORM)
		.addAttribute("UV0", GpuFormat.RG32_FLOAT)
		.addAttribute("UV1", GpuFormat.RG16_SINT)
		.addAttribute("UV2", GpuFormat.RG16_SINT)
		.addAttribute("Normal", GpuFormat.RGBA8_SNORM)
		.addAttribute("LineWidth", GpuFormat.R32_FLOAT)
		.build();

	/**
	 * What a pane's body is made of, in framebuffer pixels from the bottom left of the screen.
	 *
	 * @param index     the pane's place in the parameter texture, or {@link #NO_SLOT}
	 * @param flags     the pane's flags ({@link GlassPanes#FLAG_OPAQUE} and the others the shader knows)
	 * @param tint      the glass color as 0xRRGGBB, with its amount in the top byte
	 * @param fade      how much of the pane there is, from 0 to 1
	 * @param blur      how blurred what is behind it is, from 0 to 1
	 * @param flowShare how much of the Colored theme's colors lie over the world, from 0 to 1
	 */
	public record Body(int index, int flags, int tint, float fade, float blur, float flowShare, int x, int bottom, int width, int height, float radius) {
		void corner(VertexConsumer consumer, Matrix3x2f pose, float x, float y, float part) {
			float second = part + ROW_STEP * GlassPanes.parameterRow() + FLAGS_STEP * flags;
			consumer.addVertexWith2DPose(pose, x, y).setColor(tint).setUv(index, second).setUv1(width, height).setUv2(this.x, bottom)
				.setNormal(snorm(fade), snorm(blur), snorm(flowShare)).setLineWidth(radius);
		}

		/** A quad of no size, for a pane a window hides: its place in the frame's vertices stays, and nothing of it is drawn. */
		void hidden(VertexConsumer consumer, Matrix3x2f pose, float x, float y) {
			for (int i = 0; i < 4; i++) {
				corner(consumer, pose, x, y, GlassPaneState.WHOLE);
			}
		}

		private static float snorm(float value) {
			return Math.round(Math.clamp(value, 0f, 1f) * SNORM_STEPS) / SNORM_STEPS + HALF_STEP * 0.5f;
		}
	}

	@Override
	public void buildVertices(VertexConsumer consumer) {
		if (GlassPanes.hidden(cover)) {
			body.hidden(consumer, pose, x0, y0);
			return;
		}
		body.corner(consumer, pose, x0, y0, part);
		body.corner(consumer, pose, x0, y1, part);
		body.corner(consumer, pose, x1, y1, part);
		body.corner(consumer, pose, x1, y0, part);
	}

	@Override
	public RenderPipeline pipeline() {
		return GlassPanes.pipeline();
	}
}
