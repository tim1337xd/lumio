package dev.tim1337.lumio.render;

import dev.tim1337.lumio.Lumio;
import dev.tim1337.lumio.api.experimental.debug.DebugHooks;
import dev.tim1337.lumio.api.experimental.debug.DebugPass;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.Entity;

import org.joml.Matrix4f;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Lumio's own outline of the highlighted entities, in place of the game's glow in a frame where an add-on asks for it
 * ({@code EntityHighlighter.outlineWidth}). It is part of each entity's own draw: the game draws an outlined entity's model a second time, into its
 * outline target, in the same frame, with the same render state (place, pose, frame) as the entity itself. For Lumio's entities that second draw is
 * tested against the depth of the world, pixel by pixel, so the silhouette holds only the pixels where the entity itself is seen; nothing in front of
 * it is outlined, never through walls. Around those silhouettes the distance of every pixel to the nearest one is found exactly, across and then down
 * (two passes, as wide as the line and the glow), and a line of the asked width with a soft glow beyond it is laid over the screen, where the world
 * at the line is not nearer than the entity at its edge. A coarse picture of where silhouettes are, one texel per 8 by 8 pixels, grown by the reach,
 * lets the two passes stop at once everywhere else, so the cost follows the highlighted entities, not the screen.
 *
 * <p>Only an entity the frame extracts asks for the outline (the asking is done where its render state gets its outline color, not where other mods
 * merely ask whether it glows, as Sodium's culling does for every entity), and the outline is laid only in a frame where the game drew its outline
 * target anew: a frame without new silhouettes lays nothing, so the outline can never be the last frame's, at the last frame's places.
 */
public final class HighlightOutlines {
	/** Pixels per texel of the coarse picture. */
	private static final int TILE = 8;
	/** The line width and glow go to the shaders in tenths and fifths of a pixel, in a quad's red and green. */
	private static final float WIDTH_STEPS = 10f;
	private static final float GLOW_STEPS = 5f;
	private static final Matrix4f IDENTITY = new Matrix4f();
	private static final String[] SAMPLER_NAMES = {"Sampler0", "Sampler1", "Sampler2", "Sampler3", "Sampler4"};
	/** How many samplers a pass binds: the snippet's Sampler0 and Sampler1, and the composite's three more. */
	private static final int PASS_SAMPLERS = 2;
	private static final int COMPOSITE_SAMPLERS = 5;
	/** The sampler of the world's depth in the silhouette pipelines (declared as "Sampler1" there), beside the snippet's Sampler0 (the model's texture). */
	private static final String SCENE_DEPTH = "Sampler1";
	private static final Supplier<String> NAME = () -> "Lumio highlight outlines";

	private static final RenderPipeline COVER = pipeline("highlight_cover", "COVER", false);
	private static final RenderPipeline GROW = pipeline("highlight_grow", "GROW", false);
	private static final RenderPipeline ACROSS = pipeline("highlight_across", "ACROSS", false);
	private static final RenderPipeline COMPOSITE = pipeline("highlight_composite", "COMPOSITE", true);
	/** The game's outline pipelines with the depth test of Lumio's silhouettes: in place of the game's own while its outline is Lumio's. */
	private static final RenderPipeline SILHOUETTE_CULL = silhouette("highlight_silhouette_cull", true);
	private static final RenderPipeline SILHOUETTE_NO_CULL = silhouette("highlight_silhouette_no_cull", false);

	private static final TextureTarget[] targets = new TextureTarget[3];
	private static final int COVER_TARGET = 0;
	private static final int GROWN_TARGET = 1;
	private static final int ACROSS_TARGET = 2;
	private static final Int2ObjectOpenHashMap<GpuBuffer> quads = new Int2ObjectOpenHashMap<>();

	/** This frame: the entities with Lumio's outline, the line and glow asked, whether the game drew its silhouettes anew. */
	private static final HighlightFrame frame = new HighlightFrame();
	/**
	 * Whether Lumio's outline can be drawn at all in this frame (its pipelines compiled): asked the first time a frame needs it (an entity that asks
	 * for the outline glows), never while nothing does, so nothing is compiled before the game loaded its shaders; then read for every entity.
	 */
	private static boolean usable;
	private static boolean usableKnown;
	/** Whether the pipeline of the outline draw being made was put in place of the game's. */
	private static boolean swapped;
	private static ParameterTexture table;

	private HighlightOutlines() {
	}

	private static RenderPipeline pipeline(String name, String define, boolean composite) {
		BindGroupLayout.Builder samplers = BindGroupLayout.builder().withSampler("Sampler1");
		if (composite) {
			samplers.withSampler("Sampler2").withSampler("Sampler3").withSampler("Sampler4");
		}
		return ModPipelines.register(
			RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
				.withLocation(Lumio.id("pipeline/" + name))
				.withVertexShader(Lumio.id("core/glass_blit"))
				.withFragmentShader(Lumio.id("core/highlight_outline"))
				.withShaderDefine(define)
				.withBindGroupLayout(samplers.build())
				.withCull(false)
				.withColorTargetState(composite ? new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
					: new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL))
				.build());
	}

	/** The game's outline pipeline (its snippet, its vertex shader, its targets) with a fragment shader that leaves out Lumio's pixels behind the world. */
	private static RenderPipeline silhouette(String name, boolean cull) {
		return ModPipelines.register(
			RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
				.withLocation(Lumio.id("pipeline/" + name))
				.withFragmentShader(Lumio.id("core/highlight_silhouette"))
				.withBindGroupLayout(BindGroupLayout.builder().withSampler("Sampler1").build())
				.withCull(cull)
				.build());
	}

	/** A new frame: nothing asked yet, no silhouettes drawn yet. */
	public static void newFrame() {
		frame.reset();
		usableKnown = false;
	}

	/**
	 * @return whether Lumio's outline can be drawn in this frame. While it cannot (a pipeline did not compile), an entity that asks for it is not outlined
	 *         at all: the game's own glow would show it through walls
	 */
	public static boolean usable() {
		if (!usableKnown) {
			usableKnown = true;
			usable = ModPipelines.usable(COVER) && ModPipelines.usable(GROW) && ModPipelines.usable(ACROSS) && ModPipelines.usable(COMPOSITE)
				&& ModPipelines.usable(SILHOUETTE_CULL) && ModPipelines.usable(SILHOUETTE_NO_CULL);
		}
		return usable;
	}

	/**
	 * The game gives an entity it extracts for this frame its outline color: with Lumio's outline, the code of its slot in this frame's table, which
	 * keeps its own color; and the line and glow it asks for (the widest asked are kept).
	 *
	 * @return the color to draw the entity with into the outline target; its own color when the table is full
	 */
	public static int code(Entity entity, int color, float lineWidth, float glowWidth) {
		return frame.code(entity.getId(), color, lineWidth, glowWidth);
	}

	/** @return whether this frame's outlines are Lumio's: asked for by an entity the frame extracted, and all of its pipelines usable */
	public static boolean active() {
		return frame.asked() && usable();
	}

	/** The game is about to draw its outline target: whether it draws silhouettes into it anew in this frame. */
	public static void silhouettes(boolean drawn) {
		frame.silhouettes(drawn);
	}

	/** @return whether Lumio lays its outline over the screen in this frame: asked for, and the game drew this frame's silhouettes */
	public static boolean drawsThisFrame() {
		return frame.lays() && usable();
	}

	/**
	 * @return the pipeline to draw a part of the outline target with: in a frame with Lumio's outline, the game's outline pipelines become the ones that
	 *         test Lumio's silhouettes against the world's depth; any other pipeline stays
	 */
	public static RenderPipeline silhouettePipeline(RenderPipeline pipeline) {
		swapped = false;
		if (!active()) {
			return pipeline;
		}
		if (pipeline == RenderPipelines.OUTLINE_CULL) {
			swapped = true;
			return SILHOUETTE_CULL;
		}
		if (pipeline == RenderPipelines.OUTLINE_NO_CULL) {
			swapped = true;
			return SILHOUETTE_NO_CULL;
		}
		return pipeline;
	}

	/** Just before the draw: a silhouette pipeline put in place of the game's reads the world's depth, which is complete by now. */
	public static void beforeSilhouetteDraw(RenderPass pass) {
		if (swapped) {
			swapped = false;
			pass.bindTexture(SCENE_DEPTH, Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView(),
				RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
		}
	}

	/** Lays the outlines of the silhouettes in the game's outline target over the screen. */
	public static void draw(RenderTarget outline, RenderTarget main) {
		DebugHooks.passBegin(DebugPass.HIGHLIGHTS);
		try {
			drawPasses(outline, main);
		} finally {
			DebugHooks.passEnd(DebugPass.HIGHLIGHTS);
		}
	}

	private static void drawPasses(RenderTarget outline, RenderTarget main) {
		if (RenderPasses.blocks("the outlines")) {
			return;
		}
		ensureTargets(main);
		float width = frame.width();
		float glow = frame.glow();
		int reach = (int) Math.ceil(width + glow) + 1;
		int growTiles = (reach + TILE - 1) / TILE;
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(IDENTITY);
		GpuBuffer quad = quad(Math.round(width * WIDTH_STEPS), Math.round(glow * GLOW_STEPS), reach, growTiles);
		writeTable();
		GpuTextureView silhouettes = outline.getColorTextureView();
		GpuTextureView grown = targets[GROWN_TARGET].getColorTextureView();
		// where silhouettes are, coarse; that grown by the reach; the nearest silhouette across; then down, and the line and glow laid over the screen
		pass(encoder, targets[COVER_TARGET].getColorTextureView(), COVER, quad, transform, indices, PASS_SAMPLERS, silhouettes);
		pass(encoder, grown, GROW, quad, transform, indices, PASS_SAMPLERS, targets[COVER_TARGET].getColorTextureView());
		pass(encoder, targets[ACROSS_TARGET].getColorTextureView(), ACROSS, quad, transform, indices, PASS_SAMPLERS, silhouettes, grown);
		pass(encoder, main.getColorTextureView(), COMPOSITE, quad, transform, indices, COMPOSITE_SAMPLERS, targets[ACROSS_TARGET].getColorTextureView(), silhouettes,
			table.view(), main.getDepthTextureView(), grown);
	}

	/** One pass over the whole target; the textures are bound as Sampler0 and on, the last one again for any sampler the pipeline has beyond them. */
	private static void pass(CommandEncoder encoder, GpuTextureView into, RenderPipeline pipeline, GpuBuffer quad, GpuBufferSlice transform,
		RenderSystem.AutoStorageIndexBuffer indices, int samplers, GpuTextureView... textures) {
		var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
		try (RenderPass pass = encoder.createRenderPass(NAME, into, Optional.empty())) {
			pass.setPipeline(pipeline);
			RenderSystem.bindDefaultUniforms(pass);
			pass.setUniform("DynamicTransforms", transform);
			for (int i = 0; i < samplers; i++) {
				pass.bindTexture(SAMPLER_NAMES[i], textures[Math.min(i, textures.length - 1)], nearest);
			}
			pass.setVertexBuffer(0, quad.slice());
			pass.setIndexBuffer(indices.getBuffer(6), indices.type());
			pass.drawIndexed(6, 1, 0, 0, 0);
		}
	}

	/** Each slot's color, one texel each. */
	private static void writeTable() {
		if (table == null) {
			table = new ParameterTexture("highlight_table", HighlightFrame.MOST_SLOTS);
		}
		for (int i = 0; i < frame.slots(); i++) {
			int color = frame.color(i);
			table.set(i, color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, 255);
		}
		table.upload();
	}

	private static void ensureTargets(RenderTarget main) {
		int coarseWidth = (main.width + TILE - 1) / TILE;
		int coarseHeight = (main.height + TILE - 1) / TILE;
		if (targets[ACROSS_TARGET] != null && targets[ACROSS_TARGET].width == main.width && targets[ACROSS_TARGET].height == main.height) {
			return;
		}
		for (TextureTarget target : targets) {
			if (target != null) {
				target.destroyBuffers();
			}
		}
		targets[COVER_TARGET] = new TextureTarget("Lumio highlight cover", coarseWidth, coarseHeight, false, GpuFormat.RGBA16_FLOAT);
		targets[GROWN_TARGET] = new TextureTarget("Lumio highlight grown", coarseWidth, coarseHeight, false, GpuFormat.RGBA16_FLOAT);
		targets[ACROSS_TARGET] = new TextureTarget("Lumio highlight across", main.width, main.height, false, GpuFormat.RGBA16_FLOAT);
	}

	/** @return a quad over the whole target with the line width, the glow, the reach and the grown tiles in its color, as the shader takes them */
	private static GpuBuffer quad(int red, int green, int blue, int alpha) {
		int key = (red & 0xFF) << 24 | (green & 0xFF) << 16 | (blue & 0xFF) << 8 | alpha & 0xFF;
		// looked up without a lambda or a boxed key: this runs for every pass, every frame
		GpuBuffer quad = quads.get(key);
		if (quad == null) {
			quad = FullQuads.create("Lumio highlight quad", (alpha & 0xFF) << 24 | (blue & 0xFF) << 16 | (green & 0xFF) << 8 | red & 0xFF);
			quads.put(key, quad);
		}
		return quad;
	}
}
