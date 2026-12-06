package dev.tim1337.lumio.api.experimental.util;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * Whether the player sees an entity right now: inside the view on screen (in front, within the field of view up and down and, by the screen's
 * shape, left and right) and with nothing solid between the eyes and it. Highlights that show through walls use it, so they only light up
 * what the player can see (see the server rules in API.md).
 */
public final class Sight {
	/** Closer than this, an entity counts as in view whatever the direction: the player stands at it. */
	static final double NEAR_DISTANCE = 1.0;
	/** World up; another axis when the player looks straight up or down. */
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
	private static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);
	private static final double PARALLEL = 1.0e-6;
	/** The game's own reach of a line of sight (LivingEntity.hasLineOfSight), in blocks. */
	private static final double MOST_SIGHT_BLOCKS = 128.0;
	/** The view of the last check, kept while the look and the field of view stay; the render thread's only. */
	private static final View VIEW = new View();

	private Sight() {
	}

	/** @return whether the player sees the entity now: in view first (cheap), then a line-of-sight raycast */
	public static boolean visible(Minecraft client, Entity entity) {
		if (client.player == null) {
			return false;
		}
		double aspect = client.getWindow().getWidth() / (double) Math.max(1, client.getWindow().getHeight());
		return VIEW.at(client.player.getViewVector(1f), client.options.fov().get()).sees(client.player.getEyePosition(), entity.getBoundingBox().getCenter(),
			aspect) && lineOfSight(client.player, entity);
	}

	/**
	 * @return whether a point is on screen and nothing solid stands between the player's eyes and it: for a place an entity marks rather than the
	 *         entity itself (a marker stand's eye point lies on a block's top face, where the game's own check fails often)
	 */
	public static boolean visible(Minecraft client, Vec3 point) {
		if (client.player == null || client.level == null) {
			return false;
		}
		Vec3 eye = client.player.getEyePosition();
		double aspect = client.getWindow().getWidth() / (double) Math.max(1, client.getWindow().getHeight());
		return inView(eye, client.player.getViewVector(1f), point, client.options.fov().get(), aspect) && misses(client.level, new ClipContext(eye, point,
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
	}

	/**
	 * @return the game's own line of sight from the player's eyes to an entity's eyes, as LivingEntity.hasLineOfSight has it: the same world, at
	 *         most {@link #MOST_SIGHT_BLOCKS} apart, and no block's collision shape on the line
	 */
	private static boolean lineOfSight(Entity player, Entity entity) {
		if (entity.level() != player.level()) {
			return false;
		}
		Vec3 from = new Vec3(player.getX(), player.getEyeY(), player.getZ());
		Vec3 to = new Vec3(entity.getX(), entity.getEyeY(), entity.getZ());
		if (to.distanceTo(from) > MOST_SIGHT_BLOCKS) {
			return false;
		}
		return misses(player.level(), new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
	}

	/**
	 * @return whether the game's raycast of a context that ignores fluids misses: it walks the same blocks (the game's own walk,
	 *         {@link BlockGetter#traverseBlocks}) and asks each the same shape, but skips what such a raycast never needs for that answer: each block's
	 *         fluid (a second look-up of its chunk, whose shape is always empty when fluids are ignored) and the hit and miss results with their
	 *         positions. Any block whose shape lies on the line is a hit, so which hit comes first does not matter here.
	 */
	private static boolean misses(BlockGetter level, ClipContext context) {
		return BlockGetter.traverseBlocks(context.getFrom(), context.getTo(), context, (line, pos) -> line.getBlockShape(level.getBlockState(pos), level, pos)
			.clip(line.getFrom(), line.getTo(), pos) != null ? Boolean.TRUE : null, line -> null) == null;
	}

	/** The points tried on a box, and the block asked about; the render thread's only, reused. */
	private static final double[] POINTS = new double[SightLine.POINTS * 3];
	private static final net.minecraft.core.BlockPos.MutableBlockPos AT = new net.minecraft.core.BlockPos.MutableBlockPos();

	/**
	 * Whether the player sees any part of a box now, as it shows on the screen: of its points (head, chest, hips and feet on its middle line, and
	 * its four upright edges) one is enough that is inside the view with nothing between the eyes and it that hides it. A block hides only where it
	 * is not see-through and its real shape lies on the line: ice, glass, panes, bars, leaves and plants never do, and the open part of a fence,
	 * wall, slab, stair or snow layer lets the line pass. A box inside a see-through block (a corpse frozen into ice) is seen through it.
	 */
	public static boolean partlyVisible(Minecraft client, net.minecraft.world.phys.AABB box) {
		if (client.player == null || client.level == null) {
			return false;
		}
		Vec3 eye = client.player.getEyePosition();
		View view = VIEW.at(client.player.getViewVector(1f), client.options.fov().get());
		double aspect = client.getWindow().getWidth() / (double) Math.max(1, client.getWindow().getHeight());
		SightLine.points(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, POINTS);
		var level = client.level;
		SightLine.Blocks blocks = (x, y, z, fromX, fromY, fromZ, toX, toY, toZ) -> {
			var state = level.getBlockState(AT.set(x, y, z));
			// see-through blocks (ice, glass, leaves, bars, plants, air) never hide; any other hides where its real shape lies on the line
			if (!state.canOcclude()) {
				return false;
			}
			var shape = state.getShape(level, AT);
			return !shape.isEmpty() && shape.clip(new Vec3(fromX, fromY, fromZ), new Vec3(toX, toY, toZ), AT) != null;
		};
		for (int i = 0; i < SightLine.POINTS; i++) {
			double x = POINTS[i * 3];
			double y = POINTS[i * 3 + 1];
			double z = POINTS[i * 3 + 2];
			if (view.sees(eye, new Vec3(x, y, z), aspect) && SightLine.clear(blocks, eye.x, eye.y, eye.z, x, y, z)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @param eye      where the player's eyes are
	 * @param look     the direction they look, of length 1
	 * @param target   the point looked for
	 * @param fov      the vertical field of view in degrees
	 * @param aspect   the screen's width divided by its height
	 * @return whether the point is inside the view: in front of the eyes, and on screen up and down and left and right
	 */
	static boolean inView(Vec3 eye, Vec3 look, Vec3 target, double fov, double aspect) {
		return new View().at(look, fov).sees(eye, target, aspect);
	}

	/**
	 * The sides of the view (its right and its up) and how far it opens up and down, worked out from the look and the field of view, and anew only
	 * when either changed: the checks of many entities or points in one tick share them. The same sums as before, only fewer times.
	 */
	static final class View {
		private boolean known;
		private double lookX;
		private double lookY;
		private double lookZ;
		private double fov;
		private Vec3 look;
		private Vec3 right;
		private Vec3 up;
		private double halfHeight;

		/** @return this view, for the look (of length 1) and the vertical field of view in degrees */
		View at(Vec3 look, double fov) {
			// compared bit for bit (Double.compare tells -0.0 from 0.0), so a kept view is exactly the one the sums would give now
			if (!known || Double.compare(look.x, lookX) != 0 || Double.compare(look.y, lookY) != 0 || Double.compare(look.z, lookZ) != 0
				|| Double.compare(fov, this.fov) != 0) {
				known = true;
				lookX = look.x;
				lookY = look.y;
				lookZ = look.z;
				this.fov = fov;
				this.look = look;
				Vec3 side = look.cross(UP);
				if (side.lengthSqr() < PARALLEL) {
					side = look.cross(NORTH);
				}
				right = side.normalize();
				up = right.cross(look);
				halfHeight = Math.tan(Math.toRadians(fov) / 2.0);
			}
			return this;
		}

		/**
		 * @param eye    where the player's eyes are
		 * @param target the point looked for
		 * @param aspect the screen's width divided by its height
		 * @return whether the point is inside the view: in front of the eyes, and on screen up and down and left and right
		 */
		boolean sees(Vec3 eye, Vec3 target, double aspect) {
			Vec3 to = target.subtract(eye);
			if (to.length() < NEAR_DISTANCE) {
				return true;
			}
			double ahead = to.dot(look);
			if (ahead <= 0.0) {
				return false;
			}
			return Math.abs(to.dot(up)) <= ahead * halfHeight && Math.abs(to.dot(right)) <= ahead * halfHeight * aspect;
		}
	}
}
