package dev.tim1337.lumio.api.experimental.draw;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

import org.joml.Vector3fc;

/**
 * Labels that stand at a place in the world, like the game's name tags: they have a fixed size in the world, so they get smaller as the player moves away, and fade out
 * where their text would be too small to read. The place is worked out on the screen and the label is drawn with the HUD, so it always faces the player. What a label
 * shows, and whether the player can see it, is up to its feature: a label is never shown through a wall.
 */
public final class WorldLabel {
	/** What {@link #project} fills in: x and y in GUI pixels, how large a GUI pixel of the label is there, and how much of it shows. */
	public static final int PLACE_VALUES = 4;
	public static final int X = 0;
	public static final int Y = 1;
	public static final int SIZE = 2;
	public static final int FADE = 3;
	/** A point closer than this in front of the camera, in blocks, counts as behind it. */
	public static final double NEAR = 0.2;
	/** How large a GUI pixel of a label is in the world, in blocks: a card reads well from 3 to 8 blocks away, and a name tag's pixel is 0.025. */
	private static final double BLOCKS_PER_PIXEL = 0.02;
	/** It stops growing this close, in blocks, so that standing in a mob does not fill the screen with its label. */
	private static final double NEAREST_BLOCKS = 2.0;
	/** How tall small text is, in the label's GUI pixels. */
	private static final float TEXT_PIXELS = TextScale.SMALL * 8f;
	/** How tall the text is on the screen, in screen pixels, where the label starts to fade, and where it has gone. */
	private static final float FADE_FROM_PIXELS = 8f;
	private static final float GONE_AT_PIXELS = 6f;
	private static final float SHOWN = 0.01f;

	private WorldLabel() {
	}

	/**
	 * Finds where a place in the world is on the screen, and how large a label is there.
	 *
	 * @param out receives {@link #PLACE_VALUES} numbers: {@link #X}, {@link #Y}, {@link #SIZE} and {@link #FADE}
	 * @return false when it is behind the camera, or too far away for its label to show
	 */
	public static boolean project(Minecraft client, double x, double y, double z, float[] out) {
		return project(client, x, y, z, 1f, out);
	}

	/** Same, for a label with a size of its own on top of the distance. */
	public static boolean project(Minecraft client, double x, double y, double z, float ownSize, float[] out) {
		double ahead = place(client, x, y, z, out);
		if (ahead < NEAR) {
			return false;
		}
		float size = size(ahead, client.getWindow().getGuiScaledHeight(), client.options.fov().get()) * ownSize;
		out[FADE] = fade(size, client.getWindow().getGuiScale());
		out[SIZE] = fontSize(size, client.getWindow().getGuiScale());
		return out[FADE] >= SHOWN;
	}

	/**
	 * @param size     how large a label's GUI pixel would be drawn, in GUI pixels
	 * @param guiScale screen pixels per GUI pixel
	 * @return the size for the font text is drawn in now: Lumio's font scales smoothly; the game's pixel font is sharp only at a whole number of
	 *     screen pixels per label pixel, so its size steps to the nearest one, never below one. A label that sets its own size after
	 *     {@link #place} passes it through this before it measures or places anything.
	 */
	public static float fontSize(float size, double guiScale) {
		return Draw.pixelFont() ? wholeStep(size, guiScale) : size;
	}

	/** @return the size at the nearest whole number of screen pixels per label pixel, at least one */
	static float wholeStep(float size, double guiScale) {
		return (float) (Math.max(1, Math.round(size * guiScale)) / guiScale);
	}

	/**
	 * Measures text as a label at this place draws it: from now until {@link #measured} the canvas measures at the label's size, as
	 * {@link #draw} draws it (the font built for that size, the pixel font's whole-pixel size), so a width measured here is the drawn one. A width
	 * measured outside differs, most in the pixel font, and the label would not be centered on its place.
	 *
	 * @return the zoom before, for {@link #measured}
	 */
	public static float measuring(float[] place) {
		float before = Draw.zoom();
		Draw.setZoom(before * place[SIZE]);
		return before;
	}

	/** Ends {@link #measuring}: gives the zoom from before back. */
	public static void measured(float zoomBefore) {
		Draw.setZoom(zoomBefore);
	}

	/**
	 * Finds where a place in the world is on the screen, without a label's size or fade: for marks that keep a size of their own, such as
	 * waypoints.
	 *
	 * @param out receives {@link #X} and {@link #Y}, in GUI pixels
	 * @return how far the place is in front of the camera, in blocks; less than {@link #NEAR} (or negative) when it is behind it
	 */
	public static double place(Minecraft client, double x, double y, double z, float[] out) {
		Camera camera = client.gameRenderer.mainCamera();
		var eye = camera.position();
		double dx = x - eye.x;
		double dy = y - eye.y;
		double dz = z - eye.z;
		Vector3fc forward = camera.forwardVector();
		Vector3fc up = camera.upVector();
		Vector3fc left = camera.leftVector();
		double ahead = dx * forward.x() + dy * forward.y() + dz * forward.z();
		if (ahead < NEAR) {
			return ahead;
		}
		int width = client.getWindow().getGuiScaledWidth();
		int height = client.getWindow().getGuiScaledHeight();
		double tan = Math.tan(Math.toRadians(client.options.fov().get()) / 2.0);
		double aspect = width / (double) Math.max(1, height);
		double across = -(dx * left.x() + dy * left.y() + dz * left.z()) / ahead / (tan * aspect);
		double upward = (dx * up.x() + dy * up.y() + dz * up.z()) / ahead / tan;
		out[X] = (float) (width / 2.0 * (1.0 + across));
		out[Y] = (float) (height / 2.0 * (1.0 - upward));
		return ahead;
	}

	/**
	 * @param ahead  how far the place is in front of the camera, in blocks
	 * @param height the height of the screen, in GUI pixels
	 * @param fov    the camera's field of view, in degrees
	 * @return how large a label's GUI pixel is drawn there, in GUI pixels
	 */
	static float size(double ahead, int height, double fov) {
		double blocksOnScreen = 2.0 * Math.max(ahead, NEAREST_BLOCKS) * Math.tan(Math.toRadians(fov) / 2.0);
		return (float) (BLOCKS_PER_PIXEL * height / blocksOnScreen);
	}

	/**
	 * @param size     how large a label's GUI pixel is drawn, in GUI pixels
	 * @param guiScale screen pixels per GUI pixel
	 * @return how much of a label shows: all of it while its text can be read, and soft towards where it cannot
	 */
	static float fade(float size, double guiScale) {
		float textOnScreen = TEXT_PIXELS * size * (float) guiScale;
		float share = Mth.clamp((textOnScreen - GONE_AT_PIXELS) / (FADE_FROM_PIXELS - GONE_AT_PIXELS), 0f, 1f);
		return share * share * (3f - 2f * share);
	}

	/**
	 * Draws a label at a place from {@link #project}, standing on it and centered: scaled, with its text built for that size so it stays sharp, and faded.
	 *
	 * @param width   the label's width, in its GUI pixels
	 * @param height  its height, up to where it stands on the place
	 * @param opacity its own opacity, from 0 to 1, besides the fade with distance
	 * @param content draws the label with its top left at 0, 0
	 */
	public static void draw(GuiGraphicsExtractor graphics, float[] place, float width, float height, float opacity, Runnable content) {
		var pose = graphics.pose();
		pose.pushMatrix();
		// screen pixels per unit of the pose: the GUI scale, times the menu's zoom where a label is drawn in a menu (a setting's preview)
		double guiScale = Minecraft.getInstance().getWindow().getGuiScale() * Draw.zoom();
		float size = fontSize(place[SIZE], guiScale);
		// a label starts on a whole screen pixel, in either font: its letters take whole rows and columns of the font's texture, so they move by whole pixels
		// anyway, and half way between two pixels they lose a row or a column ("109 m" without its top, 2026-12-04)
		float left = wholePixel(place[X] - width * size / 2f, guiScale);
		float top = wholePixel(place[Y] - height * size, guiScale);
		pose.translate(left, top);
		pose.scale(size, size);
		float alphaBefore = Draw.alpha();
		float zoomBefore = Draw.zoom();
		Draw.setAlpha(alphaBefore * opacity * place[FADE]);
		Draw.setZoom(zoomBefore * size);
		try {
			content.run();
		} finally {
			Draw.setZoom(zoomBefore);
			Draw.setAlpha(alphaBefore);
			pose.popMatrix();
		}
	}

	/** @return the place, in GUI pixels, moved to the nearest whole screen pixel */
	static float wholePixel(float guiPixels, double guiScale) {
		return (float) (Math.round(guiPixels * guiScale) / guiScale);
	}
}
