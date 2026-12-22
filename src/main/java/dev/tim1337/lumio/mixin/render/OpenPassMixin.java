package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.render.RenderPasses;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;

/** Counts the open render passes for {@link RenderPasses}: each encoder of 26.2 only knows its own. 26.3 has one encoder that tells it, so this is not there. */
@Mixin(CommandEncoder.class)
public abstract class OpenPassMixin {
	@Inject(method = "createRenderPass(Lcom/mojang/blaze3d/systems/RenderPassDescriptor;)Lcom/mojang/blaze3d/systems/RenderPass;", at = @At("RETURN"))
	private void lumio$passOpened(CallbackInfoReturnable<RenderPass> ci) {
		RenderPasses.opened();
	}

	@Inject(method = "submitRenderPass", at = @At("HEAD"))
	private void lumio$passClosed(CallbackInfo ci) {
		RenderPasses.closed();
	}
}
