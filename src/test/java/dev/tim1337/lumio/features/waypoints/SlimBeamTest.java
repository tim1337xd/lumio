package dev.tim1337.lumio.features.waypoints;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tim1337.lumio.api.experimental.waypoint.WaypointLook;
import dev.tim1337.lumio.render.EchoLines;

import org.junit.jupiter.api.Test;

/**
 * The add-on's beam (the Diana guess, the rare mobs shared in party chat) is a slim column (2026-12-01): a fifth of a block across, never thinner
 * on the screen than 2 pixels nor wider than 6 at 1080 lines, at any distance and field of view.
 */
class SlimBeamTest {
	private static final double TOLERANCE = 1e-3;

	@Test
	void aFifthOfABlockWhereThatFitsTheScreen() {
		// at the game's field of view of 70 and 30 blocks a fifth of a block is about 5 pixels: the world width holds
		float pixelAngle = EchoLines.pixelAngle(70f);
		assertEquals(0.1, WaypointLook.wideBeamHalfWidth(30.0, pixelAngle), TOLERANCE);
	}

	@Test
	void neverThinnerThanTwoNorWiderThanSixPixels() {
		for (float fov : new float[] {30f, 70f, 90f, 110f}) {
			float pixelAngle = EchoLines.pixelAngle(fov);
			for (double distance = 1.0; distance <= 512.0; distance *= 1.5) {
				double pixels = 2.0 * WaypointLook.wideBeamHalfWidth(distance, pixelAngle) / (distance * pixelAngle);
				assertTrue(pixels >= 2.0 - TOLERANCE && pixels <= 6.0 + TOLERANCE, "fov " + fov + ", " + distance + " blocks: " + pixels + " px");
			}
		}
	}

	@Test
	void theWidthsTheReportNames() {
		// the user's field of view (110): 3.8 px at 20 blocks (a fifth of a block), 2 px at 100 (the least); at 70: 6 px at 20 (the most), 2 px at 100
		assertEquals(3.78, pixels(110f, 20.0), 0.01);
		assertEquals(2.0, pixels(110f, 100.0), TOLERANCE);
		assertEquals(6.0, pixels(70f, 20.0), TOLERANCE);
		assertEquals(2.0, pixels(70f, 100.0), TOLERANCE);
	}

	private static double pixels(float fov, double distance) {
		float pixelAngle = EchoLines.pixelAngle(fov);
		return 2.0 * WaypointLook.wideBeamHalfWidth(distance, pixelAngle) / (distance * pixelAngle);
	}
}
