package dev.tim1337.lumio.render;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * The quads the mod draws through walls (waypoint markers, beams and lines, the add-on's markers): the game's see-through text type with the
 * mod's white texture, which has no depth test. The game would draw them with the translucent features, before the translucent terrain, so a
 * see-through block in front (leaves of a pack with half see-through pixels, glass, water) was drawn over them (2026-11-28); with improved
 * transparency the type has no pipelines for that step at all. They go into the step drawn last instead, after all terrain in both modes.
 */
public final class SeeThroughSubmits {
	private static RenderType type;

	private SeeThroughSubmits() {
	}

	/** @return whether quads of this type are the mod's see-through ones; the game keeps one instance per texture */
	public static boolean ours(RenderType renderType) {
		if (type == null) {
			type = RenderTypes.textSeeThrough(FileTexture.WHITE);
		}
		return renderType == type;
	}
}
