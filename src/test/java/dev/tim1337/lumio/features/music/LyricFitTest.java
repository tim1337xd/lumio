package dev.tim1337.lumio.features.music;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A block turned to the eye is drawn where it was chosen and as large as it was chosen, anywhere in the view, at a narrow and a wide one. */
class LyricFitTest {
	private static final double ASPECT = 16.0 / 9.0;

	@Test
	void aBlockIsSeenWhereAndAsLargeAsItWasChosen() {
		LyricFit fit = new LyricFit();
		for (double fov : new double[] {70.0, 90.0, 110.0}) {
			double tan = Math.tan(Math.toRadians(fov / 2.0));
			for (double pitch = -90.0; pitch <= 90.0; pitch += 15.0) {
				for (double halfWidth : new double[] {0.15, 0.3}) {
					for (double halfHeight : new double[] {0.08, 0.3}) {
						for (double x = -0.95 + halfWidth; x <= 0.95 - halfWidth; x += 0.1) {
							for (double y = -0.95 + halfHeight; y <= 0.95 - halfHeight; y += 0.1) {
								double width = 2.0 * halfWidth * tan * ASPECT;
								double height = 2.0 * halfHeight * tan;
								fit.fit(x, y, halfWidth, halfHeight, 1.0, width, height, 37.0, pitch, fov / 2.0, ASPECT);
								String where = "fov " + fov + " pitch " + pitch + " at " + x + " " + y + ", " + halfWidth + " x " + halfHeight + ", size " + fit.size;
								assertTrue(fit.size * (1.0 + x * x * tan * tan * ASPECT * ASPECT + y * y * tan * tan) > 0.24, where + ": made tiny");
								if (Math.abs(fit.direction[1]) > Math.sin(Math.toRadians(35.0))) {
									// right over or under the eye a block lies askew in the view: only its size is kept in bounds
									continue;
								}
								double seenWidth = (fit.seen[1] - fit.seen[0]) / 2.0;
								double seenHeight = (fit.seen[3] - fit.seen[2]) / 2.0;
								assertTrue(seenWidth <= halfWidth * 1.05 && seenHeight <= halfHeight * 1.05, where + ": too large, " + seenWidth + " x " + seenHeight);
								assertTrue(seenWidth >= halfWidth * 0.9 || seenHeight >= halfHeight * 0.9, where + ": too small, " + seenWidth + " x " + seenHeight);
								assertEquals(x, (fit.seen[0] + fit.seen[1]) / 2.0, 0.04, where);
								assertEquals(y, (fit.seen[2] + fit.seen[3]) / 2.0, 0.04, where);
							}
						}
					}
				}
			}
		}
	}
}
