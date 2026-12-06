package dev.tim1337.lumio.features.waypoints;

import dev.tim1337.lumio.api.experimental.draw.Draw;
import dev.tim1337.lumio.api.experimental.waypoint.WaypointLook;
import dev.tim1337.lumio.api.experimental.waypoint.WaypointStyle;
import dev.tim1337.lumio.render.EchoLines;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.joml.Vector3fc;

/**
 * An add-on's whole-block marker (the Diana markers, the corpses), seen through walls: the real block at its real size, near and far (2026-12-04). A filled box
 * with a brighter outline inside its edges and, up close, a soft glow. Where the block is only a few pixels large the outline would be thinner than a pixel and
 * flicker, so the box turns into one even, strong color there, every pixel of it drawn once; nothing is drawn outside the block's edges. What makes a far one
 * findable is its label and its beam.
 */
final class BlockMarker {
	static final float FILL_OPACITY = 0.28f;
	static final float OUTLINE_OPACITY = 0.9f;
	static final float GLOW_OPACITY = 0.14f;
	/** How much brighter than the marker's color the outline is. */
	static final float OUTLINE_BRIGHTER = 0.35f;
	static final float GLOW_PIXELS = 7f;
	/** The outline is at most this share of the block's side on the screen; the glow fades out between these sides, in pixels at 1080 lines. */
	private static final float OUTLINE_SHARE = 0.15f;
	private static final float GLOW_GONE_PIXELS = 16f;
	private static final float GLOW_FULL_PIXELS = 32f;
	/** From the first side on the box turns into one even color, which it is at the second: there its outline gets thinner than a pixel. In the window's pixels. */
	private static final float EVEN_FROM_PIXELS = 10f;
	private static final float EVEN_AT_PIXELS = 6.5f;
	/** How strong the even color of a faint marker is, against the others'. */
	private static final float FAINT_EVEN = 0.6f;
	/** From a block's middle to its corner. */
	private static final float TO_CORNER_BLOCKS = 0.87f;
	private static final float LEAST_AHEAD_BLOCKS = 0.5f;

	private BlockMarker() {
	}

	/**
	 * @param x          the block's middle, relative to the camera, and y and z likewise
	 * @param strength   how strong its fill and outline are: 1 for the usual, more for a find, less for a faint place
	 * @param lesser     a guess's other candidate: its outline lies on the block's edges, and it stays a box with an outline at any size
	 * @param forward    where the camera looks
	 * @param pixelAngle the size of a pixel at 1080 lines at a distance of one block
	 * @param lines      the window's height, in its pixels
	 */
	static void draw(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int rgb, float opacity, float strength, boolean lesser,
		Vector3fc forward, float pixelAngle, int lines, WaypointStyle style) {
		float ahead = Math.max(LEAST_AHEAD_BLOCKS, x * forward.x() + y * forward.y() + z * forward.z());
		float side = 1f / (ahead * pixelAngle);
		float even = lesser ? 0f : even(side * lines / EchoLines.REFERENCE_LINES);
		int bright = Draw.mix(0xFF000000 | rgb, 0xFFFFFFFF, OUTLINE_BRIGHTER) & 0xFFFFFF;
		float fill = style.fillOpacity(Math.min(1f, FILL_OPACITY * strength) * opacity);
		float line = Math.min(1f, OUTLINE_OPACITY * Math.max(1f, strength)) * opacity;
		float linePixels = Math.min(style.lineWidth() * Math.min(1f, strength), side * OUTLINE_SHARE);
		float evenFill = strength < 1f ? line * FAINT_EVEN : line;
		box(pose, consumer, x, y, z, 0.5f, Draw.mix(0xFF000000 | rgb, 0xFF000000 | bright, even) & 0xFFFFFF, fill + (evenFill - fill) * even);
		float glow = glow(side);
		if (strength >= 1f && glow > 0.01f) {
			outline(pose, consumer, x, y, z, 0.5f, rgb, GLOW_OPACITY * strength * glow * opacity, pixelAngle,
				GLOW_PIXELS * style.lineWidth() / WaypointStyle.DEFAULT_LINE_WIDTH);
		}
		if (even < 0.99f) {
			// moved in by half its width, so its outer side is the block's edge
			float distance = (float) Math.sqrt(x * x + y * y + z * z);
			float inside = lesser ? 0f : Math.min(0.5f, linePixels / 2f * pixelAngle * (distance + TO_CORNER_BLOCKS));
			outline(pose, consumer, x, y, z, 0.5f - inside, bright, line * (1f - even), pixelAngle, linePixels);
		}
	}

	private static void box(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float half, int rgb, float opacity) {
		WaypointLook.boxAt(pose, consumer, x - half, y - half, z - half, x + half, y + half, z + half, rgb, opacity);
	}

	private static void outline(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float half, int rgb, float opacity, float pixelAngle,
		float widthPixels) {
		WaypointLook.outlineAt(pose, consumer, x - half, y - half, z - half, x + half, y + half, z + half, rgb, opacity, pixelAngle, widthPixels);
	}

	/** @return how much of the box is the one even color, by its side in the window's pixels: 0 on a large block, 1 on a tiny one, eased between */
	private static float even(float side) {
		float t = Math.clamp((EVEN_FROM_PIXELS - side) / (EVEN_FROM_PIXELS - EVEN_AT_PIXELS), 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** @return how much of the glow shows: none on a small block, all on a large one */
	private static float glow(float side) {
		return Math.clamp((side - GLOW_GONE_PIXELS) / (GLOW_FULL_PIXELS - GLOW_GONE_PIXELS), 0f, 1f);
	}
}
