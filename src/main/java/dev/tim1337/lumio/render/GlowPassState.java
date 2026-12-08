package dev.tim1337.lumio.render;

import org.joml.Matrix3x2f;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

import java.util.List;

/**
 * The glows and shadows of the panes of a frame, in one element that is added before the first of them: everything drawn after it lies over it, so a glow can never cover another
 * element. It is filled while the frame is put together, and its vertices are only asked for when that is done.
 */
public record GlowPassState(List<Quad> quads, ScreenRectangle bounds, TextureSetup textureSetup) implements GuiElementRenderState {
	/** The outside of one pane: as far as its shadow and glow reach. */
	public record Quad(float x0, float y0, float x1, float y1, GlassPaneState.Body body, Matrix3x2f pose, int cover) {
	}

	@Override
	public void buildVertices(VertexConsumer consumer) {
		for (Quad quad : quads) {
			if (GlassPanes.hidden(quad.cover)) {
				quad.body.hidden(consumer, quad.pose, quad.x0, quad.y0);
				continue;
			}
			quad.body.corner(consumer, quad.pose, quad.x0, quad.y0, GlassPaneState.OUTSIDE);
			quad.body.corner(consumer, quad.pose, quad.x0, quad.y1, GlassPaneState.OUTSIDE);
			quad.body.corner(consumer, quad.pose, quad.x1, quad.y1, GlassPaneState.OUTSIDE);
			quad.body.corner(consumer, quad.pose, quad.x1, quad.y0, GlassPaneState.OUTSIDE);
		}
	}

	@Override
	public RenderPipeline pipeline() {
		return GlassPanes.pipeline();
	}

	@Override
	public ScreenRectangle scissorArea() {
		return null;
	}
}
