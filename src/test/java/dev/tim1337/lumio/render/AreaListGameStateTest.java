package dev.tim1337.lumio.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The game's own GuiRenderState (without Lumio's mixins, as unit tests run it) against the layering of {@link AreaListLayersTest}: the simulation
 * puts every element of a Plain HUD frame on the same layer as the game does, with the game's loop and with the noted bounds; and the game's own
 * sorting and traversal of a layer see the same elements in the same order whether the layer's lists are the game's or {@link AreaList}s.
 */
class AreaListGameStateTest {
	/** An element as the game's layering sees it: only its bounds matter there. */
	private record Element(ScreenRectangle bounds) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer consumer) {
		}

		@Override
		public RenderPipeline pipeline() {
			return null;
		}

		@Override
		public TextureSetup textureSetup() {
			return null;
		}

		@Override
		public ScreenRectangle scissorArea() {
			return null;
		}
	}

	private static final Field CURRENT;
	private static final Field STRATA;
	private static final Field PARENT;
	private static final Field UP;
	private static final Field ELEMENTS;

	static {
		try {
			CURRENT = GuiRenderState.class.getDeclaredField("current");
			STRATA = GuiRenderState.class.getDeclaredField("strata");
			Class<?> node = Class.forName("net.minecraft.client.renderer.state.gui.GuiRenderState$Node");
			PARENT = node.getDeclaredField("parent");
			UP = node.getDeclaredField("up");
			ELEMENTS = node.getDeclaredField("elementStates");
			for (Field field : new Field[] {CURRENT, STRATA, PARENT, UP, ELEMENTS}) {
				field.setAccessible(true);
			}
		} catch (ReflectiveOperationException e) {
			throw new ExceptionInInitializerError(e);
		}
	}

	private static int depth(Object node) throws IllegalAccessException {
		int depth = 0;
		for (Object at = PARENT.get(node); at != null; at = PARENT.get(at)) {
			depth++;
		}
		return depth;
	}

	private static List<ScreenArea> frame(long seed) {
		List<ScreenArea> frame = new ArrayList<>();
		AreaListLayersTest.plainHud(seed, frame, new ArrayList<>());
		return frame;
	}

	@Test
	void theGamesOwnStatePutsEveryElementOnTheLayerTheTestsLayeringDoes() throws Exception {
		for (long seed = 1; seed <= 8; seed++) {
			List<ScreenArea> frame = frame(seed);
			List<Boolean> noTexts = new ArrayList<>(Collections.nCopies(frame.size(), false));
			GuiRenderState state = new GuiRenderState();
			int[] game = new int[frame.size()];
			for (int i = 0; i < frame.size(); i++) {
				ScreenRectangle bounds = frame.get(i).bounds();
				state.addGuiElement(new Element(bounds));
				game[i] = bounds == null ? -1 : depth(CURRENT.get(state));
			}
			AreaPool.recycle();
			assertArrayEquals(game, AreaListLayersTest.layer(frame, noTexts, ArrayList::new, false), "the game's loop, frame " + seed);
			assertArrayEquals(game, AreaListLayersTest.layer(frame, noTexts, AreaList::new, true), "the noted bounds, frame " + seed);
		}
	}

	/** Replaces every layer's element list the game made by an AreaList with the same elements, as the mixin has it made from the start. */
	@SuppressWarnings("unchecked")
	private static void useAreaLists(GuiRenderState state) throws IllegalAccessException {
		for (Object root : (List<Object>) STRATA.get(state)) {
			for (Object node = root; node != null; node = UP.get(node)) {
				List<GuiElementRenderState> elements = (List<GuiElementRenderState>) ELEMENTS.get(node);
				if (elements != null && !(elements instanceof AreaList)) {
					AreaList<GuiElementRenderState> areas = new AreaList<>();
					for (GuiElementRenderState element : elements) {
						areas.add(element);
					}
					ELEMENTS.set(node, areas);
				}
			}
		}
	}

	@Test
	void theGamesOwnSortAndTraversalSeeTheSameElementsInAreaLists() throws Exception {
		Random random = new Random(11);
		for (long seed = 1; seed <= 4; seed++) {
			List<ScreenArea> frame = frame(seed);
			GuiRenderState plain = new GuiRenderState();
			GuiRenderState noted = new GuiRenderState();
			List<Element> elements = new ArrayList<>();
			for (ScreenArea area : frame) {
				Element element = new Element(area.bounds());
				elements.add(element);
				plain.addGuiElement(element);
				noted.addGuiElement(element);
				useAreaLists(noted);
			}
			// while filled, every layer's noted bounds answer every question as the game's loop over that layer does
			for (Object root : (List<?>) STRATA.get(noted)) {
				for (Object node = root; node != null; node = UP.get(node)) {
					Object list = ELEMENTS.get(node);
					if (list instanceof AreaList<?> areas) {
						assertTrue(areas.exact());
						for (int q = 0; q < 50; q++) {
							ScreenRectangle question = new ScreenRectangle(random.nextInt(1000) - 20, random.nextInt(560) - 20, random.nextInt(80), random.nextInt(40));
							boolean expected = false;
							for (Object element : areas) {
								ScreenRectangle own = ((ScreenArea) element).bounds();
								expected |= own != null && own.intersects(question);
							}
							assertEquals(expected, areas.intersects(question));
						}
					}
				}
			}
			Comparator<GuiElementRenderState> byPlace = Comparator.comparingInt(element -> element.bounds() == null ? 0 : element.bounds().left());
			plain.sortElements(byPlace);
			noted.sortElements(byPlace);
			List<GuiElementRenderState> plainOrder = new ArrayList<>();
			List<GuiElementRenderState> notedOrder = new ArrayList<>();
			plain.forEachElement(plainOrder::add, GuiRenderState.TraverseRange.ALL);
			noted.forEachElement(notedOrder::add, GuiRenderState.TraverseRange.ALL);
			assertEquals(plainOrder.size(), notedOrder.size());
			for (int i = 0; i < plainOrder.size(); i++) {
				assertSame(plainOrder.get(i), notedOrder.get(i), "element " + i + " of frame " + seed);
			}
			assertEquals(elements.stream().filter(element -> element.bounds() != null).count(), plainOrder.size());
		}
	}
}
