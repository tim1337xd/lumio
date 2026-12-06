package dev.tim1337.lumio.api.experimental.waypoint;

import dev.tim1337.lumio.api.draw.Canvas;
import dev.tim1337.lumio.api.experimental.draw.Draw;
import dev.tim1337.lumio.api.experimental.draw.Radius;
import dev.tim1337.lumio.api.experimental.draw.TextScale;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * How a waypoint looks, shared by every kind of waypoint so they all look alike: a soft beam of light standing on the block, a filled box with a
 * crisp outline around the block, a ring on the ground, a dotted line to the next point, and a label pill with its number, name and distance. The world parts are quads in one color with their own
 * opacity, for the game's translucent quads (or, through walls, its see-through quads); the label is drawn with the HUD at the place's screen
 * position.
 */
public final class WaypointLook {
	/** How the label of a point is drawn. */
	public enum State {
		/** The next point of a route: bright, with a ring in its color. */
		NEXT,
		/** A point that shows. */
		SHOWN,
		/** A point of a route that comes later: dim. */
		LATER,
		/** A point of a route already reached: dim, with "done" for its distance. */
		DONE
	}

	/** How high the beam reaches above the block, in blocks. */
	public static final float BEAM_HEIGHT = 80f;
	/** The beam's bright core and its soft halo: half their widths, in blocks. */
	private static final float CORE_HALF_WIDTH = 0.06f;
	private static final float HALO_HALF_WIDTH = 0.32f;
	private static final float CORE_OPACITY = 0.8f;
	private static final float HALO_OPACITY = 0.28f;
	/**
	 * The add-on's beam (2026-12-01): a slim column about a fifth of a block across, never thinner on the screen than 2 pixels nor wider than 6 at
	 * 1080 lines, whatever the distance; the middle half of its width is solid, the rest a soft edge fading to clear on each side.
	 */
	private static final float SLIM_WIDTH_BLOCKS = 0.2f;
	private static final float SLIM_LEAST_PIXELS = 2f;
	private static final float SLIM_MOST_PIXELS = 6f;
	private static final float SLIM_CORE_SHARE = 0.5f;
	/** The share of the slim beam's height that is solid; above it fades out. */
	private static final float SLIM_SOLID_SHARE = 0.45f;
	/**
	 * The beam of a place another player posted (2026-12-02, a shared rare mob): thicker than the slim one, about a third of a block across and
	 * between 3 and 8 pixels on the screen at 1080 lines, with a soft glow this many times as wide around it, this strong.
	 */
	private static final float STRONG_WIDTH_BLOCKS = 0.32f;
	private static final float STRONG_LEAST_PIXELS = 3f;
	private static final float STRONG_MOST_PIXELS = 8f;
	private static final float STRONG_GLOW_WIDTH = 3f;
	private static final float STRONG_GLOW_OPACITY = 0.22f;
	/** How far the box stands out of the block, in blocks. */
	private static final float BOX_GROW = 0.004f;
	/** The share of the way to the camera the box and its lines are pulled by: the same place on the screen, in front of the block. */
	private static final float TOWARDS_CAMERA = 0.004f;
	/** The ground ring: how wide its band is, how many pieces its circle has and how far above the ground it lies, in blocks. */
	private static final float RING_WIDTH = 0.07f;
	private static final int RING_PIECES = 40;
	private static final float RING_LIFT = 0.02f;
	private static final float[] RING_COS = new float[RING_PIECES + 1];
	private static final float[] RING_SIN = new float[RING_PIECES + 1];

	static {
		for (int i = 0; i <= RING_PIECES; i++) {
			RING_COS[i] = (float) Math.cos(Math.PI * 2 * i / RING_PIECES);
			RING_SIN[i] = (float) Math.sin(Math.PI * 2 * i / RING_PIECES);
		}
	}
	/** The dotted line: the space between dots and half a dot's size, in blocks. */
	private static final float DOT_STEP = 0.7f;
	private static final float DOT_HALF = 0.05f;
	private static final int MOST_DOTS = 400;
	/** The game's full light, so the quads are as bright where the vertex format has light as where it has none. */
	private static final int FULL_LIGHT = 0xF000F0;
	/** Labels shrink from this distance on, in blocks, down to their least size at the far one. */
	private static final double FULL_SIZE_BLOCKS = 8.0;
	private static final double LEAST_SIZE_BLOCKS = 128.0;
	private static final float LEAST_SIZE = 0.65f;
	/** The label's sizes, in its GUI pixels. */
	private static final int LABEL_HEIGHT = 14;
	private static final int LABEL_PAD = 4;
	private static final int NUMBER = 10;
	private static final float DIM = 0.5f;
	/** The plain label: its height and padding, the gap before the distance, and its shadow, a crisp drop of whole screen pixels (2026-12-02). */
	private static final int PLAIN_HEIGHT = 14;
	private static final int PLAIN_PAD = 3;
	private static final int PLAIN_GAP = 5;
	private static final float PLAIN_DROP = 0.75f;
	private static final int PLAIN_DROP_COLOR = 0x8C000000;
	/**
	 * Between a label's name and its distance a middle dot ("Guess · 77 m") in the distance's look, in the middle of this room from the end of the
	 * name to the start of the distance, in label pixels: the same in either font (both have the dot). A name that ends with its own dot keeps the
	 * plain gap.
	 */
	private static final String SEPARATOR = "·";
	private static final char SEPARATOR_CHAR = '·';
	private static final float PLAIN_SEPARATOR_ROOM = 10f;
	private static final float BOXED_SEPARATOR_ROOM = 8f;
	private static final int BOXED_GAP = 4;
	/** How tall the game font's glyphs are, descenders included, in GUI pixels at the body size. */
	private static final float GLYPH_PIXELS = 8f;
	/** The kinds of label {@link #drawnBox} knows: with a background, plain, and with an icon. */
	public static final int INK_BOXED = 0;
	public static final int INK_PLAIN = 1;
	public static final int INK_ICON = 2;
	/** The icon label's tile: its least side, in GUI pixels, and how far the icon stands in from its edge, as a share of the side. */
	private static final int ICON_LEAST = 8;
	private static final float ICON_INSET = 0.18f;

	private WaypointLook() {
	}

	/**
	 * Adds a beam standing on a block: a bright core and a soft halo, turned to the camera, fading towards the top.
	 *
	 * @param x       the middle of the block, relative to the camera
	 * @param y       the bottom of the block, relative to the camera
	 * @param z       the middle of the block, relative to the camera
	 * @param opacity the beam's opacity, from 0 to 1
	 */
	public static void beam(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int rgb, float opacity) {
		beam(pose, consumer, x, y, z, rgb, opacity, BEAM_HEIGHT);
	}

	/** Adds a beam as {@link #beam(PoseStack.Pose, VertexConsumer, float, float, float, int, float)}, reaching {@code height} blocks above the block. */
	public static void beam(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int rgb, float opacity, float height) {
		// across the beam: level, at a right angle to the way from the camera
		float length = (float) Math.sqrt(x * x + z * z);
		float sideX = length < 1e-4f ? 1f : -z / length;
		float sideZ = length < 1e-4f ? 0f : x / length;
		float top = y + height;
		int core = argb(rgb, CORE_OPACITY * opacity);
		int halo = argb(rgb, HALO_OPACITY * opacity);
		int clear = argb(rgb, 0f);
		ribbon(pose, consumer, x, y, z, top, sideX, sideZ, HALO_HALF_WIDTH, halo, clear);
		ribbon(pose, consumer, x, y, z, top, sideX, sideZ, CORE_HALF_WIDTH, core, argb(rgb, CORE_OPACITY * opacity * 0.3f));
	}

	/**
	 * Adds one clean beam standing on a block: a column turned to the camera, so it looks the same from every side, with a solid core and soft edges,
	 * solid in its lower part and fading out toward its top. Slim since 2026-12-01 (before, its core alone was at least 6 pixels wide and each soft
	 * edge 5 more): about a fifth of a block across in the world, kept between 2 and 6 pixels on the screen at 1080 lines at any distance (see
	 * {@link #wideBeamHalfWidth}); used for the Diana burrow guess and the rare mobs shared in party chat.
	 *
	 * @param pixelAngle the angle of one screen pixel at one block, as for {@link #outlineAt}
	 */
	public static void wideBeam(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int rgb, float opacity, float height,
		float pixelAngle) {
		float length = (float) Math.sqrt(x * x + z * z);
		float sideX = length < 1e-4f ? 1f : -z / length;
		float sideZ = length < 1e-4f ? 0f : x / length;
		float half = wideBeamHalfWidth(length, pixelAngle);
		float core = half * SLIM_CORE_SHARE;
		float edge = half - core;
		float solidTop = y + height * SLIM_SOLID_SHARE;
		float alpha = CORE_OPACITY * opacity;
		// the lower part solid, the upper one fading out: each a core with a soft edge on both sides
		column(pose, consumer, x, z, sideX, sideZ, core, edge, y, solidTop, argb(rgb, alpha), argb(rgb, alpha));
		column(pose, consumer, x, z, sideX, sideZ, core, edge, solidTop, y + height, argb(rgb, alpha), argb(rgb, 0f));
	}

	/** One band of the slim beam, from {@code bottom} to {@code top}: the core, and a soft edge on each side fading to clear; one winding throughout. */
	private static void column(PoseStack.Pose pose, VertexConsumer consumer, float x, float z, float sideX, float sideZ, float core, float edge,
		float bottom, float top, int bottomColor, int topColor) {
		int bottomClear = bottomColor & 0x00FFFFFF;
		int topClear = topColor & 0x00FFFFFF;
		float[] across = {-core - edge, -core, core, core + edge};
		int[] bottoms = {bottomClear, bottomColor, bottomColor, bottomClear};
		int[] tops = {topClear, topColor, topColor, topClear};
		for (int i = 0; i < across.length - 1; i++) {
			float ax = x + sideX * across[i];
			float az = z + sideZ * across[i];
			float bx = x + sideX * across[i + 1];
			float bz = z + sideZ * across[i + 1];
			vertex(pose, consumer, ax, bottom, az, bottoms[i]);
			vertex(pose, consumer, bx, bottom, bz, bottoms[i + 1]);
			vertex(pose, consumer, bx, top, bz, tops[i + 1]);
			vertex(pose, consumer, ax, top, az, tops[i]);
		}
	}

	/**
	 * @return how wide the beam of {@link #wideBeam} is at a place this far away (across the ground from the camera), its soft edges included, in
	 *         blocks to each side of its middle: a fifth of a block across, kept between 2 and 6 pixels on the screen at 1080 lines
	 */
	public static float wideBeamHalfWidth(double distance, float pixelAngle) {
		float pixel = (float) Math.max(0.0, distance) * pixelAngle;
		return Math.clamp(SLIM_WIDTH_BLOCKS, SLIM_LEAST_PIXELS * pixel, SLIM_MOST_PIXELS * pixel) / 2f;
	}

	/**
	 * Adds the beam of a place another player posted (a shared rare mob, {@code AddonWaypoints.Look.SHARED}, 2026-12-02): built as {@link #wideBeam},
	 * thicker (see {@link #strongBeamHalfWidth}, still slim: at most 8 pixels at 1080 lines) and with a soft glow in its color around it, so it is
	 * found first among the other markers from afar.
	 */
	public static void strongBeam(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int rgb, float opacity, float height,
		float pixelAngle) {
		float length = (float) Math.sqrt(x * x + z * z);
		float sideX = length < 1e-4f ? 1f : -z / length;
		float sideZ = length < 1e-4f ? 0f : x / length;
		float half = strongBeamHalfWidth(length, pixelAngle);
		float core = half * SLIM_CORE_SHARE;
		float edge = half - core;
		float solidTop = y + height * SLIM_SOLID_SHARE;
		// the glow first, wide and faint, fading to clear from the middle out; then the beam over it
		float glow = half * STRONG_GLOW_WIDTH;
		int glowColor = argb(rgb, STRONG_GLOW_OPACITY * opacity);
		column(pose, consumer, x, z, sideX, sideZ, 0f, glow, y, solidTop, glowColor, glowColor);
		column(pose, consumer, x, z, sideX, sideZ, 0f, glow, solidTop, y + height, glowColor, argb(rgb, 0f));
		float alpha = CORE_OPACITY * opacity;
		column(pose, consumer, x, z, sideX, sideZ, core, edge, y, solidTop, argb(rgb, alpha), argb(rgb, alpha));
		column(pose, consumer, x, z, sideX, sideZ, core, edge, solidTop, y + height, argb(rgb, alpha), argb(rgb, 0f));
	}

	/**
	 * @return how wide the beam of {@link #strongBeam} is this far away, its soft edges included (not its glow), in blocks to each side of its
	 *         middle: about a third of a block across, kept between 3 and 8 pixels on the screen at 1080 lines
	 */
	public static float strongBeamHalfWidth(double distance, float pixelAngle) {
		float pixel = (float) Math.max(0.0, distance) * pixelAngle;
		return Math.clamp(STRONG_WIDTH_BLOCKS, STRONG_LEAST_PIXELS * pixel, STRONG_MOST_PIXELS * pixel) / 2f;
	}

	/** Two quads from the middle out to each side: bright in the middle and at the bottom, clear at the edges and the top. */
	private static void ribbon(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float top, float sideX, float sideZ, float half,
		int middle, int edge) {
		int clearTop = middle & 0x00FFFFFF;
		for (int side = -1; side <= 1; side += 2) {
			float ex = x + sideX * half * side;
			float ez = z + sideZ * half * side;
			vertex(pose, consumer, x, y, z, middle);
			vertex(pose, consumer, ex, y, ez, edge & 0x00FFFFFF);
			vertex(pose, consumer, ex, top, ez, edge & 0x00FFFFFF);
			vertex(pose, consumer, x, top, z, clearTop);
		}
	}

	/**
	 * Adds a filled box around a block: its faces that look at the camera, so no face lies over another and the box is as light from every side.
	 * Coordinates as for {@link #beam}.
	 *
	 * @param opacity the faces' opacity, from 0 to 1
	 */
	public static void box(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int rgb, float opacity) {
		boxAt(pose, consumer, x - 0.5f, y, z - 0.5f, x + 0.5f, y + 1f, z + 0.5f, rgb, opacity);
	}

	/**
	 * Adds a filled box between two corners, relative to the camera, such as one part of a block's shape (a slab, a step of stairs); see {@link #box}.
	 */
	public static void boxAt(PoseStack.Pose pose, VertexConsumer consumer, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int rgb,
		float opacity) {
		int color = argb(rgb, opacity);
		float x0 = minX - BOX_GROW;
		float x1 = maxX + BOX_GROW;
		float y0 = minY - BOX_GROW;
		float y1 = maxY + BOX_GROW;
		float z0 = minZ - BOX_GROW;
		float z1 = maxZ + BOX_GROW;
		// the camera is at 0, 0, 0: a face looks at it when the camera lies on its outer side
		if (x0 > 0) {
			face(pose, consumer, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, color);
		}
		if (x1 < 0) {
			face(pose, consumer, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, color);
		}
		if (y0 > 0) {
			face(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color);
		}
		if (y1 < 0) {
			face(pose, consumer, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, color);
		}
		if (z0 > 0) {
			face(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, color);
		}
		if (z1 < 0) {
			face(pose, consumer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color);
		}
	}

	/**
	 * Adds the outline of a block's box: the edges of its faces that look at the camera, as lines of the same width on the screen at any distance.
	 * Coordinates as for {@link #beam}.
	 *
	 * @param pixelAngle the size of a screen pixel at a distance of one block
	 * @param widthPixels how wide the lines are, in screen pixels
	 */
	public static void outline(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int rgb, float opacity, float pixelAngle,
		float widthPixels) {
		outlineAt(pose, consumer, x - 0.5f, y, z - 0.5f, x + 0.5f, y + 1f, z + 0.5f, rgb, opacity, pixelAngle, widthPixels);
	}

	/** Adds the outline of a box between two corners, relative to the camera; see {@link #outline}. */
	public static void outlineAt(PoseStack.Pose pose, VertexConsumer consumer, float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
		int rgb, float opacity, float pixelAngle, float widthPixels) {
		int color = argb(rgb, opacity);
		float half = pixelAngle * widthPixels / 2f;
		float x0 = minX - BOX_GROW;
		float x1 = maxX + BOX_GROW;
		float y0 = minY - BOX_GROW;
		float y1 = maxY + BOX_GROW;
		float z0 = minZ - BOX_GROW;
		float z1 = maxZ + BOX_GROW;
		boolean west = x0 > 0;
		boolean east = x1 < 0;
		boolean down = y0 > 0;
		boolean up = y1 < 0;
		boolean north = z0 > 0;
		boolean south = z1 < 0;
		// each edge where one of its two faces looks at the camera; through walls the hidden ones would draw a wire frame
		for (int a = 0; a < 2; a++) {
			float ya = a == 0 ? y0 : y1;
			boolean faceY = a == 0 ? down : up;
			for (int b = 0; b < 2; b++) {
				float zb = b == 0 ? z0 : z1;
				float xb = b == 0 ? x0 : x1;
				if (faceY || (b == 0 ? north : south)) {
					edge(pose, consumer, x0, ya, zb, x1, ya, zb, half, color);
				}
				if (faceY || (b == 0 ? west : east)) {
					edge(pose, consumer, xb, ya, z0, xb, ya, z1, half, color);
				}
				float xa = a == 0 ? x0 : x1;
				if ((a == 0 ? west : east) || (b == 0 ? north : south)) {
					edge(pose, consumer, xa, y0, zb, xa, y1, zb, half, color);
				}
			}
		}
	}

	/**
	 * Adds a thin flat ring lying on the ground around a block, for a ring that grows and fades. Coordinates as for {@link #beam}, but
	 * with y the height of the ground it lies on.
	 *
	 * @param radius the ring's radius from the block's middle, in blocks
	 */
	public static void groundRing(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float radius, int rgb, float opacity) {
		float lift = y + RING_LIFT;
		float inner = Math.max(0f, radius - RING_WIDTH / 2f);
		float outer = radius + RING_WIDTH / 2f;
		int color = argb(rgb, opacity);
		for (int i = 0; i < RING_PIECES; i++) {
			float fromCos = RING_COS[i];
			float fromSin = RING_SIN[i];
			float toCos = RING_COS[i + 1];
			float toSin = RING_SIN[i + 1];
			face(pose, consumer, x + fromCos * inner, lift, z + fromSin * inner, x + fromCos * outer, lift, z + fromSin * outer, x + toCos * outer, lift,
				z + toSin * outer, x + toCos * inner, lift, z + toSin * inner, color);
		}
	}

	/**
	 * Adds a line between two places relative to the camera, as wide on the screen at any distance: an edge of a block's shape.
	 *
	 * @param pixelAngle the size of a screen pixel at a distance of one block
	 */
	public static void line(PoseStack.Pose pose, VertexConsumer consumer, float ax, float ay, float az, float bx, float by, float bz, int rgb,
		float opacity, float pixelAngle, float widthPixels) {
		edge(pose, consumer, ax, ay, az, bx, by, bz, pixelAngle * widthPixels / 2f, argb(rgb, opacity));
	}

	/** One line along an edge, turned to the camera, as wide on the screen at both ends; a half width longer each way so corners close. */
	private static void edge(PoseStack.Pose pose, VertexConsumer consumer, float ax, float ay, float az, float bx, float by, float bz, float half,
		int color) {
		float dx = bx - ax;
		float dy = by - ay;
		float dz = bz - az;
		float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		float ux = dx / length;
		float uy = dy / length;
		float uz = dz / length;
		float halfA = half * (float) Math.sqrt(ax * ax + ay * ay + az * az);
		float halfB = half * (float) Math.sqrt(bx * bx + by * by + bz * bz);
		ax -= ux * halfA;
		ay -= uy * halfA;
		az -= uz * halfA;
		bx += ux * halfB;
		by += uy * halfB;
		bz += uz * halfB;
		// across the line and across the way to the camera: the line's side as the camera sees it
		float sx = uy * az - uz * ay;
		float sy = uz * ax - ux * az;
		float sz = ux * ay - uy * ax;
		float side = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (side < 1e-6f) {
			return;
		}
		float sa = halfA / side;
		float sb = halfB / side;
		face(pose, consumer, ax - sx * sa, ay - sy * sa, az - sz * sa, ax + sx * sa, ay + sy * sa, az + sz * sa, bx + sx * sb, by + sy * sb, bz + sz * sb,
			bx - sx * sb, by - sy * sb, bz - sz * sb, color);
	}

	/**
	 * One quad, its corners in turn around it, wound to face the camera (some of the game's quads drop their back), and pulled a little towards
	 * the camera: the same place on the screen, but in front of the block it lies on, so it never flickers with it.
	 */
	private static void face(PoseStack.Pose pose, VertexConsumer consumer, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy,
		float cz, float dx, float dy, float dz, int color) {
		float pull = 1f - TOWARDS_CAMERA;
		if (facesCamera(ax, ay, az, bx, by, bz, cx, cy, cz)) {
			pulled(pose, consumer, ax, ay, az, pull, color);
			pulled(pose, consumer, bx, by, bz, pull, color);
			pulled(pose, consumer, cx, cy, cz, pull, color);
			pulled(pose, consumer, dx, dy, dz, pull, color);
		} else {
			pulled(pose, consumer, dx, dy, dz, pull, color);
			pulled(pose, consumer, cx, cy, cz, pull, color);
			pulled(pose, consumer, bx, by, bz, pull, color);
			pulled(pose, consumer, ax, ay, az, pull, color);
		}
	}

	/** @return whether a quad whose corners come in the turn a, b, c (relative to the camera, at 0, 0, 0) faces the camera as wound */
	static boolean facesCamera(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz) {
		float nx = (by - ay) * (cz - az) - (bz - az) * (cy - ay);
		float ny = (bz - az) * (cx - ax) - (bx - ax) * (cz - az);
		float nz = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
		return nx * ax + ny * ay + nz * az <= 0;
	}

	private static void pulled(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float pull, int color) {
		vertex(pose, consumer, x * pull, y * pull, z * pull, color);
	}

	/**
	 * Adds a dotted line between two places, relative to the camera, of small squares turned to the camera.
	 *
	 * @param left the camera's left vector, and up its up vector
	 */
	public static void dottedLine(PoseStack.Pose pose, VertexConsumer consumer, float fromX, float fromY, float fromZ, float toX, float toY, float toZ,
		Vector3fc left, Vector3fc up, int rgb, float opacity) {
		float dx = toX - fromX;
		float dy = toY - fromY;
		float dz = toZ - fromZ;
		float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		int dots = Math.min(MOST_DOTS, (int) (length / DOT_STEP));
		int color = argb(rgb, opacity);
		float lx = left.x() * DOT_HALF;
		float ly = left.y() * DOT_HALF;
		float lz = left.z() * DOT_HALF;
		float ux = up.x() * DOT_HALF;
		float uy = up.y() * DOT_HALF;
		float uz = up.z() * DOT_HALF;
		for (int i = 1; i < dots; i++) {
			float t = i / (float) dots;
			float cx = fromX + dx * t;
			float cy = fromY + dy * t;
			float cz = fromZ + dz * t;
			// wound to face the camera, as every quad here: in the see-through pass (every waypoint since 2026-12-01) a dot wound the other way was dropped
			face(pose, consumer, cx - lx - ux, cy - ly - uy, cz - lz - uz, cx + lx - ux, cy + ly - uy, cz + lz - uz, cx + lx + ux, cy + ly + uy, cz + lz + uz,
				cx - lx + ux, cy - ly + uy, cz - lz + uz, color);
		}
	}

	/**
	 * A vertex position in the pose, reused: the game's addVertex(pose, x, y, z) makes a new vector for every vertex (twelve beams were about
	 * 43 kB a frame). World quads are only built on the render thread.
	 */
	private static final Vector3f POSITION = new Vector3f();

	private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int argb) {
		// placed the way the game's addVertex(pose, x, y, z) places it, into the reused vector
		pose.pose().transformPosition(x, y, z, POSITION);
		// the texture coordinate is for the see-through quads, which take a white texture; formats without one leave it out
		consumer.addVertex(POSITION.x, POSITION.y, POSITION.z).setColor(argb).setUv(0.5f, 0.5f).setLight(FULL_LIGHT);
	}

	private static int argb(int rgb, float opacity) {
		int alpha = Math.round(Math.max(0f, Math.min(1f, opacity)) * 255f);
		return alpha << 24 | rgb & 0xFFFFFF;
	}

	/** @return how large a waypoint label is at a distance, in GUI pixels per label pixel: full near, down to its least size far away */
	public static float labelSize(double distance) {
		double share = Math.clamp((distance - FULL_SIZE_BLOCKS) / (LEAST_SIZE_BLOCKS - FULL_SIZE_BLOCKS), 0.0, 1.0);
		return (float) (1.0 - share * (1.0 - LEAST_SIZE));
	}

	/** @return the label's width, in its GUI pixels, to center it on its place */
	public static float labelWidth(Canvas canvas, String name, String distance) {
		return labelWidth(canvas, 1, name, distance);
	}

	/** @return the width of a label with this number, in its GUI pixels; one without a number (0 or less) has no disc and is narrower */
	public static float labelWidth(Canvas canvas, int number, String name, String distance) {
		return labelTextX(number) + nameWidth(canvas, name, TextScale.SMALL) + (distance.isEmpty() ? 0 : boxedBetween(name) + canvas.widthScaled(distance,
			TextScale.SMALL)) + LABEL_PAD + 2;
	}

	/**
	 * @return the width of a label's name as {@link #nameText} draws it: the semibold face in Lumio's font; in the game's pixel font the regular
	 *     one, which has no bold of its own (its bold, the glyph twice side by side, smears where the label is see-through, so it is drawn once there,
	 *     and a name measured in bold but drawn once left a gap of a pixel per letter before the distance)
	 */
	private static float nameWidth(Canvas canvas, String name, float scale) {
		return Draw.pixelFont() ? canvas.widthScaled(name, scale) : canvas.boldWidthScaled(name, scale);
	}

	/** Draws a label's name in the face {@link #nameWidth} measures. */
	private static void nameText(Canvas canvas, String name, float x, float y, float scale, int color) {
		if (Draw.pixelFont()) {
			canvas.textAtScaled(name, x, y, scale, color);
		} else {
			canvas.textAtScaledBold(name, x, y, scale, color);
		}
	}

	/** @return whether a dot stands between this name and a distance after it: a name without a dot of its own at its end */
	static boolean separated(String name) {
		return !name.isEmpty() && name.charAt(name.length() - 1) != SEPARATOR_CHAR;
	}

	/** @return the room from the end of a boxed label's name to its distance, in label pixels */
	static float boxedBetween(String name) {
		return separated(name) ? BOXED_SEPARATOR_ROOM : BOXED_GAP;
	}

	/** @return the room from the end of a plain label's name to its distance, in label pixels; none without a name */
	static float plainBetween(String name) {
		return name.isEmpty() ? 0f : separated(name) ? PLAIN_SEPARATOR_ROOM : PLAIN_GAP;
	}

	/** Draws the dot in the middle of the room after a name that ends at {@code nameEnd}, at the distance's size and in its color. */
	private static void separator(Canvas canvas, float nameEnd, float room, float y, int color) {
		canvas.textAtScaled(SEPARATOR, nameEnd + (room - canvas.widthScaled(SEPARATOR, TextScale.SMALL)) / 2f, y, TextScale.SMALL, color);
	}

	/**
	 * @return how far a plain label's drop shadow lies below and right of its text, in label pixels: a soft three quarters of a pixel in Lumio's
	 *     font, and exactly one font pixel in the pixel font, as the game's own shadow (a part of one would smear its letters)
	 */
	private static float drop(float scale) {
		return Draw.pixelFont() ? Draw.pixelFontPixel(scale) : Draw.wholeScreenPixels(PLAIN_DROP);
	}

	/** @return where a label's name starts: after the number's disc, or near the left edge where it has no number */
	private static float labelTextX(int number) {
		return number > 0 ? LABEL_PAD + NUMBER + 5 : LABEL_PAD + 2;
	}

	/** @return the label's height, in its GUI pixels */
	public static int labelHeight() {
		return LABEL_HEIGHT;
	}

	/**
	 * Draws a label pill with its top left at 0, 0: the point's number on a disc in its color, its name, and its distance ("6 m", or "done").
	 * A number of 0 or less draws no disc: the name alone, for a point that has no number.
	 * The caller places and scales it (see {@code WorldLabel.draw}).
	 */
	public static void label(Canvas canvas, int number, String name, String distance, int rgb, State state) {
		label(canvas, number, name, distance, rgb, state, 0);
	}

	/**
	 * As {@link #label(Canvas, int, String, String, int, State)}, with the name in a color of its own (0xAARRGGBB; 0 for the usual white): a shared
	 * rare mob's name in the mob's color.
	 */
	public static void label(Canvas canvas, int number, String name, String distance, int rgb, State state, int nameArgb) {
		float width = labelWidth(canvas, number, name, distance);
		boolean dim = state == State.LATER || state == State.DONE;
		int color = 0xFF000000 | rgb;
		canvas.roundedSmooth(0, 0, width, LABEL_HEIGHT, Radius.LG, dim ? 0x99101418 : 0xD9101418);
		if (state == State.NEXT) {
			canvas.ring(0, 0, Math.round(width), LABEL_HEIGHT, Radius.LG, 1, Draw.withOpacity(color, 0.85f));
		}
		if (number > 0) {
			float numberX = LABEL_PAD + NUMBER / 2f;
			int disc = state == State.DONE ? Draw.mix(color, 0xFF30D158, 0.6f) : color;
			canvas.discAt(numberX, LABEL_HEIGHT / 2f, NUMBER, dim ? Draw.withOpacity(disc, DIM) : disc);
			String digits = String.valueOf(number);
			float digitsWidth = nameWidth(canvas, digits, TextScale.SMALL * 0.85f);
			nameText(canvas, digits, numberX - digitsWidth / 2f, LABEL_HEIGHT / 2f - 3f, TextScale.SMALL * 0.85f,
				Draw.luminance(disc) > 0.6f ? 0xFF1C1C1E : 0xFFFFFFFF);
		}
		float textX = labelTextX(number);
		int nameColor = nameArgb != 0 ? nameArgb : 0xFFFFFFFF;
		nameText(canvas, name, textX, LABEL_HEIGHT / 2f - 3.5f, TextScale.SMALL, dim ? Draw.withOpacity(nameColor, 0.6f) : nameColor);
		if (!distance.isEmpty()) {
			int distanceColor = dim ? 0x66FFFFFF : 0xB3FFFFFF;
			float nameEnd = textX + nameWidth(canvas, name, TextScale.SMALL);
			if (separated(name)) {
				separator(canvas, nameEnd, BOXED_SEPARATOR_ROOM, LABEL_HEIGHT / 2f - 3.5f, distanceColor);
			}
			canvas.textAtScaled(distance, nameEnd + boxedBetween(name), LABEL_HEIGHT / 2f - 3.5f, TextScale.SMALL, distanceColor);
		}
	}

	/** @return the width of a plain label, the name and the distance after it, in its GUI pixels */
	public static float plainLabelWidth(Canvas canvas, String name, String distance) {
		return nameWidth(canvas, name, TextScale.BODY) + (distance.isEmpty() ? 0 : plainBetween(name) + canvas.widthScaled(distance, TextScale.SMALL))
			+ 2 * PLAIN_PAD;
	}

	/** @return a plain label's height, in its GUI pixels */
	public static int plainLabelHeight() {
		return PLAIN_HEIGHT;
	}

	/**
	 * @return how far a plain label's drawn text stands in from its left and right edges, in its GUI pixels: what {@code LabelRoom} compares is
	 *     the text itself, not the room it is laid out in
	 */
	public static float plainTextInset() {
		return PLAIN_PAD;
	}

	/** @return where a plain label's drawn text starts below its top, in its GUI pixels */
	public static float plainTextTop() {
		return PLAIN_HEIGHT / 2f - 4f;
	}

	/** @return where a plain label's drawn text ends below its top, in its GUI pixels: the glyphs with their drop shadow */
	public static float plainTextBottom() {
		return plainTextTop() + GLYPH_PIXELS + PLAIN_DROP;
	}

	/**
	 * Puts the rectangle a label really draws into {@code out} (left, top, right, bottom), in its GUI pixels from its top left: a label with a
	 * background its whole box; a plain one its text; an icon label its tile and its text.
	 *
	 * @param width the label's width, as its {@code ...Width} gives it
	 * @param kind  {@link #INK_BOXED}, {@link #INK_PLAIN} or {@link #INK_ICON}
	 * @param text  whether it has a name or a distance (an icon label may have neither)
	 */
	public static void drawnBox(int kind, float width, float iconSize, boolean text, float[] out) {
		switch (kind) {
			case INK_BOXED -> {
				out[0] = 0f;
				out[1] = 0f;
				out[2] = width;
				out[3] = LABEL_HEIGHT;
			}
			case INK_ICON -> {
				int tile = iconTile(iconSize);
				int height = iconLabelHeight(iconSize);
				float textTop = (height - PLAIN_HEIGHT) / 2f;
				out[0] = 0f;
				out[1] = text ? Math.min((height - tile) / 2f, textTop + plainTextTop()) : (height - tile) / 2f;
				out[2] = text ? width - PLAIN_PAD : tile;
				out[3] = text ? Math.max((height + tile) / 2f, textTop + plainTextBottom()) : (height + tile) / 2f;
			}
			default -> {
				out[0] = PLAIN_PAD;
				out[1] = plainTextTop();
				out[2] = width - PLAIN_PAD;
				out[3] = plainTextBottom();
			}
		}
	}

	/**
	 * Draws a plain label with its top left at 0, 0: the name in white with a crisp drop shadow, floating without a box, and the distance after it,
	 * smaller. Later points of a route are a little softer. No soft glow behind it since 2026-12-02: far away it smeared larger than the text.
	 */
	public static void plainLabel(Canvas canvas, String name, String distance, State state) {
		plainLabel(canvas, name, distance, state, true);
	}

	/** Draws a plain label as {@link #plainLabel(Canvas, String, String, State)}, with or without its shadow. */
	public static void plainLabel(Canvas canvas, String name, String distance, State state, boolean shadow) {
		plainLabel(canvas, name, distance, state, shadow, 0);
	}

	/** As {@link #plainLabel(Canvas, String, String, State, boolean)}, with the name in a color of its own (0xAARRGGBB; 0 for the usual white). */
	public static void plainLabel(Canvas canvas, String name, String distance, State state, boolean shadow, int nameArgb) {
		plainText(canvas, 0f, 0f, name, distance, state, shadow, nameArgb);
	}

	/** The name and the distance of a plain label, in a label's box with its top left at {@code x}, {@code top}. */
	private static void plainText(Canvas canvas, float x, float top, String name, String distance, State state, boolean shadow, int nameArgb) {
		boolean soft = state == State.LATER || state == State.DONE;
		float textY = top + PLAIN_HEIGHT / 2f - 4f;
		if (shadow) {
			float drop = drop(TextScale.BODY);
			nameText(canvas, name, x + PLAIN_PAD + drop, textY + drop, TextScale.BODY, PLAIN_DROP_COLOR);
		}
		int nameColor = nameArgb != 0 ? nameArgb : 0xFFFFFFFF;
		nameText(canvas, name, x + PLAIN_PAD, textY, TextScale.BODY, soft ? Draw.withOpacity(nameColor, 0.78f) : nameColor);
		if (!distance.isEmpty()) {
			float nameEnd = x + PLAIN_PAD + nameWidth(canvas, name, TextScale.BODY);
			float distanceX = nameEnd + plainBetween(name);
			boolean dot = separated(name);
			if (shadow) {
				float drop = drop(TextScale.SMALL);
				if (dot) {
					separator(canvas, nameEnd + drop, PLAIN_SEPARATOR_ROOM, textY + 1f + drop, PLAIN_DROP_COLOR);
				}
				canvas.textAtScaled(distance, distanceX + drop, textY + 1f + drop, TextScale.SMALL, PLAIN_DROP_COLOR);
			}
			int distanceColor = soft ? 0x99FFFFFF : 0xCCFFFFFF;
			if (dot) {
				separator(canvas, nameEnd, PLAIN_SEPARATOR_ROOM, textY + 1f, distanceColor);
			}
			canvas.textAtScaled(distance, distanceX, textY + 1f, TextScale.SMALL, distanceColor);
		}
	}

	/** @return the side of an icon label's tile, in its GUI pixels */
	public static int iconTile(float iconSize) {
		return Math.max(ICON_LEAST, Math.round(PLAIN_HEIGHT * iconSize));
	}

	/** @return the width of an icon label: the tile, and the text after it where there is one */
	public static float iconLabelWidth(Canvas canvas, String name, String distance, float iconSize) {
		boolean text = !name.isEmpty() || !distance.isEmpty();
		return iconTile(iconSize) + (text ? plainLabelWidth(canvas, name, distance) : 0);
	}

	/** @return an icon label's height: its tile's, or the text's where that is higher */
	public static int iconLabelHeight(float iconSize) {
		return Math.max(PLAIN_HEIGHT, iconTile(iconSize));
	}

	/**
	 * Draws a label that marks a point by itself, with its top left at 0, 0: the point's icon on a small box in its color, and after it the name
	 * and the distance as a plain label has them.
	 *
	 * @param icon the name of the icon, as {@code Canvas.icon} takes it
	 */
	public static void iconLabel(Canvas canvas, String icon, String name, String distance, int rgb, State state, boolean shadow, float iconSize) {
		int tile = iconTile(iconSize);
		int height = iconLabelHeight(iconSize);
		boolean soft = state == State.LATER || state == State.DONE;
		int color = 0xFF000000 | rgb;
		canvas.roundedSmooth(0, (height - tile) / 2f, tile, tile, Radius.SM, soft ? Draw.withOpacity(color, DIM) : color);
		int inset = Math.max(1, Math.round(tile * ICON_INSET));
		canvas.icon(icon, inset, (height - tile) / 2 + inset, tile - 2 * inset, Draw.luminance(color) > 0.6f ? 0xFF1C1C1E : 0xFFFFFFFF);
		if (!name.isEmpty() || !distance.isEmpty()) {
			plainText(canvas, tile, (height - PLAIN_HEIGHT) / 2f, name, distance, state, shadow, 0);
		}
	}

	/** @return a distance as a label shows it: "6 m", "120 m", "1.2 km" */
	public static String distance(double blocks) {
		if (blocks >= 1000) {
			return Math.round(blocks / 100.0) / 10.0 + " km";
		}
		return Math.round(blocks) + " m";
	}
}
