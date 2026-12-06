package dev.tim1337.lumio.features.visual.screen.chat;

import dev.tim1337.lumio.api.experimental.util.ChatClicks;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Add-ons hear only a click in the open chat's box that nothing else took, and each such click once. */
class ChatEmptyClickTest {
	/** A chat look panel at 1080p, GUI scale 2: x, y, width, height. */
	private static final int[] PANEL = {4, 200, 340, 260};
	private static final List<double[]> HEARD = new ArrayList<>();
	private static final List<double[]> HEARD_ANYWHERE = new ArrayList<>();

	@BeforeAll
	static void listen() {
		ChatClicks.add((x, y, button) -> {
			HEARD.add(new double[]{x, y, button});
			return true;
		});
		ChatClicks.addAnywhere((x, y, button) -> {
			HEARD_ANYWHERE.add(new double[]{x, y, button});
			return true;
		});
	}

	@BeforeEach
	void forget() {
		HEARD.clear();
		HEARD_ANYWHERE.clear();
	}

	@Test
	void aClickNothingTookInsideTheBoxIsHeardOnce() {
		assertTrue(ChatEmptyClick.offer(false, PANEL, 100, 230, 0));
		assertEquals(1, HEARD.size());
		assertArrayEquals(new double[]{100, 230, 0}, HEARD.get(0));
	}

	@Test
	void aClickALinkOrButtonTookIsNeverHeard() {
		assertFalse(ChatEmptyClick.offer(true, PANEL, 100, 230, 0));
		assertTrue(HEARD.isEmpty());
	}

	@Test
	void aClickOutsideTheBoxOrWithoutAChatIsNeverHeard() {
		assertFalse(ChatEmptyClick.offer(false, PANEL, 400, 230, 0));
		assertFalse(ChatEmptyClick.offer(false, PANEL, 100, 190, 0));
		assertFalse(ChatEmptyClick.offer(false, PANEL, 100, 460, 0));
		assertFalse(ChatEmptyClick.offer(false, null, 100, 230, 0));
		assertTrue(HEARD.isEmpty());
	}

	@Test
	void aClickThatDidNothingIsHeardAnywhereOnTheScreenOnce() {
		assertTrue(ChatEmptyClick.offerAnywhere(false, 900, 20, 0));
		assertEquals(1, HEARD_ANYWHERE.size());
		assertArrayEquals(new double[]{900, 20, 0}, HEARD_ANYWHERE.get(0));
		// the listeners of the chat's box keep their meaning: they hear nothing of it
		assertTrue(HEARD.isEmpty());
	}

	@Test
	void aClickThatDidSomethingIsHeardByNoListenerForTheWholeScreen() {
		assertFalse(ChatEmptyClick.offerAnywhere(true, 900, 20, 0));
		assertTrue(HEARD_ANYWHERE.isEmpty());
	}

	@Test
	void theListenersOfTheBoxAreNotHeardByTheWholeScreensToo() {
		assertTrue(ChatEmptyClick.offer(false, PANEL, 100, 230, 0));
		assertTrue(HEARD_ANYWHERE.isEmpty());
	}

	@Test
	void theGamesInputBandLiesAlongTheBottom() {
		assertArrayEquals(new int[]{2, 256, 476, 12}, ChatEmptyClick.gameInput(480, 270));
	}

	@Test
	void theGamesOwnChatLiesOverItsLinesAtTheLeft() {
		// 1080p at GUI scale 4 (270 tall), the game's default chat: 320 wide, 180 tall while open, scale 1
		assertArrayEquals(new int[]{0, 50, 328, 180}, ChatEmptyClick.gameBox(270, 320, 180, 1.0));
		// half the scale, half the box
		assertArrayEquals(new int[]{0, 140, 164, 90}, ChatEmptyClick.gameBox(270, 320, 180, 0.5));
	}
}
