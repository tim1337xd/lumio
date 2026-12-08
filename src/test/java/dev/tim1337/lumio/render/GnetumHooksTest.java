package dev.tim1337.lumio.render;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The hooks into Gnetum are found by name, hand an element back only while Gnetum keeps it as a picture, and are simply absent when Gnetum changed. */
class GnetumHooksTest {
	/** Stands in for Gnetum's main class as it is now (4.6.5). */
	public static final class Today {
		public static boolean rendering;
		public static boolean uncached;
		static final List<String> HANDED_BACK = new ArrayList<>();

		public static boolean isCurrentElementUncached() {
			return uncached;
		}

		public static void disableCachingForCurrentElement(String reason) {
			HANDED_BACK.add(reason);
		}
	}

	/** A later Gnetum that renamed the call. */
	public static final class Renamed {
		public static boolean rendering;

		public static boolean isCurrentElementUncached() {
			return false;
		}

		public static void disableCaching(String reason) {
		}
	}

	@BeforeEach
	void reset() {
		Today.rendering = false;
		Today.uncached = false;
		Today.HANDED_BACK.clear();
	}

	@Test
	void anElementGnetumKeepsIsHandedBack() throws Throwable {
		GnetumHooks hooks = GnetumHooks.bind(Today.class.getName());
		assertNotNull(hooks);
		hooks.drawnLive("why");
		assertEquals(List.of(), Today.HANDED_BACK, "nothing while Gnetum draws no element into its picture");
		Today.rendering = true;
		Today.uncached = true;
		hooks.drawnLive("why");
		assertEquals(List.of(), Today.HANDED_BACK, "nothing for an element that is drawn every frame anyway");
		Today.uncached = false;
		hooks.drawnLive("why");
		assertEquals(List.of("why"), Today.HANDED_BACK);
	}

	@Test
	void aRenamedOrMissingGnetumGivesNoHooks() {
		assertNull(GnetumHooks.bind(Renamed.class.getName()), "a renamed call");
		assertNull(GnetumHooks.bind("me.decce.gnetum.NoSuchClass"), "no such class");
		assertNull(GnetumHooks.bind(GnetumHooks.CLASS), "Gnetum itself is not on the test's class path");
	}
}
