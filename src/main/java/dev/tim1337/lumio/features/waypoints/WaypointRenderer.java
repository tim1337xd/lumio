package dev.tim1337.lumio.features.waypoints;

import dev.tim1337.lumio.ModFeatures;
import dev.tim1337.lumio.api.experimental.draw.Draw;
import dev.tim1337.lumio.api.experimental.draw.LabelRoom;
import dev.tim1337.lumio.api.experimental.draw.WorldLabel;
import dev.tim1337.lumio.api.experimental.waypoint.WaypointLook;
import dev.tim1337.lumio.api.experimental.waypoint.WaypointStyle;
import dev.tim1337.lumio.render.EchoLines;
import dev.tim1337.lumio.render.FileTexture;
import dev.tim1337.lumio.ui.HudStyle;
import dev.tim1337.lumio.ui.Toasts;
import dev.tim1337.lumio.ui.Ui;
import dev.tim1337.lumio.ui.UiSounds;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3fc;

import java.util.List;

/**
 * Draws the waypoints in the world: once a tick it picks the points that show (of the groups that are on and where the player is, by each group's
 * Show) and moves routes on to their next point; every frame it draws their beams, glows and lines with the world, seen through walls, and their
 * labels with the HUD. Groups that are off or elsewhere cost nothing.
 */
final class WaypointRenderer {
	/** The most points drawn at once; the nearest are kept when more would show. */
	private static final int MOST_SHOWN = 256;
	/** Where the player is measured from, above the feet, in blocks. */
	private static final double PLAYER_MIDDLE_BLOCKS = 0.5;
	/** How long the toast of the next and previous keys shows, in seconds. */
	private static final float KEY_TOAST_SECONDS = 1.5f;
	/** A mined block this close to the next point counts as the point's. */
	private static final double MINED_BLOCKS = 1.5;
	/** Labels dim from this distance on (their size follows WaypointLook.labelSize). */
	private static final double DIM_FROM_BLOCKS = 64.0;
	private static final double DIM_TO_BLOCKS = 256.0;
	private static final float LEAST_FAR_OPACITY = 0.45f;
	/** An add-on's flat marker: how far above the block's top it lies (against flicker) and how thick it is, in blocks. */
	private static final float FLAT_LIFT_BLOCKS = 0.02f;
	private static final float FLAT_THICKNESS_BLOCKS = 0.02f;
	/** An add-on's whole-block marker: a lesser one (a candidate beside the main one) is this much dimmer; the box stands out of the block this far. */
	private static final float DIM_BLOCK_OPACITY = 0.45f;
	/** A strong whole block: a find's stronger fill and glow; a faint one: a place's faint fill and thin outline (corpse spots, 2026-11-29). */
	private static final float STRONG_BLOCK = 1.5f;
	private static final float FAINT_BLOCK = 0.45f;
	/**
	 * A place another player posted (a shared rare mob, 2026-12-02): its block stronger than a find's and its label half as large again, so it is the
	 * first thing found among the add-on's markers.
	 */
	private static final float POSTED_BLOCK = 2f;
	private static final float POSTED_LABEL_SCALE = 1.5f;
	/** Between the name of a posted place's label and the rest of it ("Sphinx · Friend"). */
	private static final String POSTED_SPLIT = " · ";
	/** How far above the block's top the label stands, in blocks, so it never lies over the block. */
	private static final double LABEL_ABOVE_BLOCKS = 0.45;
	/** A label with a note: its least size and opacity, and the gap between the label and the note, in label pixels. */
	private static final float NOTE_LEAST_SIZE = 0.9f;
	private static final float NOTE_OPACITY = 0.95f;
	private static final int NOTE_GAP = 1;
	/** An add-on's label whose text changes width (its metres going near, a counter) eases to its new middle in about this long, not at once. */
	private static final float EASE_MILLIS = 90f;
	private static final long MOST_FRAME_MILLIS = 100;
	/** An add-on's beam: the same height for every guess, in blocks; its label beside it, past the beam with its soft edge (its whole half width), and this gap. */
	private static final float FLAT_BEAM_HEIGHT = 60f;
	private static final float BEAM_LABEL_EDGE = 1f;
	private static final float BEAM_LABEL_GAP = 4f;
	/** Later points of a route are this much softer than the next one. */
	private static final float LATER_OPACITY = 0.6f;
	private static final float LINE_OPACITY = 0.75f;
	/** How far ahead of the player the line to the next point starts, in blocks. */
	private static final float LINE_START_BLOCKS = 1.5f;
	/** The game's see-through text quads with a white texture: drawn over everything, the same on every version and backend. */
	private static final RenderType SEE_THROUGH = RenderTypes.textSeeThrough(FileTexture.WHITE);
	/** The box on a point's block: its fill, and the next point's fill pulsing between two opacities. */
	private static final float FILL_OPACITY = BlockMarker.FILL_OPACITY;
	private static final float PULSE_LOW = 0.28f;
	private static final float PULSE_HIGH = 0.40f;
	private static final long PULSE_MILLIS = 1600;
	/** The box's outline: its width on the screen, how much brighter than the point's color, and its opacity, low for dimmed points. */
	private static final float OUTLINE_PIXELS = 2f;
	private static final float OUTLINE_BRIGHTER = BlockMarker.OUTLINE_BRIGHTER;
	private static final float OUTLINE_OPACITY = BlockMarker.OUTLINE_OPACITY;
	/** A soft glow around the outline: wider and faint. */
	private static final float GLOW_PIXELS = BlockMarker.GLOW_PIXELS;
	private static final float GLOW_OPACITY = BlockMarker.GLOW_OPACITY;
	/** The next point's ring on the ground: it grows from the near radius to the far one and fades, then starts again. */
	private static final long RING_MILLIS = 2400;
	private static final float RING_FROM_BLOCKS = 0.8f;
	private static final float RING_TO_BLOCKS = 2.4f;
	private static final float RING_OPACITY = 0.6f;

	/** One point that shows: its group, its place in it, how it is drawn, and what was worked out about it. */
	private static final class Shown {
		WaypointGroup group;
		Waypoint point;
		int index;
		WaypointLook.State state;
		double distance;
		long shownMeters = -1;
		String distanceText = "";
		/** A posted place's label, split once for each name and distance it had: its headline and the rest beside it. */
		String postedName;
		String postedDistance;
		String postedHead = "";
		String postedRest = "";
		/** Where the next point's ring lies above the block's bottom: on top of a solid block, on the floor of an empty one. */
		float ringLift;
		/** The point after this one the line to next goes to, or -1. */
		int lineTo = -1;
		final PointShape shape = new PointShape();
		/** The width an add-on's centered label is placed by, easing toward its text's drawn width; below 0 until it is first drawn. */
		float easedWidth = -1f;
		/** A whole-block marker's edges on the screen this frame, in GUI pixels: left, top, right, bottom; none where it is not in view. */
		boolean marked;
		final float[] mark = new float[4];
		/** Its label's fade where it overlaps a nearer one ({@link LabelFade}). */
		final LabelFade.State fade = new LabelFade.State();
	}

	private final WaypointsFeature feature;
	private final Shown[] shown = new Shown[MOST_SHOWN];
	private int shownCount;
	private final float[] place = new float[WorldLabel.PLACE_VALUES];
	private final SteadyHeight steadyHeight = new SteadyHeight();
	private final float[] notePlace = new float[WorldLabel.PLACE_VALUES];
	/** The nearest points of a group, while they are chosen: indices and distances. */
	private final int[] nearest = new int[WaypointGroup.MOST_SHOWN];
	private final double[] nearestDistance = new double[WaypointGroup.MOST_SHOWN];
	private final BlockPos.MutableBlockPos blockAt = new BlockPos.MutableBlockPos();
	/** Worked out once a frame for every point drawn: the size of a pixel at one block, the next point's fill and its ring. */
	private float pixelAngle;
	/** The window's height, in its pixels. */
	private int windowLines;
	private float nextFill;
	private float ringRadius;
	private float ringOpacity;
	/** The look set for all waypoints, taken once a tick. */
	private WaypointStyle style = WaypointStyle.DEFAULT;

	WaypointRenderer(WaypointsFeature feature) {
		this.feature = feature;
		for (int i = 0; i < MOST_SHOWN; i++) {
			shown[i] = new Shown();
		}
	}

	/** Picks what shows and moves routes on; called every tick. */
	void tick(Minecraft client) {
		shownCount = 0;
		feature.look().refresh();
		style = feature.look().style();
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			return;
		}
		double px = player.getX();
		// held through a jump, so labels keep their size and metres while the player jumps
		double py = steadyHeight.of(player.getY(), player.onGround()) + PLAYER_MIDDLE_BLOCKS;
		double pz = player.getZ();
		List<WaypointGroup> groups = feature.store().groups();
		int keyStep = presses(feature.placing().nextKey()) - presses(feature.placing().previousKey());
		WaypointGroup keyGroup = keyStep == 0 ? null : keyTarget(groups, px, py, pz);
		if (presses(feature.placing().restartKey()) > 0) {
			// the route here starts at its first point again
			WaypointGroup restarted = keyTarget(groups, px, py, pz);
			if (restarted != null) {
				restarted.restart();
				feature.store().changed(restarted);
				Toasts.brief(restarted.icon(), restarted.name(), "Restarted at 1/" + restarted.points().size(), KEY_TOAST_SECONDS);
			}
		}
		for (int g = 0; g < groups.size(); g++) {
			WaypointGroup group = groups.get(g);
			if (!group.enabled() || group.points().isEmpty() || !WaypointAreas.here(group)) {
				continue;
			}
			switch (group.show()) {
				case ALL -> {
					int count = group.points().size();
					for (int i = 0; i < count; i++) {
						if (group.drawn(i)) {
							// no line between them: the line to the next point is a route's (Next), its switch only there (2026-11-30)
							add(group, i, WaypointLook.State.SHOWN, px, py, pz);
						}
					}
				}
				case NEAREST -> pickNearest(group, px, py, pz);
				case NEXT -> route(client, group, group == keyGroup ? Integer.signum(keyStep) : 0, px, py, pz);
			}
		}
		// the temporary waypoints from chat, through their own group (never stored): softer near the end of their time
		WaypointGroup temporary = feature.temporaryGroup();
		for (int i = 0; i < temporary.points().size(); i++) {
			add(temporary, i, feature.fading(i) ? WaypointLook.State.LATER : WaypointLook.State.SHOWN, px, py, pz);
		}
		for (int i = 0; i < shownCount; i++) {
			Shown entry = shown[i];
			blockAt.set(entry.point.x(), entry.point.y(), entry.point.z());
			if (entry.group.has(WaypointGroup.Look.BLOCK) && client.level.isLoaded(blockAt)) {
				entry.shape.update(client.level, blockAt, entry.point);
			} else {
				entry.shape.reset();
			}
		}
	}

	/** @return how often a key was pressed since the last tick */
	private static int presses(KeyMapping key) {
		int count = 0;
		while (key != null && key.consumeClick()) {
			count++;
		}
		return count;
	}

	private void route(Minecraft client, WaypointGroup group, int keyStep, double px, double py, double pz) {
		List<Waypoint> points = group.points();
		RouteProgress progress = group.progress();
		int next = group.next();
		if (keyStep != 0) {
			// chosen by hand: the route waits there until the player arrives anew
			moveTo(group, keyStep > 0 ? RouteProgress.after(next, points.size()) : RouteProgress.before(next, points.size()));
			progress.hold();
			next = group.next();
			Toasts.brief(group.icon(), group.name(), (next + 1) + "/" + points.size() + "  ·  " + labelName(points.get(next), next), KEY_TOAST_SECONDS);
		}
		int stepped = progress.step(points, next, px, py, pz, RouteProgress.REACH_BLOCKS, group.advance() == WaypointGroup.Advance.REACHED);
		if (group.advance() == WaypointGroup.Advance.MINED && !progress.held()) {
			Waypoint point = points.get(next);
			blockAt.set(point.x(), point.y(), point.z());
			Object state = client.level.isLoaded(blockAt) ? client.level.getBlockState(blockAt) : null;
			if (progress.mined(next, state, RouteProgress.nearForMined(point, px, py, pz))) {
				stepped = RouteProgress.after(next, points.size());
			}
		}
		if (stepped != next) {
			moveTo(group, stepped);
		}
		// only the next few points show, the first at full strength; the line to next joins them
		int size = points.size();
		Shown before = null;
		int taken = 0;
		for (int step = 0; step < size && taken < group.nextCount(); step++) {
			int i = (group.next() + step) % size;
			if (!group.drawn(i)) {
				continue;
			}
			Shown entry = add(group, i, taken == 0 ? WaypointLook.State.NEXT : WaypointLook.State.LATER, px, py, pz);
			taken++;
			if (entry == null) {
				break;
			}
			if (before != null) {
				before.lineTo = i;
			}
			before = entry;
			if (taken == 1) {
				Waypoint point = points.get(i);
				blockAt.set(point.x(), point.y(), point.z());
				entry.ringLift = client.level.isLoaded(blockAt) && !client.level.getBlockState(blockAt).isAir() ? 1f : 0f;
			}
		}
	}

	/** A route goes on to another point, with a soft tick. */
	private void moveTo(WaypointGroup group, int index) {
		group.next(index);
		feature.store().changed(group);
		UiSounds.tick(0.8f);
	}

	/** @return the route group a key press moves: of those that show here, the one whose next point is nearest, or null */
	private static WaypointGroup keyTarget(List<WaypointGroup> groups, double px, double py, double pz) {
		WaypointGroup nearest = null;
		double nearestSq = Double.MAX_VALUE;
		for (int g = 0; g < groups.size(); g++) {
			WaypointGroup group = groups.get(g);
			if (group.enabled() && group.show() == WaypointGroup.Show.NEXT && !group.points().isEmpty() && WaypointAreas.here(group)) {
				double distanceSq = group.points().get(group.next()).distanceSq(px, py, pz);
				if (distanceSq < nearestSq) {
					nearestSq = distanceSq;
					nearest = group;
				}
			}
		}
		return nearest;
	}

	/** A block the player broke: a route that goes on when its point is mined goes on. */
	void blockBroken(BlockPos pos) {
		for (WaypointGroup group : feature.store().groups()) {
			if (group.enabled() && group.show() == WaypointGroup.Show.NEXT && group.advance() == WaypointGroup.Advance.MINED && !group.points().isEmpty()
				&& WaypointAreas.here(group)) {
				Waypoint next = group.points().get(group.next());
				if (next.distanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= MINED_BLOCKS * MINED_BLOCKS) {
					moveTo(group, RouteProgress.after(group.next(), group.points().size()));
				}
			}
		}
	}

	private void pickNearest(WaypointGroup group, double px, double py, double pz) {
		int found = 0;
		for (int i = 0; i < group.points().size(); i++) {
			if (!group.drawn(i)) {
				continue;
			}
			double distance = group.points().get(i).distanceSq(px, py, pz);
			// kept sorted, nearest first
			int at = Math.min(found, group.nextCount());
			while (at > 0 && nearestDistance[at - 1] > distance) {
				if (at < group.nextCount()) {
					nearest[at] = nearest[at - 1];
					nearestDistance[at] = nearestDistance[at - 1];
				}
				at--;
			}
			if (at < group.nextCount()) {
				nearest[at] = i;
				nearestDistance[at] = distance;
				found = Math.min(group.nextCount(), found + 1);
			}
		}
		for (int i = 0; i < found; i++) {
			add(group, nearest[i], WaypointLook.State.SHOWN, px, py, pz);
		}
	}

	/** @return the entry the point got, or null when the nearer ones fill the list */
	private Shown add(WaypointGroup group, int index, WaypointLook.State state, double px, double py, double pz) {
		Waypoint point = group.points().get(index);
		double distance = Math.sqrt(point.distanceSq(px, py, pz));
		if (!style.inReach(distance)) {
			return null;
		}
		Shown entry;
		if (shownCount < MOST_SHOWN) {
			entry = shown[shownCount++];
		} else {
			// full: the farthest makes room for a nearer one
			int farthest = 0;
			for (int i = 1; i < MOST_SHOWN; i++) {
				if (shown[i].distance > shown[farthest].distance) {
					farthest = i;
				}
			}
			if (shown[farthest].distance <= distance) {
				return null;
			}
			entry = shown[farthest];
		}
		if (entry.point != point) {
			entry.shownMeters = -1;
			entry.easedWidth = -1f;
			entry.fade.reset();
		}
		entry.group = group;
		entry.point = point;
		entry.index = index;
		entry.state = state;
		entry.distance = distance;
		entry.ringLift = 0f;
		entry.lineTo = -1;
		return entry;
	}

	// ------------------------------------------------------------------------------------------------------ drawing

	/**
	 * Beams, glows and route lines, with the world, in the game's see-through quads: every waypoint shows through walls with its label and beam
	 * (2026-12-01), the places the player set and those players posted in chat alike.
	 */
	void collect(LevelRenderContext context) {
		if (shownCount == 0) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null) {
			return;
		}
		Camera camera = client.gameRenderer.mainCamera();
		Vec3 cam = camera.position();
		PoseStack pose = context.poseStack();
		Vector3fc left = camera.leftVector();
		Vector3fc up = camera.upVector();
		Vector3fc forward = camera.forwardVector();
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 feet = player.getPosition(partial);
		frame(client);
		context.submitNodeCollector().submitCustomGeometry(pose, SEE_THROUGH, (last, consumer) -> drawAll(last, consumer, cam, feet, left, up, forward));
	}

	private void drawAll(PoseStack.Pose pose, VertexConsumer consumer, Vec3 cam, Vec3 feet, Vector3fc left, Vector3fc up, Vector3fc forward) {
		WaypointGroup temporary = feature.temporaryGroup();
		for (int i = 0; i < shownCount; i++) {
			Shown entry = shown[i];
			WaypointGroup group = entry.group;
			Waypoint point = entry.point;
			int rgb = group.rgbOf(point);
			float x = (float) (point.x() + 0.5 - cam.x);
			float y = (float) (point.y() - cam.y);
			float z = (float) (point.z() + 0.5 - cam.z);
			float opacity = entry.state == WaypointLook.State.NEXT || entry.state == WaypointLook.State.SHOWN ? 1f : LATER_OPACITY;
			if (point.flat()) {
				// the beam stands on the block
				float foot = y + 1f;
				if (point.wholeBlock()) {
					float blockOpacity = point.small() ? opacity * DIM_BLOCK_OPACITY : opacity;
					float strength = point.posted() ? POSTED_BLOCK : point.strong() ? STRONG_BLOCK : point.faint() ? FAINT_BLOCK : 1f;
					BlockMarker.draw(pose, consumer, x, y + 0.5f, z, rgb, blockOpacity, strength, point.small(), forward, pixelAngle, windowLines, style);
				} else {
					drawFlat(pose, consumer, x - 0.5f, y + 1f, z - 0.5f, 1f, rgb, opacity);
				}
				if (point.posted()) {
					// a posted place: thicker, 3 to 8 pixels, with a soft glow in its color (2026-12-02)
					WaypointLook.strongBeam(pose, consumer, x, foot, z, rgb, opacity * style.beamStrength(), FLAT_BEAM_HEIGHT, pixelAngle);
				} else if (point.flatBeam()) {
					// slim: a fifth of a block, kept between 2 and 6 pixels on the screen (2026-12-01)
					WaypointLook.wideBeam(pose, consumer, x, foot, z, rgb, opacity * style.beamStrength(), FLAT_BEAM_HEIGHT, pixelAngle);
				}
				continue;
			}
			if (group == temporary) {
				// a place a player posted in chat: the slim beam, as every posted place has (the add-on's rule, 2026-12-01)
				if (style.beamOn(true)) {
					WaypointLook.wideBeam(pose, consumer, x, y + 1f, z, rgb, opacity * style.beamStrength(), FLAT_BEAM_HEIGHT, pixelAngle);
				}
			} else if (style.beamOn(group.has(WaypointGroup.Look.BEAM))) {
				WaypointLook.beam(pose, consumer, x, y, z, rgb, opacity * style.beamStrength(), style.beamHeight());
			}
			if (group.has(WaypointGroup.Look.BLOCK) && style.boxed()) {
				drawBlock(pose, consumer, entry, x - 0.5f, y, z - 0.5f, rgb, opacity);
			}
			if (entry.state == WaypointLook.State.NEXT) {
				// the way from the player's feet to the next point
				float fromX = (float) (feet.x - cam.x);
				float fromY = (float) (feet.y + 0.1 - cam.y);
				float fromZ = (float) (feet.z - cam.z);
				float toY = y + 1f;
				float length = (float) Math.sqrt((x - fromX) * (x - fromX) + (toY - fromY) * (toY - fromY) + (z - fromZ) * (z - fromZ));
				if (length > LINE_START_BLOCKS) {
					// it starts a little ahead, where its dots are not large at the camera
					float t = LINE_START_BLOCKS / length;
					WaypointLook.dottedLine(pose, consumer, fromX + (x - fromX) * t, fromY + (toY - fromY) * t, fromZ + (z - fromZ) * t, x, toY, z, left, up, rgb,
						LINE_OPACITY);
				}
			}
			if (entry.lineTo >= 0 && group.has(WaypointGroup.Look.LINE) && entry.lineTo < group.points().size()) {
				Waypoint after = group.points().get(entry.lineTo);
				WaypointLook.dottedLine(pose, consumer, x, y + 1f, z, (float) (after.x() + 0.5 - cam.x), (float) (after.y() + 1 - cam.y),
					(float) (after.z() + 0.5 - cam.z), left, up, rgb, LINE_OPACITY * opacity * 0.6f);
			}
		}
	}

	/**
	 * An add-on's flat marker: a thin square lying on the block's top, softly filled with a crisp brighter edge and a glow, no beam.
	 *
	 * @param x    the square's low corner, relative to the camera, y the block's top, and z likewise
	 * @param size the square's side, in blocks
	 */
	private void drawFlat(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float size, int rgb, float opacity) {
		int bright = Draw.mix(0xFF000000 | rgb, 0xFFFFFFFF, OUTLINE_BRIGHTER) & 0xFFFFFF;
		float bottom = y + FLAT_LIFT_BLOCKS;
		float top = bottom + FLAT_THICKNESS_BLOCKS;
		float outlinePixels = style.lineWidth();
		WaypointLook.boxAt(pose, consumer, x, bottom, z, x + size, top, z + size, rgb, style.fillOpacity(FILL_OPACITY * opacity));
		WaypointLook.outlineAt(pose, consumer, x, bottom, z, x + size, top, z + size, rgb, GLOW_OPACITY * opacity, pixelAngle,
			GLOW_PIXELS * outlinePixels / OUTLINE_PIXELS);
		WaypointLook.outlineAt(pose, consumer, x, bottom, z, x + size, top, z + size, bright, OUTLINE_OPACITY * opacity, pixelAngle, outlinePixels);
	}

	/** Works out what moves with time: the pulse of the next point's fill and its growing ring, and how large a pixel is now. */
	private void frame(Minecraft client) {
		pixelAngle = EchoLines.pixelAngle(client.options.fov().get());
		windowLines = client.getWindow().getHeight();
		long now = Util.getMillis();
		float pulse = (float) (0.5 - 0.5 * Math.cos(Math.PI * 2 * (now % PULSE_MILLIS) / PULSE_MILLIS));
		nextFill = PULSE_LOW + (PULSE_HIGH - PULSE_LOW) * pulse;
		float grown = (now % RING_MILLIS) / (float) RING_MILLIS;
		ringRadius = RING_FROM_BLOCKS + (RING_TO_BLOCKS - RING_FROM_BLOCKS) * grown;
		// in quickly, then out as it grows
		ringOpacity = RING_OPACITY * Math.min(1f, grown * 8f) * (1f - grown);
	}

	/**
	 * The marked block, in the shape the game outlines it with: a filled box in the point's color, a crisp brighter outline and a soft glow around
	 * it; the next point's box pulses and a ring grows on the ground around it, later points are softer. Seen through walls, as every waypoint.
	 *
	 * @param x the block's low corner, relative to the camera, and y and z likewise
	 */
	private void drawBlock(PoseStack.Pose pose, VertexConsumer consumer, Shown entry, float x, float y, float z, int rgb, float opacity) {
		int bright = Draw.mix(0xFF000000 | rgb, 0xFFFFFFFF, OUTLINE_BRIGHTER) & 0xFFFFFF;
		boolean next = entry.state == WaypointLook.State.NEXT;
		float fill = style.fillOpacity((next ? nextFill : FILL_OPACITY) * opacity);
		float outlinePixels = style.lineWidth();
		float glowPixels = GLOW_PIXELS * outlinePixels / OUTLINE_PIXELS;
		PointShape shape = entry.shape;
		if (shape.full) {
			WaypointLook.boxAt(pose, consumer, x, y, z, x + 1f, y + 1f, z + 1f, rgb, fill);
			WaypointLook.outlineAt(pose, consumer, x, y, z, x + 1f, y + 1f, z + 1f, rgb, GLOW_OPACITY * opacity, pixelAngle, glowPixels);
			WaypointLook.outlineAt(pose, consumer, x, y, z, x + 1f, y + 1f, z + 1f, bright, OUTLINE_OPACITY * opacity, pixelAngle, outlinePixels);
		} else {
			float[] boxes = shape.boxes;
			for (int b = 0; b < shape.boxCount; b++) {
				int at = b * 6;
				WaypointLook.boxAt(pose, consumer, x + boxes[at], y + boxes[at + 1], z + boxes[at + 2], x + boxes[at + 3], y + boxes[at + 4],
					z + boxes[at + 5], rgb, fill);
			}
			float[] edges = shape.edges;
			for (int pass = 0; pass < 2; pass++) {
				int color = pass == 0 ? rgb : bright;
				float lineOpacity = (pass == 0 ? GLOW_OPACITY : OUTLINE_OPACITY) * opacity;
				float width = pass == 0 ? glowPixels : outlinePixels;
				for (int e = 0; e < shape.edgeCount; e++) {
					int at = e * 6;
					WaypointLook.line(pose, consumer, x + edges[at], y + edges[at + 1], z + edges[at + 2], x + edges[at + 3], y + edges[at + 4],
						z + edges[at + 5], color, lineOpacity, pixelAngle, width);
				}
			}
		}
		if (next && ringOpacity > 0.01f) {
			WaypointLook.groundRing(pose, consumer, x + 0.5f, y + entry.ringLift, z + 0.5f, ringRadius, rgb, ringOpacity);
		}
	}

	/** The labels, with the HUD: at their places on the screen, smaller and dimmer far away, gone where a wall hides them. */
	void drawLabels(GuiGraphicsExtractor graphics, DeltaTracker tracker) {
		if (shownCount == 0) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			return;
		}
		Ui ui = null;
		// the label that matters most is placed first; one whose text overlaps it fades out, in its place, until they are apart
		for (int i = 0; i < shownCount; i++) {
			int at = i;
			while (at > 0 && compare(shown[labelOrder[at - 1]], shown[i]) > 0) {
				labelOrder[at] = labelOrder[at - 1];
				at--;
			}
			labelOrder[at] = i;
		}
		labelRoom.clear(client.getWindow().getGuiScale());
		findMarks(client);
		long now = Util.getMillis();
		frameMillis = Math.clamp(now - lastLabelMillis, 0L, MOST_FRAME_MILLIS);
		easeStep = 1f - (float) Math.exp(-frameMillis / EASE_MILLIS);
		lastLabelMillis = now;
		for (int i = 0; i < shownCount; i++) {
			ui = drawLabel(graphics, client, ui, shown[labelOrder[i]]);
		}
	}

	/** Works out where the whole-block markers are on the screen, before any label is placed: a label stands by its own. */
	private void findMarks(Minecraft client) {
		for (int i = 0; i < shownCount; i++) {
			Shown entry = shown[i];
			Waypoint point = entry.point;
			entry.marked = false;
			if (!point.flat() || !point.wholeBlock() || point.noLabel() && point.small()) {
				continue;
			}
			double x = point.x() + 0.5;
			double y = point.y() + 0.5;
			double z = point.z() + 0.5;
			double ahead = WorldLabel.place(client, x, y, z, place);
			if (ahead < WorldLabel.NEAR) {
				continue;
			}
			entry.marked = onScreen(client, x, y, z, entry.mark);
		}
	}

	/**
	 * Works out the edges of a block on the screen.
	 *
	 * @param x    the block's middle, and y and z likewise
	 * @param mark left, top, right and bottom, in GUI pixels
	 * @return whether the whole block is in front of the camera
	 */
	private boolean onScreen(Minecraft client, double x, double y, double z, float[] mark) {
		mark[0] = Float.MAX_VALUE;
		mark[1] = Float.MAX_VALUE;
		mark[2] = -Float.MAX_VALUE;
		mark[3] = -Float.MAX_VALUE;
		for (int corner = 0; corner < 8; corner++) {
			double ahead = WorldLabel.place(client, x + ((corner & 1) == 0 ? -0.5 : 0.5), y + ((corner & 2) == 0 ? -0.5 : 0.5), z + ((corner & 4) == 0 ? -0.5 : 0.5),
				place);
			if (ahead < WorldLabel.NEAR) {
				return false;
			}
			mark[0] = Math.min(mark[0], place[WorldLabel.X]);
			mark[1] = Math.min(mark[1], place[WorldLabel.Y]);
			mark[2] = Math.max(mark[2], place[WorldLabel.X]);
			mark[3] = Math.max(mark[3], place[WorldLabel.Y]);
		}
		return true;
	}

	/**
	 * Moves a whole-block marker's label (the text's rectangle {@code box}) to its place by the marker ({@link MarkLabelPlace}), always the same one.
	 *
	 * @param lean how far the text stands right of the middle it is centered on
	 */
	private static void byMark(Shown entry, float[] box, float lean) {
		boolean beam = entry.point.flatBeam();
		float width = box[2] - box[0];
		float height = box[3] - box[1];
		box[0] = MarkLabelPlace.left(beam, entry.mark, width, beam ? 0f : lean);
		box[1] = MarkLabelPlace.top(beam, entry.mark, height);
		box[2] = box[0] + width;
		box[3] = box[1] + height;
	}

	/** The order labels are placed in: a posted place, then the line's target, then the nearer (2026-12-05: where two overlap, the farther fades). */
	private static int compare(Shown a, Shown b) {
		return LabelRoom.order(a.point.labelAbove(), first(a), false, a.distance, b.point.labelAbove(), first(b), false, b.distance);
	}

	/** @return whether a point's text is placed first and always kept: the one the line points to (a route's next point, an add-on's target) */
	private static boolean first(Shown entry) {
		return entry.state == WaypointLook.State.NEXT || entry.point.labelFirst();
	}

	/** @return whether a point's label never fades: the line's target, or a place another player posted */
	private static boolean kept(Shown entry) {
		return first(entry) || entry.point.labelAbove();
	}

	/** The order the labels are placed in this frame, and the room they take on the screen. */
	private final int[] labelOrder = new int[MOST_SHOWN];
	private final LabelRoom labelRoom = new LabelRoom(MOST_SHOWN);
	/** A label's drawn rectangle, from {@link WaypointLook#drawnBox}, and the whole text's on the screen. */
	private final float[] drawn = new float[4];
	private final float[] whole = new float[4];

	private Ui drawLabel(GuiGraphicsExtractor graphics, Minecraft client, Ui ui, Shown entry) {
		WaypointGroup group = entry.group;
		WaypointGroup.Label mode = group.label();
		Waypoint point = entry.point;
		if (mode == WaypointGroup.Label.OFF || point.noLabel()) {
			return ui;
		}
		// standing on a place above the marker's top (a figure's box is two blocks high), so the label never lies over it
		double ahead = WorldLabel.place(client, point.x() + 0.5, point.y() + 1 + LABEL_ABOVE_BLOCKS, point.z() + 0.5, place);
		if (ahead < WorldLabel.NEAR) {
			return ui;
		}
		float opacity = labelOpacity(entry);
		String note = point.note();
		if (!note.isEmpty()) {
			// a label with a note (the Diana warp hint) stays readable however far: bright, and never smaller than its least size
			opacity = Math.max(opacity, NOTE_OPACITY);
		}
		if (opacity <= 0.01f) {
			return ui;
		}
		if (ui == null) {
			ui = new Ui(graphics, client.font, HudStyle.palette(), ModFeatures.MENU.accentArgb(), 0f, false);
		}
		String name = style.showName() ? labelName(point, entry.index) : "";
		// an add-on's flat marker (the radar's and the burrow guess) names its distance too: it marks a place the player is led to; unless the add-on
		// left it out for its point (the Diana markers within 50 blocks, as SBO)
		String distance = LabelText.showsDistance(mode == WaypointGroup.Label.NAME_DISTANCE || point.flat(), style.showDistance(), point.noDistance())
			? distanceText(entry) : "";
		boolean iconLabel = style.iconLabel();
		if (name.isEmpty() && distance.isEmpty() && !iconLabel) {
			return ui;
		}
		// a posted place (a shared rare mob): its name in its color, the sender and the distance beside it, the whole label half as large again
		int nameArgb = 0;
		if (point.posted() && !name.isEmpty()) {
			if (!name.equals(entry.postedName) || !distance.equals(entry.postedDistance)) {
				entry.postedName = name;
				entry.postedDistance = distance;
				entry.postedHead = LabelText.postedHead(name, POSTED_SPLIT);
				entry.postedRest = LabelText.postedRest(name, POSTED_SPLIT, distance);
			}
			name = entry.postedHead;
			distance = entry.postedRest;
			nameArgb = 0xFF000000 | group.rgbOf(point);
		}
		place[WorldLabel.SIZE] = style.labelScale(entry.distance) * (point.posted() ? POSTED_LABEL_SCALE : 1f);
		if (!note.isEmpty()) {
			place[WorldLabel.SIZE] = Math.max(place[WorldLabel.SIZE], NOTE_LEAST_SIZE);
		}
		// in the pixel font a whole number of screen pixels per label pixel, so the text stays sharp and steps with the distance
		place[WorldLabel.SIZE] = WorldLabel.fontSize(place[WorldLabel.SIZE], client.getWindow().getGuiScale());
		place[WorldLabel.FADE] = 1f;
		float size = place[WorldLabel.SIZE];
		int kind = iconLabel ? WaypointLook.INK_ICON : style.textBackground() ? WaypointLook.INK_BOXED : WaypointLook.INK_PLAIN;
		boolean text = !name.isEmpty() || !distance.isEmpty();
		// measured at the label's size, in the font and size it is drawn in, so it stands centered on its place and the room compares what it draws
		float zoomBefore = WorldLabel.measuring(place);
		float width = labelWidth(ui, kind, 1, name, distance);
		float noteWidth = note.isEmpty() ? 0f : WaypointLook.plainLabelWidth(ui, note, "");
		WorldLabel.measured(zoomBefore);
		float height = kind == WaypointLook.INK_ICON ? WaypointLook.iconLabelHeight(style.iconSize())
			: kind == WaypointLook.INK_BOXED ? WaypointLook.labelHeight() : WaypointLook.plainLabelHeight();
		float top = place[WorldLabel.Y] - height * size;
		// beside the beam, never over it: the label starts right of the beam's core and soft edge (2026-11-28); else centered on its place
		float beamLeft = Float.NaN;
		if (point.flatBeam()) {
			float beamHalf = point.posted() ? WaypointLook.strongBeamHalfWidth(entry.distance, pixelAngle)
				: WaypointLook.wideBeamHalfWidth(entry.distance, pixelAngle);
			float beamPixels = beamHalf / (float) Math.max(0.5, entry.distance) / pixelAngle
				* client.getWindow().getGuiScaledHeight() / EchoLines.REFERENCE_LINES;
			beamLeft = place[WorldLabel.X] + beamPixels * BEAM_LABEL_EDGE + BEAM_LABEL_GAP;
		}
		// an add-on's label eases to its new middle when its text changes width (the Diana metres going near), so it never jumps
		float placedWidth = point.flat() ? eased(entry, width) : width;
		float left = Float.isNaN(beamLeft) ? place[WorldLabel.X] - placedWidth * size / 2f : beamLeft;
		// what the whole text really draws on the screen, the note under it included
		WaypointLook.drawnBox(kind, width, style.iconSize(), text, drawn);
		whole[0] = left + drawn[0] * size;
		whole[1] = top + drawn[1] * size;
		whole[2] = left + drawn[2] * size;
		whole[3] = top + drawn[3] * size;
		if (!note.isEmpty()) {
			float noteLeft = left + (width - noteWidth) * size / 2f;
			float noteTop = place[WorldLabel.Y] + NOTE_GAP * size;
			WaypointLook.drawnBox(WaypointLook.INK_PLAIN, noteWidth, 1f, true, drawn);
			whole[0] = Math.min(whole[0], noteLeft + drawn[0] * size);
			whole[2] = Math.max(whole[2], noteLeft + drawn[2] * size);
			whole[3] = noteTop + drawn[3] * size;
		}
		if (entry.marked) {
			// a whole-block marker's label stands by the marker as it is drawn, the same near and far: moved as its text's rectangle moves
			float wholeLeft = whole[0];
			float wholeTop = whole[1];
			byMark(entry, whole, point.flatBeam() ? 0f : (whole[0] + whole[2]) / 2f - place[WorldLabel.X]);
			left += whole[0] - wholeLeft;
			place[WorldLabel.Y] += whole[1] - wholeTop;
		}
		// it stays where it is; where it overlaps a nearer label that shows, it fades out (the line's target and a posted place never do)
		float fade = 1f;
		if (kept(entry)) {
			entry.fade.reset();
			labelRoom.hold(whole[0], whole[1], whole[2], whole[3]);
		} else {
			float room = labelRoom.room(whole[0], whole[1], whole[2], whole[3]);
			float roomPixels = room == Float.MAX_VALUE ? room : room * (float) client.getWindow().getGuiScale();
			if (LabelFade.step(entry.fade, roomPixels, frameMillis, steadyHeight.inJump())) {
				labelRoom.hold(whole[0], whole[1], whole[2], whole[3]);
			}
			fade = LabelFade.opacity(entry.fade);
		}
		if (fade <= 0.01f) {
			return ui;
		}
		opacity *= fade;
		place[WorldLabel.X] = left + width * size / 2f;
		Ui canvas = ui;
		String shownName = name;
		String shownDistance = distance;
		int shownNameArgb = nameArgb;
		if (kind == WaypointLook.INK_ICON) {
			float iconSize = style.iconSize();
			boolean shadow = style.textShadow();
			WorldLabel.draw(graphics, place, width, height, opacity,
				() -> WaypointLook.iconLabel(canvas, group.icon(), shownName, shownDistance, group.rgbOf(point), entry.state, shadow, iconSize));
		} else if (kind == WaypointLook.INK_BOXED) {
			int number = entry.index + 1;
			WorldLabel.draw(graphics, place, width, height, opacity,
				() -> WaypointLook.label(canvas, number, shownName, shownDistance, group.rgbOf(point), entry.state, shownNameArgb));
		} else {
			WorldLabel.draw(graphics, place, width, height, opacity,
				() -> WaypointLook.plainLabel(canvas, shownName, shownDistance, entry.state, style.textShadow(), shownNameArgb));
		}
		if (!note.isEmpty()) {
			// the second line, under the label: the label stands on the place, so the note hangs below it
			notePlace[WorldLabel.X] = place[WorldLabel.X];
			notePlace[WorldLabel.Y] = place[WorldLabel.Y] + (WaypointLook.plainLabelHeight() + NOTE_GAP) * size;
			notePlace[WorldLabel.SIZE] = size;
			notePlace[WorldLabel.FADE] = 1f;
			WorldLabel.draw(graphics, notePlace, noteWidth, WaypointLook.plainLabelHeight(), opacity,
				() -> WaypointLook.plainLabel(canvas, note, "", WaypointLook.State.SHOWN, true));
		}
		return ui;
	}

	/** How far an eased label goes toward its new width this frame, how long the frame took, and when the labels were last drawn. */
	private float easeStep = 1f;
	private long frameMillis;
	private long lastLabelMillis;

	/** @return the width an add-on's label is centered by this frame: its drawn width, or on the way to it when that changed */
	private float eased(Shown entry, float width) {
		entry.easedWidth = LabelText.eased(entry.easedWidth, width, easeStep);
		return entry.easedWidth;
	}

	/** @return a label's width in its look, in its GUI pixels; with a background, the number's disc only for a number above 0 */
	private float labelWidth(Ui ui, int kind, int number, String name, String distance) {
		return switch (kind) {
			case WaypointLook.INK_ICON -> WaypointLook.iconLabelWidth(ui, name, distance, style.iconSize());
			case WaypointLook.INK_BOXED -> WaypointLook.labelWidth(ui, number, name, distance);
			default -> WaypointLook.plainLabelWidth(ui, name, distance);
		};
	}

	private static String labelName(Waypoint point, int index) {
		return point.name().isEmpty() ? "Point " + (index + 1) : point.name();
	}

	/** @return the distance as the label shows it, made again only when the whole meters change */
	private static String distanceText(Shown entry) {
		long meters = Math.round(entry.distance);
		if (meters != entry.shownMeters) {
			entry.shownMeters = meters;
			entry.distanceText = WaypointLook.distance(entry.distance);
		}
		return entry.distanceText;
	}

	/** @return how much of a label shows: dim far away and for later points, fading out where the player stands at it */
	private float labelOpacity(Shown entry) {
		double far = Math.clamp((entry.distance - DIM_FROM_BLOCKS) / (DIM_TO_BLOCKS - DIM_FROM_BLOCKS), 0.0, 1.0);
		float opacity = (float) (1.0 - far * (1.0 - LEAST_FAR_OPACITY));
		if (entry.state == WaypointLook.State.NEXT) {
			opacity = Math.max(opacity, 0.85f);
		}
		return opacity * style.nearOpacity(entry.distance);
	}

	/** @return how many points show now, for the map and tests */
	int shownCount() {
		return shownCount;
	}
}
