package dev.tim1337.lumio.mixin.render;

import dev.tim1337.lumio.addon.Addons;
import dev.tim1337.lumio.api.EntityHighlighter;
import dev.tim1337.lumio.render.HighlightOutlines;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * The game's glowing outline for the entities the add-ons outline ({@link EntityHighlighter}). Asked for every entity in every frame, and not only by the
 * game (Sodium's culling asks it of every entity before the frustum test): it only answers. Whether a frame's outline is Lumio's is asked where the
 * entity gets its outline color ({@link EntityTeamColorMixin}), for an entity the frame extracts. Without add-ons the loop over an empty array is all it
 * costs.
 */
@Mixin(Minecraft.class)
public abstract class EntityGlowMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void lumio$addonGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		EntityHighlighter[] highlighters = Addons.highlighters();
		if (highlighters.length == 0) {
			return;
		}
		// an entity that went, or whose death animation began, is not drawn as itself any more: it carries no outline of an add-on
		if (entity.isRemoved() || entity instanceof LivingEntity living && living.deathTime > 0) {
			return;
		}
		for (EntityHighlighter highlighter : highlighters) {
			if (highlighter.glows(entity)) {
				// Lumio's outline never falls back to the game's, which shows through walls: without it (a pipeline did not compile) no outline at all
				if (highlighter.outlineWidth(entity) > 0f && !HighlightOutlines.usable()) {
					return;
				}
				cir.setReturnValue(true);
				return;
			}
		}
	}
}
