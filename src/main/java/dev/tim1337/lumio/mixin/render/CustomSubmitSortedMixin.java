package dev.tim1337.lumio.mixin.render;

import net.minecraft.client.renderer.feature.CustomFeatureRenderer;

import org.spongepowered.asm.mixin.Mixin;

/**
 * 26.3: a custom geometry submit counts as a sorted one, so the game's see-through step can take the mod's see-through quads
 * ({@link SeeThroughSubmitMixin}); the game itself never puts one there. Their order among each other does not matter: they have no depth test
 * and lie over everything anyway. On 26.2 nothing changes.
 */
@Mixin(CustomFeatureRenderer.Submit.class)
public abstract class CustomSubmitSortedMixin
	//#if 26.3
	//$ implements net.minecraft.client.renderer.feature.submit.TranslucentSubmit
	//#endif
{
	//#if 26.3
	//$ @Override
	//$ public float distanceToCameraSq() {
	//$ 	return 0f;
	//$ }
	//#endif
}
