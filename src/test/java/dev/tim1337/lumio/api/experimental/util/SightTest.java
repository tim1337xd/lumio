package dev.tim1337.lumio.api.experimental.util;

import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The view part of {@link Sight}, used by the egg sac and corpse outlines: only what is on screen counts, never what is behind the player or
 * beside the screen's edges. (The line of sight is the game's own raycast.)
 */
class SightTest {
	private static final Vec3 EYE = new Vec3(0.0, 64.0, 0.0);
	/** Looking north (towards negative z), level. */
	private static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);
	private static final double FOV = 70.0;
	private static final double WIDE = 16.0 / 9.0;

	private static boolean sees(double x, double y, double z) {
		return Sight.inView(EYE, NORTH, EYE.add(x, y, z), FOV, WIDE);
	}

	@Test
	void straightAheadIsSeen() {
		assertTrue(sees(0.0, 0.0, -10.0));
	}

	@Test
	void behindAndBesideThePlayerAreNot() {
		assertFalse(sees(0.0, 0.0, 10.0));
		assertFalse(sees(10.0, 0.0, 0.0));
		assertFalse(sees(0.0, -10.0, 0.0));
	}

	@Test
	void theEdgesOfTheScreenCount() {
		// half of a 70 degree view is 35 degrees: tan 35 = 0.70 up and down, 0.70 * 16/9 = 1.24 to the sides
		assertTrue(sees(0.0, 6.9, -10.0));
		assertFalse(sees(0.0, 7.1, -10.0));
		assertTrue(sees(12.3, 0.0, -10.0));
		assertFalse(sees(12.6, 0.0, -10.0));
		// a square window is narrower
		assertFalse(Sight.inView(EYE, NORTH, EYE.add(12.3, 0.0, -10.0), FOV, 1.0));
	}

	@Test
	void lookingStraightUpOrDownStillWorks() {
		Vec3 up = new Vec3(0.0, 1.0, 0.0);
		assertTrue(Sight.inView(EYE, up, EYE.add(0.0, 10.0, 0.0), FOV, WIDE));
		assertFalse(Sight.inView(EYE, up, EYE.add(0.0, -10.0, 0.0), FOV, WIDE));
	}

	@Test
	void somethingAtThePlayerCounts() {
		assertTrue(sees(0.0, 0.0, 0.5));
	}

	/**
	 * One view kept across many checks (as in a tick over many mobs, the look changing now and then) answers exactly as the sums done anew for
	 * every check, as they were before the view was kept: also at the edges of the screen, looking straight up or down, and at -0.0.
	 */
	@Test
	void aKeptViewAnswersAsTheSumsDoneAnew() {
		java.util.Random random = new java.util.Random(20261130L);
		Sight.View kept = new Sight.View();
		Vec3[] looks = {NORTH, new Vec3(0.0, 1.0, 0.0), new Vec3(0.0, -1.0, 0.0), new Vec3(-0.0, 0.0, -1.0), new Vec3(0.0, -0.0, 1.0)};
		Vec3 look = NORTH;
		double fov = FOV;
		int edges = 0;
		for (int i = 0; i < 200_000; i++) {
			if (i % 37 == 0) {
				// a new look now and then: a fixed one, or any direction
				look = random.nextInt(4) == 0 ? looks[random.nextInt(looks.length)]
					: new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
				fov = random.nextInt(3) == 0 ? FOV : 30.0 + random.nextInt(81);
			}
			double aspect = random.nextBoolean() ? WIDE : 0.5 + random.nextDouble() * 2.0;
			Vec3 target = EYE.add(look.scale(random.nextDouble() * 40.0)).add((random.nextDouble() - 0.5) * 60.0, (random.nextDouble() - 0.5) * 60.0,
				(random.nextDouble() - 0.5) * 60.0);
			boolean before = sumsAsBefore(EYE, look, target, fov, aspect);
			assertEquals(before, kept.at(look, fov).sees(EYE, target, aspect));
			assertEquals(before, Sight.inView(EYE, look, target, fov, aspect));
			edges += before ? 1 : 0;
		}
		// both answers occur often enough that the comparison means something
		assertTrue(edges > 20_000 && edges < 180_000);
	}

	/** The view check as it was written before the view was kept: everything worked out for each point. */
	private static boolean sumsAsBefore(Vec3 eye, Vec3 look, Vec3 target, double fov, double aspect) {
		Vec3 to = target.subtract(eye);
		if (to.length() < Sight.NEAR_DISTANCE) {
			return true;
		}
		double ahead = to.dot(look);
		if (ahead <= 0.0) {
			return false;
		}
		Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
		if (right.lengthSqr() < 1.0e-6) {
			right = look.cross(new Vec3(0.0, 0.0, -1.0));
		}
		right = right.normalize();
		Vec3 up = right.cross(look);
		double halfHeight = Math.tan(Math.toRadians(fov) / 2.0);
		return Math.abs(to.dot(up)) <= ahead * halfHeight && Math.abs(to.dot(right)) <= ahead * halfHeight * aspect;
	}
}
