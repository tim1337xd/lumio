package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.render.HighlightOutlines;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lumio's silhouettes tested against the world's depth: in a frame with Lumio's outline ({@link HighlightOutlines}), the game's outline pipelines
 * are drawn as Lumio's, which leave out the pixels of a highlighted entity that the world hides and keep every other silhouette as it is. The game
 * draws its outline target through here, model by model; every other draw (and every draw in a frame without Lumio's outline) stays the game's.
 */
@Mixin(PreparedRenderType.class)
public abstract class OutlinePipelineMixin {
	//#if 26.3
	//$ @WrapOperation(method = "draw", at = @At(value = "INVOKE",
	//$ 	target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
	//$ private com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline lumio$silhouettePipeline(RenderPipeline pipeline,
	//$ 	Operation<com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline> original) {
	//$ 	return original.call(HighlightOutlines.silhouettePipeline(pipeline));
	//$ }
	//#else
	@WrapOperation(method = "drawFromBuffer(Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;III)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
	private void lumio$silhouettePipeline(RenderPass pass, RenderPipeline pipeline, Operation<Void> original) {
		original.call(pass, HighlightOutlines.silhouettePipeline(pipeline));
	}
	//#endif

	/** The world's depth for Lumio's silhouette pipeline, bound after the game bound the draw's own textures. */
	//#if 26.3
	//$ @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIIII)V"))
	//#else
	@WrapOperation(method = "drawFromBuffer(Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;III)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIIII)V"))
	//#endif
	private void lumio$sceneDepth(RenderPass pass, int indexCount, int instanceCount, int firstIndex, int baseVertex, int firstInstance,
		Operation<Void> original) {
		HighlightOutlines.beforeSilhouetteDraw(pass);
		original.call(pass, indexCount, instanceCount, firstIndex, baseVertex, firstInstance);
	}
}
