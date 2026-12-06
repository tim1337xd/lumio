package dev.tim1337.lumio.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3: the mod's see-through quads ({@link dev.tim1337.lumio.render.SeeThroughSubmits}) go into the game's see-through step, which it draws after
 * all terrain (the translucent too) in Fancy and Fabulous alike, as it does for name tags seen through walls; every other custom geometry stays
 * where the game puts it. Exits after one identity check. On 26.2 nothing changes.
 */
@Mixin(SubmitNodeCollection.class)
public abstract class SeeThroughSubmitMixin {
	//#if 26.3
	//$ @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final public net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase seeThrough;
	//#endif

	@Inject(method = "submitCustomGeometry", at = @At("HEAD"), cancellable = true)
	private void lumio$seeThroughLast(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer, CallbackInfo ci) {
		//#if 26.3
		//$ if (dev.tim1337.lumio.render.SeeThroughSubmits.ours(type)) {
		//$ 	// the record is a sorted submit too here (CustomSubmitSortedMixin), so the see-through step takes it
		//$ 	seeThrough.submit((net.minecraft.client.renderer.feature.submit.TranslucentSubmit) (Object) new net.minecraft.client.renderer.feature.CustomFeatureRenderer.Submit(pose.last().copy(), type, renderer));
		//$ 	ci.cancel();
		//$ }
		//#endif
	}
}
