package dev.tim1337.lumio.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.ScreenArea;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** The bounds a layer's list keeps answer "does anything here overlap?" exactly as the game's own loop over its elements does. */
class AreaListTest {
	/** The game's GuiRenderState.hasIntersection, as it is in 26.2 and 26.3. */
	private static boolean gameAnswer(ScreenRectangle bounds, List<? extends ScreenArea> states) {
		if (states != null) {
			for (ScreenArea state : states) {
				ScreenRectangle own = state.bounds();
				if (own != null && own.intersects(bounds)) {
					return true;
				}
			}
		}
		return false;
	}

	private static ScreenRectangle randomRect(Random random) {
		// small numbers, so touching and overlapping edges, empty and negative places all come up often
		return new ScreenRectangle(random.nextInt(40) - 10, random.nextInt(40) - 10, random.nextInt(12), random.nextInt(12));
	}

	/** Anywhere, also far off the screen, of any size, now and then reversed (a negative width or height). */
	private static ScreenRectangle wildRect(Random random) {
		int width = random.nextInt(10) == 0 ? -random.nextInt(300) : random.nextInt(random.nextBoolean() ? 40 : 2000);
		int height = random.nextInt(10) == 0 ? -random.nextInt(300) : random.nextInt(random.nextBoolean() ? 40 : 2000);
		return new ScreenRectangle(random.nextInt(6000) - 3000, random.nextInt(6000) - 3000, width, height);
	}

	private static ScreenArea area(ScreenRectangle bounds) {
		return () -> bounds;
	}

	@Test
	void answersAsTheGameDoesForEveryLayerAndQuestion() {
		Random random = new Random(42);
		int asked = 0;
		int overlapping = 0;
		for (int layer = 0; layer < 2000; layer++) {
			// a frame now and then: the next lists borrow the arrays of the last, with what those held still in them
			if (layer % 50 == 0) {
				AreaPool.recycle();
			}
			AreaList<ScreenArea> list = new AreaList<>();
			int size = random.nextInt(20);
			for (int i = 0; i < size; i++) {
				list.add(area(random.nextInt(8) == 0 ? null : randomRect(random)));
				assertTrue(list.exact());
				for (int q = 0; q < 10; q++) {
					ScreenRectangle question = randomRect(random);
					boolean expected = gameAnswer(question, list);
					assertEquals(expected, list.intersects(question), "layer " + layer + " question " + question);
					asked++;
					overlapping += expected ? 1 : 0;
				}
			}
		}
		// the questions cover both answers well
		assertTrue(overlapping > asked / 5 && overlapping < asked * 4 / 5, overlapping + " of " + asked);
	}

	@Test
	void answersAsTheGameDoesFarOffTheScreenAndForReversedBounds() {
		Random random = new Random(7);
		for (int layer = 0; layer < 2000; layer++) {
			if (layer % 50 == 0) {
				AreaPool.recycle();
			}
			AreaList<ScreenArea> list = new AreaList<>();
			int size = random.nextInt(20);
			for (int i = 0; i < size; i++) {
				list.add(area(wildRect(random)));
				for (int q = 0; q < 10; q++) {
					ScreenRectangle question = random.nextBoolean() ? wildRect(random) : randomRect(random);
					assertEquals(gameAnswer(question, list), list.intersects(question), "layer " + layer + " question " + question);
				}
			}
		}
	}

	@Test
	void aListOfAnEarlierFrameLeavesTheAnswerToTheGameAndDisturbsNoOther() {
		AreaPool.recycle();
		AreaList<ScreenArea> old = new AreaList<>();
		for (int i = 0; i < 10; i++) {
			old.add(area(new ScreenRectangle(i * 20, 0, 10, 10)));
		}
		assertTrue(old.exact());
		AreaPool.recycle();
		assertFalse(old.exact());
		// the new list borrows what the old one had; the old one, still added to, must not write into it
		AreaList<ScreenArea> now = new AreaList<>();
		for (int i = 0; i < 10; i++) {
			now.add(area(new ScreenRectangle(500, i * 20, 10, 10)));
			old.add(area(new ScreenRectangle(-900, -900, 2000, 2000)));
		}
		assertTrue(now.exact());
		assertFalse(old.exact());
		Random random = new Random(3);
		for (int q = 0; q < 2000; q++) {
			ScreenRectangle question = wildRect(random);
			assertEquals(gameAnswer(question, now), now.intersects(question), "question " + question);
		}
	}

	@Test
	void anEmptyLayerOverlapsNothing() {
		AreaList<ScreenArea> list = new AreaList<>();
		assertTrue(list.exact());
		assertFalse(list.intersects(new ScreenRectangle(-1000, -1000, 5000, 5000)));
		list.add(area(null));
		assertTrue(list.exact());
		assertFalse(list.intersects(new ScreenRectangle(-1000, -1000, 5000, 5000)));
	}

	@Test
	void anyOtherChangeLeavesTheAnswerToTheGame() {
		AreaList<ScreenArea> sorted = filled();
		sorted.sort(Comparator.comparingInt(area -> area.bounds().left()));
		assertFalse(sorted.exact());

		AreaList<ScreenArea> replaced = filled();
		replaced.set(0, area(new ScreenRectangle(500, 500, 5, 5)));
		assertFalse(replaced.exact());

		AreaList<ScreenArea> same = filled();
		same.set(0, same.get(0));
		assertTrue(same.exact());

		AreaList<ScreenArea> removed = filled();
		removed.remove(0);
		assertFalse(removed.exact());
		removed.add(area(new ScreenRectangle(0, 0, 1, 1)));
		assertFalse(removed.exact());

		AreaList<ScreenArea> inserted = filled();
		inserted.add(0, area(new ScreenRectangle(0, 0, 1, 1)));
		assertFalse(inserted.exact());

		AreaList<ScreenArea> viewed = filled();
		viewed.subList(0, 1);
		assertFalse(viewed.exact());

		AreaList<ScreenArea> cleared = filled();
		cleared.clear();
		assertFalse(cleared.exact());

		AreaList<Object> notAreas = new AreaList<>();
		notAreas.add("text");
		assertFalse(notAreas.exact());
	}

	private static AreaList<ScreenArea> filled() {
		AreaList<ScreenArea> list = new AreaList<>();
		list.add(area(new ScreenRectangle(0, 0, 10, 10)));
		list.add(area(new ScreenRectangle(20, 0, 10, 10)));
		assertTrue(list.exact());
		return list;
	}
}
