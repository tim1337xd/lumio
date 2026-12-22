package dev.tim1337.lumio.mixin.world;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.features.visual.world.cinematic.CinematicCameraFeature;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.Camera;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The cinematic camera's field of view. Other mods change the game's as well (Zoomify's zoom), so nothing here ends the method early, and with the film
 * off the value passes through as it is. Applied after the other mods' mixins (their priority is 1000 unless they say otherwise), so that a running film
 * has the last word and a zoom does not change its shots.
 */
@Mixin(value = Camera.class, priority = 1500)
public abstract class CameraFovMixin {
	/** The game's own field of view, taken before any mod changes what the method returns: a film that starts while zoomed in does not take the zoom for it. */
	@ModifyExpressionValue(method = "calculateFov", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;modifyFovBasedOnDeathOrFluid(FF)F"))
	private float lumio$gameFov(float game) {
		CinematicCameraFeature cinematic = ModFeatures.CINEMATIC;
		if (cinematic != null) {
			cinematic.gameFov(game);
		}
		return game;
	}

	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float lumio$fov(float original) {
		CinematicCameraFeature cinematic = ModFeatures.CINEMATIC;
		return cinematic != null ? cinematic.fovOr(original) : original;
	}
}
