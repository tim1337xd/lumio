package dev.tim1337.lumio.api.experimental.waypoint;

import dev.tim1337.lumio.api.draw.Canvas;
import dev.tim1337.lumio.api.experimental.draw.Draw;
import dev.tim1337.lumio.api.experimental.draw.TextScale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A waypoint label reads as one line, "Guess · 77 m": a middle dot between the name and the distance, in the middle of its room, and the width the
 * label is centered by is exactly the text it draws (the user's report of 2026-12-01: a wide gap where the dot should be, the label beside its
 * marker). Measured with a canvas whose letters are all one width, so the layout alone is tested.
 */
class WaypointLookLabelTest {
	/** The made-up canvas: every letter this wide, per scale. */
	private static final float LETTER = 5f;
	private static final float CLOSE = 0.001f;

	/** One drawn text: what, where it starts, and how wide it is. */
	private record Drawn(String text, float x, float width, int color) {
	}

	private final List<Drawn> drawn = new ArrayList<>();
	private Canvas canvas;

	@BeforeEach
	void canvas() {
		Draw.setPixelFont(false);
		canvas = (Canvas) Proxy.newProxyInstance(Canvas.class.getClassLoader(), new Class<?>[] {Canvas.class}, (proxy, method, args) -> {
			switch (method.getName()) {
				case "widthScaled", "boldWidthScaled" -> {
					return ((String) args[0]).length() * LETTER * (float) args[1];
				}
				case "textAtScaled", "textAtScaledBold" -> {
					String text = (String) args[0];
					drawn.add(new Drawn(text, (float) args[1], text.length() * LETTER * (float) args[3], (int) args[4]));
					return null;
				}
				default -> {
					Class<?> type = method.getReturnType();
					return type == int.class ? 0 : type == float.class ? 0f : type == boolean.class ? false : null;
				}
			}
		});
	}

	@Test
	void aDotStandsBetweenTheNameAndTheDistance() {
		WaypointLook.plainLabel(canvas, "Guess", "77 m", WaypointLook.State.SHOWN, false);
		assertEquals(List.of("Guess", "·", "77 m"), drawn.stream().map(Drawn::text).toList());
	}

	@Test
	void theDotIsInTheMiddleOfItsRoomInTheDistancesLook() {
		WaypointLook.plainLabel(canvas, "Guess", "77 m", WaypointLook.State.SHOWN, false);
		Drawn name = drawn.get(0);
		Drawn dot = drawn.get(1);
		Drawn distance = drawn.get(2);
		float before = dot.x() - (name.x() + name.width());
		float after = distance.x() - (dot.x() + dot.width());
		assertEquals(before, after, CLOSE);
		assertTrue(before > 0f);
		assertEquals(distance.color(), dot.color());
	}

	@Test
	void theWidthIsTheTextItDraws() {
		for (String[] label : new String[][] {{"Guess", "77 m"}, {"", "77 m"}, {"Guess", ""}, {"Sphinx · Other ·", "20 m"}}) {
			drawn.clear();
			float width = WaypointLook.plainLabelWidth(canvas, label[0], label[1]);
			WaypointLook.plainLabel(canvas, label[0], label[1], WaypointLook.State.SHOWN, false);
			float left = Float.MAX_VALUE;
			float right = -Float.MAX_VALUE;
			for (Drawn each : drawn) {
				if (!each.text().isEmpty()) {
					left = Math.min(left, each.x());
					right = Math.max(right, each.x() + each.width());
				}
			}
			// the same padding on both sides, so the label centered by its width has its text centered
			assertEquals(left, width - right, CLOSE, String.join("|", label));
		}
	}

	@Test
	void theDistanceAloneHasNoGapBeforeIt() {
		float alone = WaypointLook.plainLabelWidth(canvas, "", "77 m");
		// the distance and the padding on both sides, nothing more
		assertEquals(canvas.widthScaled("77 m", TextScale.SMALL) + 2 * WaypointLook.plainTextInset(), alone, CLOSE);
	}

	@Test
	void aNameWithItsOwnDotGetsNoSecond() {
		assertFalse(WaypointLook.separated("Sphinx · Other ·"));
		assertTrue(WaypointLook.separated("Guess"));
		assertFalse(WaypointLook.separated(""));
		WaypointLook.plainLabel(canvas, "Other ·", "20 m", WaypointLook.State.SHOWN, false);
		assertEquals(2, drawn.size());
	}

	@Test
	void theBoxedLabelHasTheDotToo() {
		WaypointLook.label(canvas, 1, "Guess", "77 m", 0xFF9F0A, WaypointLook.State.SHOWN);
		List<String> texts = drawn.stream().map(Drawn::text).toList();
		assertTrue(texts.containsAll(List.of("Guess", "·", "77 m")), texts.toString());
		Drawn distance = drawn.get(texts.indexOf("77 m"));
		float width = WaypointLook.labelWidth(canvas, 1, "Guess", "77 m");
		// the distance ends where the label's padding starts
		assertEquals(width - 6f, distance.x() + distance.width(), CLOSE);
	}
}
