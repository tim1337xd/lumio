package dev.tim1337.lumio.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.ScreenArea;

import org.joml.Matrix3x2f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * The layers of a whole Plain HUD frame come out the same with the lists that note their bounds as with the game's plain lists: the layering
 * below follows the game's GuiRenderState (findAppropriateNode, navigateToAboveHighestElementWithIntersectingBounds, up) as it is in 26.2 and
 * 26.3, once asking the game's loop and once the noted bounds.
 */
class AreaListLayersTest {
	/** A layer, as the game's GuiRenderState.Node: elements and texts in their own lists, made on first use. */
	static final class Layer {
		final Layer parent;
		Layer up;
		final int index;
		List<ScreenArea> elements;
		List<ScreenArea> texts;

		Layer(Layer parent) {
			this.parent = parent;
			this.index = parent == null ? 0 : parent.index + 1;
		}
	}

	/** The game's layering of one frame; @return the layer each element went on */
	static int[] layer(List<ScreenArea> frame, List<Boolean> isText, Supplier<List<ScreenArea>> lists, boolean noted) {
		Layer bottom = new Layer(null);
		Layer current = bottom;
		ScreenRectangle last = null;
		int[] placed = new int[frame.size()];
		for (int i = 0; i < frame.size(); i++) {
			ScreenArea area = frame.get(i);
			ScreenRectangle bounds = area.bounds();
			if (bounds == null) {
				placed[i] = -1;
				continue;
			}
			if (last != null && last.encompasses(bounds)) {
				current = up(current);
			} else {
				Layer node = bottom;
				while (node.up != null) {
					node = node.up;
				}
				boolean found = false;
				while (!found) {
					found = hits(bounds, node.elements, noted) || hits(bounds, node.texts, noted);
					if (node.parent == null) {
						break;
					}
					if (!found) {
						node = node.parent;
					}
				}
				current = node;
				if (found) {
					current = up(current);
				}
			}
			last = bounds;
			if (isText.get(i)) {
				if (current.texts == null) {
					current.texts = lists.get();
				}
				current.texts.add(area);
			} else {
				if (current.elements == null) {
					current.elements = lists.get();
				}
				current.elements.add(area);
			}
			placed[i] = current.index;
		}
		return placed;
	}

	private static Layer up(Layer current) {
		if (current.up == null) {
			current.up = new Layer(current);
		}
		return current.up;
	}

	private static boolean hits(ScreenRectangle bounds, List<ScreenArea> states, boolean noted) {
		if (noted && states instanceof AreaList<?> areas && areas.exact()) {
			return areas.intersects(bounds);
		}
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

	/**
	 * A frame of a busy Plain HUD at GUI scale 2 (960 x 540): panels in scaled poses, each row an icon with its eight dark copies 0.75 pixels around
	 * it and its fill, a name and a value as outlined text (one element per face), now and then a symbol drawn by the game with its eight copies.
	 */
	static void plainHud(long seed, List<ScreenArea> frame, List<Boolean> isText) {
		Random random = new Random(seed);
		for (int panel = 0; panel < 16; panel++) {
			float scale = 0.8f + random.nextFloat() * 0.5f;
			float panelX = random.nextInt(800);
			float panelY = random.nextInt(450);
			Matrix3x2f pose = new Matrix3x2f().translate(panelX, panelY).scale(scale);
			int rows = 4 + random.nextInt(9);
			for (int row = 0; row < rows; row++) {
				int y = 4 + row * 11;
				for (int copy = 0; copy < 8; copy++) {
					Matrix3x2f moved = new Matrix3x2f(pose).translate(AROUND_X[copy] * 0.75f, AROUND_Y[copy] * 0.75f);
					add(frame, isText, new ScreenRectangle(4, y, 9, 9).transformMaxBounds(moved), false);
				}
				add(frame, isText, new ScreenRectangle(4, y, 9, 9).transformMaxBounds(pose), false);
				float nameRight = 16 + 30 + random.nextInt(60);
				add(frame, isText, runBounds(16 - 0.33f, y - 0.4f, nameRight, y + 9.4f, pose), false);
				if (random.nextInt(4) == 0) {
					add(frame, isText, runBounds(16 - 0.33f, y - 0.4f, 16 + 12, y + 9.4f, pose), false);
				}
				if (random.nextInt(6) == 0) {
					for (int copy = 0; copy < 9; copy++) {
						add(frame, isText, new ScreenRectangle(Math.round(nameRight + 2 + (copy < 8 ? AROUND_X[copy] : 0)), y + (copy < 8 ? AROUND_Y[copy] : 0), 6, 9)
							.transformMaxBounds(pose), true);
					}
				}
				add(frame, isText, runBounds(130 - 0.33f, y - 0.4f, 160, y + 9.4f, pose), false);
			}
		}
	}

	private static final int[] AROUND_X = {-1, 0, 1, -1, 1, -1, 0, 1};
	private static final int[] AROUND_Y = {-1, -1, -1, 0, 0, 1, 1, 1};

	/** The bounds PlainText gives a run of glyphs. */
	private static ScreenRectangle runBounds(float minX, float minY, float maxX, float maxY, Matrix3x2f pose) {
		return new ScreenRectangle((int) Math.floor(minX), (int) Math.floor(minY), Math.max(1, (int) Math.ceil(maxX - minX) + 1),
			Math.max(1, (int) Math.ceil(maxY - minY) + 1)).transformMaxBounds(pose);
	}

	private static int kinds;

	/** Adds an area; its kind of object changes round, as the game's layers hold blits, Lumio's runs and shapes, and texts. */
	private static void add(List<ScreenArea> frame, List<Boolean> isText, ScreenRectangle bounds, boolean text) {
		frame.add(switch (kinds++ % 4) {
			case 0 -> new Blit(bounds);
			case 1 -> new Run(bounds);
			case 2 -> new Shape(bounds);
			default -> () -> bounds;
		});
		isText.add(text);
	}

	private record Blit(ScreenRectangle bounds) implements ScreenArea {
	}

	private record Run(ScreenRectangle bounds) implements ScreenArea {
	}

	private record Shape(ScreenRectangle bounds) implements ScreenArea {
	}

	@Test
	void aWholePlainHudFrameGoesOnTheSameLayers() {
		for (long seed = 1; seed <= 20; seed++) {
			List<ScreenArea> frame = new ArrayList<>();
			List<Boolean> isText = new ArrayList<>();
			plainHud(seed, frame, isText);
			int[] game = layer(frame, isText, ArrayList::new, false);
			// each frame after the reset that ends the last, its lists borrowing that frame's arrays
			AreaPool.recycle();
			int[] noted = layer(frame, isText, AreaList::new, true);
			assertArrayEquals(game, noted, "frame " + seed);
			int highest = 0;
			for (int layer : game) {
				highest = Math.max(highest, layer);
			}
			// a frame like the one measured: many layers, so the search walks far
			assertTrue(highest > 20, "only " + highest + " layers");
		}
	}
}
