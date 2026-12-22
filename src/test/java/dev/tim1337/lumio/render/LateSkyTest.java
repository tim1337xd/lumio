package dev.tim1337.lumio.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The call that keeps the sky in its place is found by name, and is simply absent when Polydium changed. */
class LateSkyTest {
	/** Stands in for Polydium's class as it is in 1.4.32 and 1.4.48. */
	public static final class Today {
		static int calls;

		public static void blockNextDefer() {
			calls++;
		}
	}

	/** A later one that takes something. */
	public static final class Changed {
		public static void blockNextDefer(boolean once) {
		}
	}

	@Test
	void callsPolydium() throws Throwable {
		var call = LateSky.bind(Today.class.getName());
		assertNotNull(call);
		call.invokeExact();
		assertEquals(1, Today.calls);
	}

	@Test
	void absentWhenChangedOrMissing() {
		assertNull(LateSky.bind(Changed.class.getName()));
		assertNull(LateSky.bind("org.example.NotThere"));
	}
}
