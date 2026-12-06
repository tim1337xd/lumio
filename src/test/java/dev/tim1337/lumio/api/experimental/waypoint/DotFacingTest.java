package dev.tim1337.lumio.api.experimental.waypoint;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * The route's dotted line (2026-12-02): its dots were wound left-down, right-down, right-up along the camera's left and up vectors, which faces away
 * from the camera whichever way it looks, so the see-through pass (every waypoint since 2026-12-01) dropped them all. They now go through the same
 * facing check as every other quad.
 */
class DotFacingTest {
	@Test
	void theOldTurnOfADotFacedAwayEverywhereAndTheReversedOneFacesTheCamera() {
		for (float yaw = 0f; yaw < 360f; yaw += 45f) {
			for (float pitch = -60f; pitch <= 60f; pitch += 30f) {
				Vector3f forward = new Vector3f(0f, 0f, 1f).rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(-yaw));
				Vector3f up = new Vector3f(0f, 1f, 0f).rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(-yaw));
				// the left vector of a camera looking along forward with this up
				Vector3f left = new Vector3f(up).cross(forward).normalize();
				Vector3f middle = new Vector3f(forward).mul(8f);
				Vector3f a = new Vector3f(middle).sub(left).sub(up);
				Vector3f b = new Vector3f(middle).add(left).sub(up);
				Vector3f c = new Vector3f(middle).add(left).add(up);
				String where = "yaw " + yaw + ", pitch " + pitch;
				assertFalse(WaypointLook.facesCamera(a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z), "the old turn faces away: " + where);
				assertTrue(WaypointLook.facesCamera(c.x, c.y, c.z, b.x, b.y, b.z, a.x, a.y, a.z), "the reversed turn faces the camera: " + where);
			}
		}
	}
}
