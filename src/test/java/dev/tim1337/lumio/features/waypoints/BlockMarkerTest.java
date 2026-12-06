package dev.tim1337.lumio.features.waypoints;

import dev.tim1337.lumio.api.experimental.waypoint.WaypointStyle;
import dev.tim1337.lumio.render.EchoLines;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An add-on's whole-block marker (the Diana markers, the corpses) is the real block at its real size at every distance (2026-12-04): what it really draws,
 * projected to the window, is compared with the projected block.
 */
class BlockMarkerTest {
	private static final int[][] WINDOWS = {{1920, 1080}, {2560, 1440}, {2296, 1291}, {1280, 720}};
	private static final int[] FOVS = {70, 90, 110};
	private static final double[] BLOCKS = {3, 5, 10, 20, 35, 50, 80, 130, 200, 300, 400};
	/** The usual marker, a find, a place something may be and a shared rare mob. */
	private static final float[] STRENGTHS = {1f, 1.5f, 0.45f, 2f};
	/** From where the block is seen: face on, turned, from above and from below, as degrees around and up. */
	private static final int[][] SIDES = {{0, 0}, {45, 0}, {20, 35}, {45, -30}, {5, 80}};
	/** The box stands a hair out of the block (WaypointLook), and floats round. */
	private static final double BOX_GROW_SHARE = 0.0085;
	private static final double ROUNDING_PIXELS = 0.05;
	private static final int FILL_LEAST_ALPHA = 60;
	private static final int RGB = 0xFFD34D;

	/** One drawn quad on the window: its corners, and how opaque it is. */
	private record Quad(double[] x, double[] y, int alpha) {
	}

	/** A window and a camera at 0, 0, 0 that looks along a direction. */
	private record View(int[] window, int fov, Vector3f forward, Vector3f right, Vector3f up) {
		static View along(int[] window, int fov, int[] side) {
			double yaw = Math.toRadians(side[0]);
			double pitch = Math.toRadians(side[1]);
			Vector3f forward = new Vector3f((float) (Math.sin(yaw) * Math.cos(pitch)), (float) -Math.sin(pitch), (float) (Math.cos(yaw) * Math.cos(pitch)));
			Vector3f right = new Vector3f(forward).cross(0, 1, 0).normalize();
			return new View(window, fov, forward, right, new Vector3f(right).cross(forward));
		}

		double[] project(double x, double y, double z) {
			double ahead = x * forward.x + y * forward.y + z * forward.z;
			double scale = window[1] / 2.0 / Math.tan(Math.toRadians(fov / 2.0)) / ahead;
			return new double[] {window[0] / 2.0 + (x * right.x + y * right.y + z * right.z) * scale,
				window[1] / 2.0 - (x * up.x + y * up.y + z * up.z) * scale};
		}

		/** @return the edges of the real block around a place: left, top, right, bottom */
		double[] block(Vector3f at) {
			double[] edges = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
			for (int corner = 0; corner < 8; corner++) {
				double[] on = project(at.x + ((corner & 1) == 0 ? -0.5 : 0.5), at.y + ((corner & 2) == 0 ? -0.5 : 0.5), at.z + ((corner & 4) == 0 ? -0.5 : 0.5));
				widen(edges, on[0], on[1]);
			}
			return edges;
		}
	}

	private static void widen(double[] edges, double x, double y) {
		edges[0] = Math.min(edges[0], x);
		edges[1] = Math.min(edges[1], y);
		edges[2] = Math.max(edges[2], x);
		edges[3] = Math.max(edges[3], y);
	}

	/** @return the quads the marker draws, in the order it draws them */
	private static List<Quad> drawn(View view, Vector3f at, float strength, boolean lesser) {
		List<double[]> corners = new ArrayList<>();
		List<Integer> alphas = new ArrayList<>();
		VertexConsumer consumer = (VertexConsumer) Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(), new Class<?>[] {VertexConsumer.class},
			(proxy, method, args) -> {
				if (method.getName().equals("addVertex") && args.length == 3) {
					corners.add(view.project((Float) args[0], (Float) args[1], (Float) args[2]));
				} else if (method.getName().equals("setColor") && args.length == 1) {
					alphas.add((Integer) args[0] >>> 24);
				}
				return proxy;
			});
		BlockMarker.draw(new PoseStack().last(), consumer, at.x, at.y, at.z, RGB, 1f, strength, lesser, view.forward, EchoLines.pixelAngle(view.fov),
			view.window[1], WaypointStyle.DEFAULT);
		List<Quad> quads = new ArrayList<>();
		for (int i = 0; i + 3 < corners.size(); i += 4) {
			double[] x = new double[4];
			double[] y = new double[4];
			for (int c = 0; c < 4; c++) {
				x[c] = corners.get(i + c)[0];
				y[c] = corners.get(i + c)[1];
			}
			quads.add(new Quad(x, y, alphas.get(i)));
		}
		return quads;
	}

	private static double[] edges(List<Quad> quads, int leastAlpha) {
		double[] edges = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
		for (Quad quad : quads) {
			for (int c = 0; c < 4 && quad.alpha >= leastAlpha; c++) {
				widen(edges, quad.x[c], quad.y[c]);
			}
		}
		return edges;
	}

	@Test
	void itIsDrawnAtTheBlocksOwnSizeFrom3To400Blocks() {
		for (int[] window : WINDOWS) {
			for (int fov : FOVS) {
				for (int[] side : SIDES) {
					View view = View.along(window, fov, side);
					for (double blocks : BLOCKS) {
						Vector3f at = new Vector3f(view.forward).mul((float) blocks);
						double[] truth = view.block(at);
						double near = BOX_GROW_SHARE * (truth[2] - truth[0]) + ROUNDING_PIXELS;
						double[] marker = edges(drawn(view, at, 1f, false), FILL_LEAST_ALPHA);
						for (int edge = 0; edge < 4; edge++) {
							assertEquals(truth[edge], marker[edge], near, "edge " + edge + " at " + blocks + " blocks, window " + window[0] + ", view " + fov
								+ ", seen from " + side[0] + " " + side[1]);
						}
					}
				}
			}
		}
	}

	/** Every kind, with its glow: once the block is small nothing at all lies outside its edges. */
	@Test
	void nothingSurroundsASmallBlock() {
		for (int[] window : WINDOWS) {
			for (float strength : STRENGTHS) {
				for (int[] side : SIDES) {
					View view = View.along(window, 110, side);
					for (double blocks : new double[] {25, 50, 130, 300, 400}) {
						Vector3f at = new Vector3f(view.forward).mul((float) blocks);
						double[] truth = view.block(at);
						double[] marker = edges(drawn(view, at, strength, false), 1);
						for (int edge = 0; edge < 4; edge++) {
							assertEquals(truth[edge], marker[edge], BOX_GROW_SHARE * (truth[2] - truth[0]) + ROUNDING_PIXELS, "edge " + edge + " at " + blocks + " blocks");
						}
					}
				}
			}
		}
	}

	/** At 1 to 6 pixels: wherever between two pixels the block lies, each pixel it covers is drawn once, as strong as its neighbors, so nothing flickers in motion. */
	@Test
	void aTinyBlockIsOneEvenColorWhereverItLies() {
		for (float strength : STRENGTHS) {
			for (int[] side : SIDES) {
				View view = View.along(WINDOWS[0], 110, side);
				for (double pixels = 1.05; pixels < 6.4; pixels += 0.35) {
					double blocks = 1080 / 2.0 / Math.tan(Math.toRadians(55)) / pixels;
					for (int step = 0; step < 40; step++) {
						// a little aside, by a different part of a pixel each time
						float aside = (float) (step * 0.273 / pixels);
						Vector3f at = new Vector3f(view.forward).mul((float) blocks).add(new Vector3f(view.right).mul(aside)).add(new Vector3f(view.up).mul(aside * 0.61f));
						List<Quad> quads = drawn(view, at, strength, false);
						double[] edges = view.block(at);
						int covered = 0;
						for (int px = (int) Math.floor(edges[0]) - 2; px <= edges[2] + 2; px++) {
							for (int py = (int) Math.floor(edges[1]) - 2; py <= edges[3] + 2; py++) {
								int times = 0;
								for (Quad quad : quads) {
									if (inside(quad, px + 0.5, py + 0.5)) {
										times++;
										assertTrue(quad.alpha >= 130, "strong enough to see: " + quad.alpha);
									}
								}
								assertTrue(times <= 1, "a pixel drawn " + times + " times at " + pixels + " pixels");
								covered += times;
							}
						}
						assertTrue(covered >= 1, "it never vanishes: " + pixels + " pixels, step " + step);
					}
				}
			}
		}
	}

	private static boolean inside(Quad quad, double x, double y) {
		boolean left = false;
		boolean right = false;
		for (int c = 0; c < 4; c++) {
			int next = (c + 1) % 4;
			double turn = (quad.x[next] - quad.x[c]) * (y - quad.y[c]) - (quad.y[next] - quad.y[c]) * (x - quad.x[c]);
			left |= turn > 0;
			right |= turn < 0;
		}
		return !(left && right);
	}

	/** A guess's other candidates are drawn as ever: at their true size, with their thin outline on the block's edges, at any distance. */
	@Test
	void aCandidateKeepsItsOutline() {
		View view = View.along(WINDOWS[0], 110, SIDES[0]);
		for (double blocks : new double[] {10, 50, 130, 300}) {
			Vector3f at = new Vector3f(view.forward).mul((float) blocks);
			double[] truth = view.block(at);
			double side = truth[2] - truth[0];
			double[] marker = edges(drawn(view, at, 1f, true), FILL_LEAST_ALPHA);
			assertEquals(Math.min(WaypointStyle.DEFAULT_LINE_WIDTH, 0.15 * side) / 2, truth[0] - marker[0], BOX_GROW_SHARE * side + ROUNDING_PIXELS, "at " + blocks);
		}
	}

	/** The label keeps its gap to the block's own edge, over it or, with a beam, beside it. */
	@Test
	void theLabelKeepsItsGapToTheBlock() {
		for (int[] window : WINDOWS) {
			for (int fov : FOVS) {
				for (double blocks : BLOCKS) {
					View view = View.along(window, fov, SIDES[2]);
					double[] edges = edges(drawn(view, new Vector3f(view.forward).mul((float) blocks), 1f, false), FILL_LEAST_ALPHA);
					// GUI scale 2: two of the window's pixels are one of the label's
					float[] mark = {(float) edges[0] / 2, (float) edges[1] / 2, (float) edges[2] / 2, (float) edges[3] / 2};
					assertEquals(MarkLabelPlace.GAP, mark[1] - (MarkLabelPlace.top(false, mark, 9f) + 9f), 1e-3, "over it at " + blocks);
					assertEquals((mark[0] + mark[2]) / 2, MarkLabelPlace.left(false, mark, 60f, 0f) + 30f, 1e-3, "centered at " + blocks);
					assertEquals(MarkLabelPlace.GAP, MarkLabelPlace.left(true, mark, 60f, 0f) - mark[2], 1e-3, "beside it at " + blocks);
				}
			}
		}
	}
}
